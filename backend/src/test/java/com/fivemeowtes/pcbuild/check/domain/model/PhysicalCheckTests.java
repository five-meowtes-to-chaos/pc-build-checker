package com.fivemeowtes.pcbuild.check.domain.model;

import static com.fivemeowtes.pcbuild.check.domain.model.TestParts.owned;
import static com.fivemeowtes.pcbuild.check.domain.model.TestParts.part;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 기준값은 01-problem.md 5-1과 API 초안 v0.3 3-5 예시에서 손으로 계산했다 (이슈 #31 완료 조건). */
class PhysicalCheckTests {

	// API 3-5 dimensions 예시와 같은 케이스: gpuMax 300, coolerMax 160, psuMax 160, 윗면 360mm
	static final Part CASE = pcCase(300.0, 160.0, 160.0, 7, "ATX", 3);

	static final Part GPU_OK = gpu(280.0, 120.0, 50.0);

	static final Part AIR = part(new Spec.Cooler(150, "AIR", 125.0, 154.5, null));

	static final Part RAM_33 = ram(33.0);

	static final Part PSU = psu(150.0);

	static final Part BOARD = part(new Spec.Board("AM5", "B650", "M-ATX", "DDR5", 2, 2, 90.0));

	static Part pcCase(Double gpuMax, Double coolerMax, Double psuMax, Integer slots, String maxBoard, Integer topFans) {
		return part(new Spec.Case(maxBoard, "MESH", true, gpuMax, coolerMax, psuMax, slots, topFans));
	}

	static Part gpu(Double length, Double height, Double thick) {
		return part(new Spec.Gpu("RTX 5070", "중상급", 250, 650, length, thick, height, false));
	}

	/** 제품을 몰라 가장 긴 제품으로 본 그래픽카드. tier가 null이면 구형(가진 부품용) */
	static Part assumedGpu(Double length, String tier) {
		return owned(new Spec.Gpu("X", tier, null, null, length, 50.0, 120.0, true));
	}

	static Part ram(Double height) {
		return part(new Spec.Ram("DDR5", 32, height));
	}

	static Part psu(Double length) {
		return part(new Spec.Psu(850, "GOLD", length));
	}

	static Part liquid(Integer fans) {
		return part(new Spec.Cooler(250, "LIQUID", null, null, fans));
	}

	static Part air(Double width, Double height) {
		return part(new Spec.Cooler(150, "AIR", width, height, null));
	}

	static List<CheckResult> check(Part... parts) {
		return PhysicalCheck.check(PcBuild.of(null, List.of(parts)));
	}

	/** 검사를 건너뛴 것과 통과한 것을 구별하려고, 결과가 하나가 아니면 실패한다 */
	static CheckResult only(CheckName name, List<CheckResult> results) {
		List<CheckResult> hit = results.stream().filter(result -> result.check() == name).toList();
		assertEquals(1, hit.size(), name + " " + results);
		return hit.get(0);
	}

	static Verdict verdict(CheckName name, List<CheckResult> results) {
		return only(name, results).verdict();
	}

	static boolean none(CheckName name, List<CheckResult> results) {
		return results.stream().noneMatch(result -> result.check() == name);
	}

	static List<CheckResult> warnings(List<CheckResult> results) {
		return results.stream().filter(result -> result.verdict() != Verdict.PASS).toList();
	}

	@Test
	void 모두_들어가면_전부_통과() {
		List<CheckResult> results = check(GPU_OK, CASE, AIR, RAM_33, PSU, BOARD);
		assertTrue(warnings(results).isEmpty(), results.toString());
		assertEquals(Set.of(CheckName.GPU_LENGTH, CheckName.GPU_HEIGHT, CheckName.GPU_THICKNESS, CheckName.COOLER_HEIGHT,
				CheckName.COOLER_GPU, CheckName.COOLER_RAM, CheckName.PSU_LENGTH),
				results.stream().map(CheckResult::check).collect(Collectors.toSet()));
		assertNull(PhysicalCheck.stopAt(results));
	}

	@Test
	void API_예시_그래픽카드_338mm는_불가_38mm_높이는_주의_15mm() {
		List<CheckResult> results = check(gpu(338.0, 140.0, 50.0), CASE, AIR, RAM_33, PSU, BOARD);
		CheckResult length = only(CheckName.GPU_LENGTH, results);
		assertEquals(Verdict.FAIL, length.verdict());
		assertEquals(38.0, length.over());
		assertEquals(List.of(Kind.GPU, Kind.CASE), length.kinds());
		assertEquals("그래픽카드가 케이스보다 38mm 길어요", length.message());
		CheckResult height = only(CheckName.GPU_HEIGHT, results);
		assertEquals(Verdict.WARN, height.verdict());
		assertEquals(175.0, height.actual());
		assertEquals(15.0, height.over());
		assertEquals("전원 케이블이 옆판에 눌릴 수 있어요. 케이블 자리까지 15mm 모자라요", height.message());
		assertEquals("GPU", PhysicalCheck.stopAt(results));
	}

	@Test
	void 여유_5mm_미만은_주의_5mm면_통과() {
		assertEquals(Verdict.WARN, verdict(CheckName.GPU_LENGTH, check(gpu(297.0, 120.0, 50.0), CASE)));
		CheckResult pass = only(CheckName.GPU_LENGTH, check(gpu(295.0, 120.0, 50.0), CASE));
		assertEquals(Verdict.PASS, pass.verdict());
		assertEquals(0.0, pass.over());
		assertNull(pass.message());
	}

	@Test
	void 소수_치수로_여유가_정확히_5mm면_통과() {
		assertEquals(Verdict.PASS, verdict(CheckName.COOLER_HEIGHT,
				check(air(120.0, 123.2), pcCase(300.0, 128.2, 160.0, 7, "ATX", 0))));
		assertEquals(Verdict.PASS,
				verdict(CheckName.GPU_LENGTH, check(gpu(295.3, 120.0, 50.0), pcCase(300.3, 165.0, 160.0, 7, "ATX", 0))));
		assertEquals(Verdict.PASS,
				verdict(CheckName.PSU_LENGTH, check(psu(150.1), pcCase(300.0, 165.0, 155.1, 7, "ATX", 0))));
	}

	@Test
	void 모르는_치수는_통과가_아니라_주의다_P9() {
		List<CheckResult> results = check(gpu(null, null, null), CASE);
		assertEquals(3, results.size(), results.toString());
		assertTrue(results.stream().allMatch(r -> r.check() == CheckName.DATA_MISSING && r.verdict() == Verdict.WARN));
		assertEquals(Set.of("그래픽카드 치수를 몰라 그래픽카드 길이를 확인하지 못했어요", "그래픽카드 치수를 몰라 전원 케이블 자리를 확인하지 못했어요",
				"그래픽카드 치수를 몰라 그래픽카드 아래쪽 여유를 확인하지 못했어요"),
				results.stream().map(CheckResult::message).collect(Collectors.toSet()));
	}

	@Test
	void 모르는_치수가_있어도_아는_쪽_값은_남긴다() {
		List<CheckResult> results = check(gpu(280.0, null, 50.0), pcCase(null, 160.0, 160.0, 7, "ATX", 0));
		CheckResult length = results.stream()
			.filter(r -> r.message() != null && r.message().contains("그래픽카드 길이"))
			.findFirst()
			.orElseThrow();
		assertEquals(280.0, length.actual());
		assertNull(length.limit());
		assertNull(length.over());
		assertEquals("케이스 치수를 몰라 그래픽카드 길이를 확인하지 못했어요", length.message());
	}

	@Test
	void 구형_그래픽카드는_가장_긴_제품이_들어가면_통과_아니면_불가_대신_주의() {
		Part pcCase = pcCase(330.0, 170.0, 180.0, 7, "ATX", 0);
		assertEquals(Verdict.PASS, verdict(CheckName.GPU_ASSUMED, check(assumedGpu(320.0, null), pcCase)));
		assertEquals(Verdict.WARN, verdict(CheckName.GPU_ASSUMED, check(assumedGpu(328.0, null), pcCase)));
		List<CheckResult> tooLong = check(assumedGpu(340.0, null), pcCase);
		CheckResult assumed = only(CheckName.GPU_ASSUMED, tooLong);
		assertEquals(Verdict.WARN, assumed.verdict());
		assertEquals("제품에 따라 안 들어갈 수 있어요. 그래픽카드 길이를 확인하세요", assumed.message());
		assertTrue(none(CheckName.GPU_LENGTH, tooLong));
	}

	@Test
	void 판매_칩셋인데_제품을_모르면_통과_대신_주의_P10() {
		List<CheckResult> results = check(assumedGpu(280.0, "중상급"), CASE);
		assertEquals(Verdict.PASS, verdict(CheckName.GPU_LENGTH, results));
		assertEquals(Verdict.WARN, verdict(CheckName.GPU_ASSUMED, results));
	}

	@Test
	void 걸리는_부품이_모두_쓰던_부품이면_검사하지_않는다() {
		Part ownedGpu = owned(new Spec.Gpu("RTX 4090", null, 450, 850, 338.0, 75.0, 140.0, false));
		Part ownedCase = owned(new Spec.Case("ATX", "MESH", true, 300.0, 160.0, 160.0, 7, 0));
		assertTrue(check(ownedGpu, ownedCase).isEmpty());
	}

	@Test
	void 고르지_않은_부품이_낀_검사는_하지_않는다_P26() {
		List<CheckResult> results = check(gpu(338.0, 140.0, 50.0), AIR);
		assertEquals(Set.of(CheckName.COOLER_GPU), results.stream().map(CheckResult::check).collect(Collectors.toSet()));
	}

	@Test
	void 그래픽카드_두께는_슬롯_여유로_5mm_미만이면_주의() {
		// 슬롯 수를 모르는 M-ATX 케이스는 4칸, 보드를 모르면 두 번째 칸 → (4 − 2 + 1) × 20.3 = 60.9mm
		Part custom = pcCase(320.0, 165.0, 180.0, null, "M-ATX", 0);
		CheckResult thick = only(CheckName.GPU_THICKNESS, check(gpu(300.0, 120.0, 58.0), custom));
		assertEquals(Verdict.WARN, thick.verdict());
		assertEquals(60.9, thick.limit());
		assertEquals(Verdict.PASS, verdict(CheckName.GPU_THICKNESS, check(gpu(300.0, 120.0, 40.0), custom)));
	}

	@Test
	void 쿨러_폭은_보드를_모르면_80mm로_보고_M_ITX면_판정하지_못한다() {
		// 80 − (150 ÷ 2 + 5) = 0 → 주의
		assertEquals(Verdict.WARN, verdict(CheckName.COOLER_GPU, check(GPU_OK, air(150.0, 150.0))));
		// 80 − (130 ÷ 2 + 5) = 10 → 통과
		assertEquals(Verdict.PASS, verdict(CheckName.COOLER_GPU, check(GPU_OK, air(130.0, 150.0))));
		// 80 − (140.1 ÷ 2 + 5) = 4.95 → 5mm 미만이라 주의 (반올림해서 통과시키지 않는다)
		assertEquals(Verdict.WARN, verdict(CheckName.COOLER_GPU, check(GPU_OK, air(140.1, 150.0))));
		// 쿨러 폭을 모르면 아는 보드 거리만 남기고, 보드를 모르면 기본값 80mm를 아는 값처럼 넣지 않는다
		assertEquals(90.0, only(CheckName.DATA_MISSING, check(GPU_OK, air(null, 150.0), BOARD)).limit());
		assertNull(only(CheckName.DATA_MISSING, check(GPU_OK, air(null, 150.0))).limit());
		Part itx = owned(new Spec.Board("AM5", "B650", "M-ITX", "DDR5", 1));
		CheckResult missing = only(CheckName.DATA_MISSING, check(GPU_OK, air(130.0, 150.0), itx));
		assertEquals("M-ITX 보드는 쿨러와 그래픽카드 사이를 확인하지 못했어요", missing.message());
	}

	@Test
	void 공랭에_40mm_이상_램이면_주의_모르면_정해진_문구_수랭이면_안_본다() {
		Part viper = ram(43.0); // 01 5-1: VIPER Elite 5 43mm
		CheckResult warn = only(CheckName.COOLER_RAM, check(AIR, viper));
		assertEquals(Verdict.WARN, warn.verdict());
		assertEquals("쿨러와 램이 닿을 수 있으니 확인하세요", warn.message());
		assertEquals(Verdict.PASS, verdict(CheckName.COOLER_RAM, check(AIR, RAM_33)));
		Part readFromScreenshot = owned(new Spec.Ram("DDR5", 32));
		assertEquals("램 높이를 몰라 쿨러에 닿는지 확인하지 못했어요",
				only(CheckName.DATA_MISSING, check(AIR, readFromScreenshot)).message());
		assertTrue(check(liquid(2), viper).isEmpty());
	}

	@Test
	void 수랭은_윗면_자리가_확인된_케이스에만_들어간다() {
		Part top240 = pcCase(330.0, 165.0, 180.0, 7, "ATX", 2);
		Part airOnly = pcCase(330.0, 165.0, 180.0, 7, "ATX", 0);
		assertEquals(Verdict.FAIL, verdict(CheckName.RADIATOR_MOUNT, check(liquid(3), top240)));
		assertEquals(Verdict.FAIL, verdict(CheckName.RADIATOR_MOUNT, check(liquid(3), airOnly)));
		assertEquals(Verdict.PASS, verdict(CheckName.RADIATOR_MOUNT, check(liquid(3), CASE)));
		// 라디에이터 크기를 몰라도 윗면 자리가 확인 안 된 케이스면 불가
		List<CheckResult> unknownSize = check(liquid(null), airOnly);
		assertEquals(Verdict.FAIL, verdict(CheckName.RADIATOR_MOUNT, unknownSize));
		assertEquals("RADIATOR", PhysicalCheck.stopAt(unknownSize));
		// 윗면 자리가 확인된 케이스인데 크기를 모르면 주의
		assertEquals("라디에이터 치수를 몰라 케이스 윗면 장착을 확인하지 못했어요",
				only(CheckName.DATA_MISSING, check(liquid(null), CASE)).message());
	}

	@Test
	void 쿨러_높이와_파워_길이가_넘으면_불가() {
		assertEquals(Verdict.FAIL, verdict(CheckName.COOLER_HEIGHT, check(air(120.0, 165.0), CASE)));
		CheckResult psu = only(CheckName.PSU_LENGTH, check(psu(170.0), CASE));
		assertEquals(Verdict.FAIL, psu.verdict());
		assertEquals(10.0, psu.over());
		assertEquals(List.of(Kind.PSU, Kind.CASE), psu.kinds());
	}

	@Test
	void 멈추는_곳은_불가_중_조립_순서가_가장_앞인_단계() {
		Part top240 = pcCase(300.0, 165.0, 160.0, 7, "ATX", 2);
		assertEquals("RADIATOR", PhysicalCheck.stopAt(check(gpu(338.0, 120.0, 50.0), liquid(3), top240)));
	}

	@Test
	void 조사와_mm_표기() {
		assertEquals("을", PhysicalCheck.objectParticle("케이스 윗면 장착"));
		assertEquals("를", PhysicalCheck.objectParticle("파워 길이"));
		assertEquals("2.3mm", PhysicalCheck.mm(2.3));
		assertEquals("38mm", PhysicalCheck.mm(38.0));
	}

}
