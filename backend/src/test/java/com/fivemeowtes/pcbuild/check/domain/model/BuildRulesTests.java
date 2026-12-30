package com.fivemeowtes.pcbuild.check.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.common.domain.Kind;

class BuildRulesTests {

	static Part gpu(long id, double lengthMm) {
		return new Part(id, "GPU", Kind.GPU, false, 0,
				new Spec.Gpu("RTX 5070", "중급", 250, 650, lengthMm, 40.0, 120.0, false));
	}

	static Part pcCase(long id, double gpuMaxMm, boolean owned) {
		return new Part(id, "케이스", Kind.CASE, owned, 0,
				new Spec.Case("ATX", "MESH", true, gpuMaxMm, 165.0, 180.0, 7, null));
	}

	@Test
	void 물리_간섭과_규격을_함께_보고_조립_순서가_앞인_곳에서_멈춘다() {
		Part cpu = new Part(1L, "CPU", Kind.CPU, false, 0, new Spec.Cpu("AM5", "DDR5", 88, null));
		Part board = new Part(2L, "보드", Kind.BOARD, false, 0,
				new Spec.Board("LGA1851", null, "ATX", "DDR5", null, 2, 90.0));
		List<CheckResult> all = BuildRules.check(PcBuild.of(null, List.of(cpu, board, gpu(3, 338), pcCase(4, 300, false))));

		assertThat(all).filteredOn(result -> result.verdict() == Verdict.FAIL).extracting(CheckResult::check)
			.containsExactlyInAnyOrder(CheckName.SOCKET, CheckName.GPU_LENGTH);
		assertThat(BuildRules.verdict(all)).isEqualTo(Verdict.FAIL);
		assertThat(BuildRules.stopAt(all)).isEqualTo("CPU");
	}

	@Test
	void 맞춰_볼_부품이_없으면_판정이_없고_통과하면_멈추지_않는다() {
		assertThat(BuildRules.verdict(BuildRules.check(PcBuild.of(null, List.of(gpu(3, 250)))))).isNull();

		List<CheckResult> passed = BuildRules.check(PcBuild.of(null, List.of(gpu(3, 250), pcCase(4, 300, true))));
		assertThat(BuildRules.verdict(passed)).isEqualTo(Verdict.PASS);
		assertThat(BuildRules.stopAt(passed)).isNull();
	}

	@Test
	void 길이가_넘치면_짧은_같은_그래픽카드와_큰_케이스를_권한다() {
		PcBuild build = PcBuild.of(null, List.of(gpu(3, 338), pcCase(4, 300, false)));
		CheckResult issue = BuildRules.check(build).stream().filter(result -> result.check() == CheckName.GPU_LENGTH).findFirst().orElseThrow();

		assertThat(FixFinder.find(build, issue, List.of(gpu(5, 250), gpu(6, 320), pcCase(7, 400, false)), BuildRules::check))
			.extracting(Fix::partId).containsExactlyInAnyOrder(5L, 7L);
	}

}
