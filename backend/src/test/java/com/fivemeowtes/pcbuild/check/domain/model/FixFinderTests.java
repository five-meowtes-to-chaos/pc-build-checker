package com.fivemeowtes.pcbuild.check.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.common.domain.Kind;

class FixFinderTests {

	static final Part CPU = sale(1, 500_000, new Spec.Cpu("AM5", "DDR5", 162, "상급"));

	static final Part GPU = sale(2, 1_600_000, new Spec.Gpu("RTX 5070 Ti", "상급", 300, 750));

	static final Part PSU_650 = sale(3, 80_000, new Spec.Psu(650, "GOLD"));

	static Part sale(long id, int price, Spec spec) {
		return new Part(id, "부품 " + id, spec.kind(), false, price, spec);
	}

	static Part owned(Spec spec) {
		return new Part(null, null, spec.kind(), true, 0, spec);
	}

	static List<Fix> find(CheckName check, List<Part> build, Part... candidates) {
		PcBuild pcBuild = PcBuild.of(Purpose.GAME, build);
		CheckResult issue = CompatRules.check(pcBuild)
			.stream()
			.filter(result -> result.check() == check && result.verdict() != Verdict.PASS)
			.findFirst()
			.orElseThrow();
		return FixFinder.find(pcBuild, issue, List.of(candidates), CompatRules::check);
	}

	@Test
	void 걸린_검사를_푸는_부품과_차액을_준다() {
		assertThat(find(CheckName.PSU_POWER, List.of(CPU, GPU, PSU_650), sale(10, 110_000, new Spec.Psu(850, "GOLD")),
				sale(11, 70_000, new Spec.Psu(700, "GOLD"))))
			.containsExactly(new Fix(Kind.PSU, 10L, "부품 10", 30_000, Verdict.PASS, false));
	}

	@Test
	void 종류마다_가장_싼_것과_더_싸지만_주의인_것만_준다() {
		assertThat(find(CheckName.PSU_POWER, List.of(CPU, GPU, PSU_650), sale(10, 120_000, new Spec.Psu(850, "GOLD")),
				sale(11, 110_000, new Spec.Psu(750, "GOLD")), sale(12, 90_000, new Spec.Psu(750, "BRONZE")),
				sale(13, 130_000, new Spec.Psu(1000, "BRONZE"))))
			.extracting(Fix::partId, Fix::priceDiff, Fix::verdictAfter)
			.containsExactly(tuple(11L, 30_000, Verdict.PASS), tuple(12L, 10_000, Verdict.WARN));
	}

	@Test
	void 쓰던_부품을_바꾸면_새_부품_값이_그대로_더_든다() {
		assertThat(find(CheckName.PSU_POWER, List.of(CPU, GPU, owned(new Spec.Psu(500, null))),
				sale(10, 110_000, new Spec.Psu(850, "GOLD"))))
			.extracting(Fix::priceDiff)
			.containsExactly(110_000);
	}

	@Test
	void 성능이_달라지는_CPU와_다른_칩셋_그래픽카드는_권하지_않는다() {
		assertThat(find(CheckName.PSU_POWER, List.of(CPU, GPU, PSU_650),
				sale(10, 150_000, new Spec.Cpu("AM5", "DDR5", 88, "입문")),
				sale(11, 670_000, new Spec.Gpu("RTX 5060", "보급", 145, 550))))
			.isEmpty();
	}

	@Test
	void 같은_칩셋의_다른_그래픽카드는_권한다() {
		Part psu750 = sale(3, 90_000, new Spec.Psu(750, "GOLD"));
		Part needs850 = sale(2, 1_600_000, new Spec.Gpu("RTX 5070 Ti", "상급", 300, 850));

		assertThat(find(CheckName.PSU_RECOMMENDED, List.of(CPU, needs850, psu750), GPU))
			.containsExactly(new Fix(Kind.GPU, 2L, "부품 2", 0, Verdict.PASS, false));
	}

	@Test
	void 쓰던_그래픽카드를_같은_칩셋으로_다시_사라고_하지_않는다() {
		assertThat(find(CheckName.PSU_RECOMMENDED,
				List.of(CPU, owned(new Spec.Gpu("RTX 5070 Ti", null, 300, 850)),
						sale(3, 90_000, new Spec.Psu(750, "GOLD"))),
				GPU))
			.isEmpty();
	}

	@Test
	void 램을_바꿀_때_용량을_줄이지_않는다() {
		assertThat(find(CheckName.RAM_TYPE, List.of(CPU, owned(new Spec.Ram("DDR4", 32))),
				sale(10, 330_000, new Spec.Ram("DDR5", 16)), sale(11, 650_000, new Spec.Ram("DDR5", 32))))
			.extracting(Fix::partId)
			.containsExactly(11L);
	}

	@Test
	void 하나를_풀면서_새_불가를_만드는_부품은_뺀다() {
		List<Part> build = List.of(CPU, sale(4, 100_000, new Spec.Board("LGA1851", "Z890", "M-ATX", "DDR5", null)),
				sale(5, 30_000, new Spec.Case("M-ATX", "MESH", false)));

		assertThat(find(CheckName.SOCKET, build, sale(10, 120_000, new Spec.Board("AM5", "B850", "ATX", "DDR5", null)),
				sale(11, 140_000, new Spec.Board("AM5", "B850", "M-ATX", "DDR5", null))))
			.extracting(Fix::partId)
			.containsExactly(11L);
	}

	@Test
	void 다른_불가가_남으면_불가라고_알리고_보여_준다() {
		List<Part> build = List.of(CPU, GPU, PSU_650, sale(6, 20_000, new Spec.Cooler(150)));

		assertThat(find(CheckName.PSU_POWER, build, sale(10, 110_000, new Spec.Psu(850, "GOLD"))))
			.extracting(Fix::verdictAfter)
			.containsExactly(Verdict.FAIL);
	}

	static List<Fix> findStorage(String tier, Integer m2Slots, Part storage) {
		PcBuild build = PcBuild.of(Purpose.VIDEO, List.of(sale(2, 0, new Spec.Gpu("X", tier, null, null)),
				owned(new Spec.Board(null, null, null, null, m2Slots)), storage));
		CheckResult issue = CompatRules.check(build).getFirst();
		return FixFinder.find(build, issue,
				List.of(sale(10, 210_000, new Spec.Storage(1000)), sale(11, 390_000, new Spec.Storage(2000))),
				CompatRules::check);
	}

	@Test
	void SSD_하나로_모자라면_하나_더_사는_방법을_준다() {
		assertThat(findStorage("최상급", 2, sale(5, 390_000, new Spec.Storage(2000))))
			.containsExactly(new Fix(Kind.STORAGE, 10L, "부품 10", 210_000, Verdict.PASS, true));
	}

	@Test
	void SSD는_더하기와_바꾸기_중_싼_쪽을_준다() {
		assertThat(findStorage("보급", 2, sale(5, 210_000, new Spec.Storage(1000))))
			.containsExactly(new Fix(Kind.STORAGE, 11L, "부품 11", 180_000, Verdict.PASS, false));
	}

	@Test
	void 쓰던_SSD는_버리지_않고_하나_더_산다() {
		assertThat(findStorage("보급", 2, owned(new Spec.Storage(1000))))
			.containsExactly(new Fix(Kind.STORAGE, 10L, "부품 10", 210_000, Verdict.PASS, true));
	}

	@Test
	void M2_슬롯이_하나인_보드에는_더하지_않고_바꾸라고_한다() {
		assertThat(findStorage("보급", 1, owned(new Spec.Storage(1000))))
			.containsExactly(new Fix(Kind.STORAGE, 11L, "부품 11", 390_000, Verdict.PASS, false));
		assertThat(findStorage("최상급", 1, sale(5, 390_000, new Spec.Storage(2000)))).isEmpty();
	}

	@Test
	void M2_슬롯_수를_모르면_더하라고_하지_않는다() {
		assertThat(findStorage("최상급", null, sale(5, 390_000, new Spec.Storage(2000)))).isEmpty();
	}

	@Test
	void 몰라서_주의인_검사에는_부품을_권하지_않는다() {
		assertThat(find(CheckName.DATA_MISSING,
				List.of(CPU, GPU, new Part(null, null, Kind.PSU, true, 0, null)),
				sale(10, 110_000, new Spec.Psu(850, "GOLD"))))
			.isEmpty();
	}

}
