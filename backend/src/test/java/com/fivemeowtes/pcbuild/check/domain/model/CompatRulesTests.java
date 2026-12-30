package com.fivemeowtes.pcbuild.check.domain.model;

import static com.fivemeowtes.pcbuild.check.domain.model.TestParts.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 기준값은 01-problem.md 5-1에서 손으로 계산했다. T 번호는 팀 판정 시험표의 줄 번호다. */
class CompatRulesTests {

	static List<CheckResult> check(Purpose purpose, Part... parts) {
		return CompatRules.check(PcBuild.of(purpose, List.of(parts)));
	}

	static CheckResult find(CheckName name, List<CheckResult> results) {
		return results.stream().filter(result -> result.check() == name).findFirst().orElse(null);
	}

	/** 검사를 건너뛴 것과 통과한 것을 구별하려고, 결과가 없으면 실패한다 */
	static void assertVerdict(CheckName name, Verdict verdict, List<CheckResult> results) {
		assertThat(results).filteredOn(result -> result.check() == name).extracting(CheckResult::verdict)
			.containsExactly(verdict);
	}

	@ParameterizedTest(name = "{0} CPU {1}, 보드 {2} → {3}")
	@CsvSource({ "T001, AM5, AM5, PASS", "T002, AM5, LGA1851, FAIL", "T003, LGA1851, LGA1851, PASS",
			"T004, LGA1851, AM5, FAIL" })
	void 소켓이_다르면_불가(String no, String cpu, String board, Verdict verdict) {
		assertVerdict(CheckName.SOCKET, verdict, check(null, cpu(cpu, "DDR5"), board(board, "DDR5")));
	}

	@ParameterizedTest(name = "{0} 보드 {1}, 케이스 {2} → {3}")
	@CsvSource({ "T005, ATX, M-ATX, FAIL", "T006, ATX, ATX, PASS", "T007, M-ATX, ATX, PASS", "T008, M-ATX, M-ATX, PASS",
			"-, M-ITX, M-ATX, PASS" })
	void 보드가_케이스보다_크면_불가(String no, String board, String pcCase, Verdict verdict) {
		assertVerdict(CheckName.BOARD_SIZE, verdict, check(null, boardSize(board), pcCase(pcCase, null, null)));
	}

	@ParameterizedTest(name = "CPU {0}, 보드 {1}, 램 {2} → {3}")
	@CsvSource({ "DDR5, DDR5, DDR5, PASS", "DDR4, DDR4, DDR5, FAIL", "DDR4/DDR5, DDR4, DDR5, FAIL",
			"DDR4/DDR5, DDR5, DDR5, PASS" })
	void 램_세대가_보드나_CPU와_다르면_불가(String cpu, String board, String ram, Verdict verdict) {
		assertVerdict(CheckName.RAM_TYPE, verdict, check(null, cpu("X", cpu), board("X", board), ram(ram, 16)));
	}

	@Test
	void T010_보드를_고르기_전에도_CPU와_램_세대를_본다() {
		assertVerdict(CheckName.RAM_TYPE, Verdict.FAIL, check(null, cpu("AM4", "DDR4"), ram("DDR5", 16)));
	}

	@ParameterizedTest(name = "{0} CPU {1}W, 그래픽카드 {2}W, 파워 {3}W → {4}W 필요, {6}")
	@CsvSource({ "T011, 88, 145, 550, 406.9, 0, PASS", "T012, 162, 250, 650, 639.6, 0, PASS",
			"T013, 162, 300, 650, 704.6, 54.6, FAIL", "T014, 162, 300, 750, 704.6, 0, PASS",
			"T015, 250, 575, 1000, 1176.5, 176.5, FAIL", "T016, 250, 575, 1200, 1176.5, 0, PASS",
			"T017, 120, 300, 650, 650.0, 0, PASS", "T018, 121, 300, 650, 651.3, 1.3, FAIL" })
	void 전력은_CPU와_글카에_80W를_더해_30퍼센트_여유를_둔다(String no, int cpu, int gpu, int psu, double need, double over,
			Verdict verdict) {
		List<CheckResult> results = check(null, cpu(cpu), gpu(gpu, null), psu(psu, null));

		assertVerdict(CheckName.PSU_POWER, verdict, results);
		CheckResult power = find(CheckName.PSU_POWER, results);
		assertThat(power.actual()).isEqualTo(need);
		assertThat(power.limit()).isEqualTo(psu);
		assertThat(power.over()).isEqualTo(over);
	}

	@ParameterizedTest(name = "{0} 권장 {1}W, 파워 {2}W → {3}")
	@CsvSource({ "T019, 750, 650, WARN", "T020, 650, 650, PASS", "T021, 750, 750, PASS" })
	void 제조사_권장_파워에_못_미치면_주의(String no, int recommended, int psu, Verdict verdict) {
		assertVerdict(CheckName.PSU_RECOMMENDED, verdict,
				check(null, cpu(162), gpu(250, recommended), psu(psu, null)));
	}

	@Test
	void 전력이_불가면_권장_파워_주의를_또_띄우지_않는다() {
		assertThat(check(null, cpu(162), gpu(300, 750), psu(650, null))).extracting(CheckResult::check)
			.containsExactly(CheckName.PSU_POWER);
	}

	@ParameterizedTest(name = "{0} CPU {1}W, 쿨러 {2}W → {3}")
	@CsvSource({ "T022, 88, 150, PASS", "T023, 162, 150, FAIL", "T024, 162, 220, PASS", "T025, 250, 230, FAIL",
			"T026, 250, 260, WARN", "T027, 250, 300, PASS", "T028, 230, 250, WARN", "T029, 250, 275, PASS",
			"T030, 250, 274, WARN", "T031, 250, 250, WARN", "T032, 250, 249, FAIL" })
	void 쿨러는_CPU_발열의_1_1배부터_통과(String no, int cpu, int cooler, Verdict verdict) {
		assertVerdict(CheckName.COOLER_POWER, verdict, check(null, cpu(cpu), cooler(cooler)));
	}

	@ParameterizedTest(name = "{0} {1} 그래픽카드, 램 {2}GB, {3} → {4}")
	@CsvSource({ "T079, 보급, 16, GAME, WARN", "T080, 입문, 16, GAME, PASS", "T081, 최상급, 32, GAME, PASS",
			"T113, 최상급, 32, LOCAL_AI, WARN", "-, 최상급, 16, GAME, WARN", "T107, 중상급, 32, GAME, PASS",
			"-, 최상급, 64, VIDEO, PASS" })
	void 램은_그래픽카드_등급의_기본_용량과_비교한다(String no, String tier, int gb, Purpose purpose, Verdict verdict) {
		assertVerdict(CheckName.BALANCE_RAM, verdict, check(purpose, gpuTier(tier), ram("DDR5", gb)));
	}

	@ParameterizedTest(name = "{0} {1} 그래픽카드, {2}GB → {3}")
	@CsvSource({ "T082, 최상급, 1000, WARN", "-, 최상급, 2000, PASS", "-, 상급, 1000, PASS", "-, 입문, 500, WARN" })
	void 저장장치는_그래픽카드_등급의_기본_용량과_비교한다(String no, String tier, int gb, Verdict verdict) {
		assertVerdict(CheckName.BALANCE_STORAGE, verdict,
				check(Purpose.GAME, gpuTier(tier), part(new Spec.Storage(gb))));
	}

	@ParameterizedTest(name = "{0}, {1} 그래픽카드, {2}GB → {3}")
	@CsvSource({ "VIDEO, 보급, 1000, WARN", "VIDEO, 보급, 2000, PASS", "LOCAL_AI, 상급, 1000, WARN",
			"LOCAL_AI, 최상급, 2000, WARN", "LOCAL_AI, 최상급, 3000, PASS", ", 보급, 1000, PASS" })
	void 영상_편집과_로컬_AI는_저장장치가_1TB_더_필요하다(Purpose purpose, String tier, int gb, Verdict verdict) {
		assertVerdict(CheckName.BALANCE_STORAGE, verdict, check(purpose, gpuTier(tier), part(new Spec.Storage(gb))));
	}

	@Test
	void SSD가_여러_개면_용량을_더한다() {
		CheckResult result = find(CheckName.BALANCE_STORAGE, check(Purpose.VIDEO, gpuTier("최상급"),
				part(new Spec.Storage(2000)), owned(new Spec.Storage(1000))));

		assertThat(result.verdict()).isEqualTo(Verdict.PASS);
		assertThat(result.limit()).isEqualTo(3000);
	}

	@Test
	void 용량을_모르는_SSD가_섞이면_저장장치_검사를_건너뛴다() {
		assertThat(check(Purpose.VIDEO, gpuTier("최상급"), part(new Spec.Storage(1000)), unknown(Kind.STORAGE)))
			.isEmpty();
	}

	@ParameterizedTest(name = "{0}, {1} CPU, 중상급 그래픽카드, 램 {2}GB → {3}")
	@CsvSource({ "VIDEO, 작업 최상급, 32, WARN", "LOCAL_AI, 작업 최상급, 32, WARN", "VIDEO, 작업 최상급, 64, PASS",
			"GAME, 작업 최상급, 32, PASS", "VIDEO, 상급, 32, PASS" })
	void 작업용_9950X는_램_64GB가_기본이다(Purpose purpose, String cpuTier, int gb, Verdict verdict) {
		assertVerdict(CheckName.BALANCE_RAM, verdict,
				check(purpose, part(new Spec.Cpu("AM5", "DDR5", 230, cpuTier)), gpuTier("중상급"), ram("DDR5", gb)));
	}

	@Test
	void 등급이_없는_가진_그래픽카드여도_작업용_9950X의_램은_본다() {
		CheckResult result = find(CheckName.BALANCE_RAM,
				check(Purpose.VIDEO, part(new Spec.Cpu("AM5", "DDR5", 230, "작업 최상급")),
						owned(new Spec.Gpu("RTX 4070", null, 200, null)), ram("DDR5", 32)));

		assertThat(result.verdict()).isEqualTo(Verdict.WARN);
		assertThat(result.kinds()).containsExactly(Kind.CPU, Kind.RAM);
	}

	@ParameterizedTest(name = "{0} {1} 그래픽카드, {2} → {3}")
	@CsvSource({ "T083, 중상급, BRONZE, WARN", "T084, 보급, BRONZE, PASS", "-, 중급, BRONZE, PASS",
			"-, 중상급, GOLD, PASS", "-, 입문, GOLD, PASS" })
	void 중상급부터는_골드_파워가_기본이다(String no, String tier, String efficiency, Verdict verdict) {
		assertVerdict(CheckName.BALANCE_PSU, verdict, check(null, gpuTier(tier), psu(null, efficiency)));
	}

	@ParameterizedTest(name = "{0} {1} CPU, {2} → {3}")
	@CsvSource({ "T085, 보급, A620, WARN", "T086, 입문, B650, PASS", "T087, 상급, B650, WARN", "-, 상급, B850, PASS",
			"-, 작업 최상급, B850, WARN", "-, 작업 최상급, X870, PASS", "-, 입문, H810, PASS", "-, 중상급, H810, WARN",
			"-, 중상급, B860, PASS", "-, 상급, B860, WARN", "-, 상급, Z890, PASS" })
	void 보드_칩셋은_CPU_등급의_기본과_비교한다(String no, String tier, String chipset, Verdict verdict) {
		assertVerdict(CheckName.BALANCE_BOARD, verdict, check(null, cpuTier(tier), boardChipset(chipset)));
	}

	@ParameterizedTest(name = "{0} {1} 그래픽카드, 앞면 {2}, 넣는 팬 {3} → {4}")
	@CsvSource({ "T088, 중상급, SOLID, false, WARN", "T089, 보급, SOLID, false, PASS", "T108, 중상급, GLASS, true, PASS",
			"T109, 중상급, MESH, false, PASS", "-, 최상급, GLASS, false, WARN" })
	void 중상급부터_앞이_막히고_넣는_팬도_없으면_주의(String no, String tier, String front, boolean fan, Verdict verdict) {
		assertVerdict(CheckName.BALANCE_CASE, verdict, check(null, gpuTier(tier), pcCase("ATX", front, fan)));
	}

	@Test
	void 값이_없는_균형_검사는_건너뛴다() {
		// 가진 그래픽카드는 등급이, 가진 보드는 표에 있는 칩셋이, 직접 넣은 케이스는 앞면이 없다
		assertThat(check(null, gpuTier(null), ram("DDR5", 16))).isEmpty();
		assertThat(check(null, gpuTier("중상급"), pcCase("ATX", null, null))).isEmpty();
		assertThat(find(CheckName.BALANCE_BOARD, check(null, cpuTier("보급"), boardChipset("B550")))).isNull();
	}

	@Test
	void T094_파워를_모르면_전력_검사만_주의() {
		assertThat(check(null, cpu(88), gpu(250, 650), unknown(Kind.PSU))).singleElement().satisfies(result -> {
			assertThat(result.check()).isEqualTo(CheckName.DATA_MISSING);
			assertThat(result.verdict()).isEqualTo(Verdict.WARN);
			assertThat(result.kinds()).containsExactly(Kind.PSU);
			assertThat(result.message()).isEqualTo("파워 용량을 몰라 확인하지 못했어요");
		});
	}

	@Test
	void 쿨러를_모르면_발열_검사만_주의() {
		assertThat(check(null, cpu(88), unknown(Kind.COOLER))).singleElement().satisfies(result -> {
			assertThat(result.check()).isEqualTo(CheckName.DATA_MISSING);
			assertThat(result.message()).isEqualTo("쿨러를 몰라 CPU 열을 식힐 수 있는지 확인하지 못했어요");
		});
	}

	@Test
	void T095_케이스를_모르면_통과가_아니라_주의() {
		assertThat(check(null, boardSize("ATX"), unknown(Kind.CASE))).singleElement()
			.satisfies(result -> assertThat(result.kinds()).containsExactly(Kind.CASE))
			.extracting(CheckResult::check, CheckResult::verdict)
			.containsExactly(CheckName.DATA_MISSING, Verdict.WARN);
	}

	@Test
	void 소켓이나_램_종류를_모르면_통과가_아니라_주의() {
		assertVerdict(CheckName.DATA_MISSING, Verdict.WARN,
				check(null, cpu("AM5", "DDR5"), part(new Spec.Board(null, null, null, "DDR5", null))));
		assertVerdict(CheckName.DATA_MISSING, Verdict.WARN, check(null, board("AM5", "DDR5"), ram(null, 16)));
	}

	@Test
	void 쓰던_부품끼리는_검사하지_않는다() {
		assertThat(check(null, owned(new Spec.Cpu("AM4", "DDR4", 162, null)),
				owned(new Spec.Board("AM5", "B650", "ATX", "DDR5", null)), owned(new Spec.Ram("DDR5", 16)),
				owned(new Spec.Cooler(100)), owned(new Spec.Case("M-ATX", "SOLID", false)))).isEmpty();
	}

	@Test
	void 새로_사는_부품이_하나라도_있으면_검사한다() {
		assertVerdict(CheckName.PSU_POWER, Verdict.FAIL, check(null, owned(new Spec.Cpu("AM4", "DDR4", 88, null)),
				owned(new Spec.Psu(500, null)), gpu(300, null)));
	}

	@Test
	void 아직_고르지_않은_부품이_필요한_검사는_건너뛴다() {
		assertThat(check(null, cpu(88), psu(650, "GOLD"))).isEmpty();
	}

	@Test
	void 걸린_항목을_한_번에_전부_준다() {
		assertThat(check(Purpose.GAME, part(new Spec.Cpu("AM5", "DDR5", 162, "상급")),
				part(new Spec.Board("LGA1851", "Z890", "ATX", "DDR5", null)), psu(650, "GOLD"), cooler(150),
				pcCase("M-ATX", "MESH", false), gpu(300, 750)))
			.filteredOn(result -> result.verdict() == Verdict.FAIL)
			.extracting(CheckResult::check)
			.containsExactlyInAnyOrder(CheckName.SOCKET, CheckName.BOARD_SIZE, CheckName.PSU_POWER,
					CheckName.COOLER_POWER);
	}

	@Test
	void 걸리면_문구가_있고_통과면_없다() {
		assertThat(find(CheckName.PSU_RECOMMENDED, check(null, cpu(162), gpu(250, 750), psu(650, null))).message())
			.isEqualTo("제조사 권장 750W, 지금 650W");
		assertThat(find(CheckName.PSU_POWER, check(null, cpu(88), gpu(145, null), psu(550, null))).message()).isNull();
	}

}
