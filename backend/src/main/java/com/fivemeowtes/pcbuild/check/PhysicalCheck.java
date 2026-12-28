package com.fivemeowtes.pcbuild.check;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 물리 간섭 판정 (이슈 #31). 그래픽카드 · 쿨러 · 파워의 길이와 높이, 그래픽카드 두께, 쿨러↔그래픽카드, 쿨러↔램, 수랭 윗면 장착.
 * 규격 · 전력 · 발열 · 부품 균형은 CompatRules(#30), 둘을 합쳐 응답을 만드는 건 간섭 확인 API(#42)가 한다.
 *
 * <p>
 * 근거: 01-problem.md 5-1 (v1.11 그래픽카드 높이, v2.31 수랭, v2.33 쿨러↔램, v2.38 두께 · 쿨러 폭 · 구형 그래픽카드), 05 P9 · P10 · P26,
 * API 초안 v0.3 3-5 검사 이름 표. 판정 숫자는 이 파일의 상수에만 둔다. 기획 문서에 없는 문구는 주석에 [제안]이라고 적었다.
 *
 * <p>
 * check는 아직 4계층으로 옮기지 않았다 (ArchitectureTests의 NOT_YET). 옮길 때 CompatRules와 같은 곳으로 옮기면 된다.
 */
public final class PhysicalCheck {

	/** 여유가 이것보다 작으면 주의 (01 5-1 "여유 5mm 미만"). 차이는 0.01mm로 반올림해서 비교한다 (소수 오차로 5.0이 4.999…가 되지 않게). 화면에 보이는 숫자만 0.1mm로 */
	static final double WARN_MARGIN_MM = 5.0;

	/** 그래픽카드 전원 케이블 자리 (16핀 · 8핀 같음, 01 0-2 · 5-1 v2.38) */
	static final double GPU_CABLE_MM = 35.0;

	/** 확장 슬롯 한 칸 (01 5-1 v2.38) */
	static final double SLOT_PITCH_MM = 20.3;

	/** 그래픽카드 뒤판 두께 [제안] (01 5-1 v2.38에서도 제안) */
	static final double GPU_BACKPLATE_MM = 5.0;

	/** 보드를 모를 때 그래픽카드 슬롯 위치 (01 5-1 v2.38) */
	static final int DEFAULT_X16_SLOT = 2;

	/** 보드를 모를 때 CPU에서 그래픽카드 슬롯까지 거리. 잰 보드 9개 중 가장 좁은 값 (01 5-1 v2.38) */
	static final double DEFAULT_CPU_TO_X16_MM = 80.0;

	/** 슬롯 수를 모르는 케이스는 보드 크기로 정한다 (01 5-1 v2.38). M-ITX는 정해지지 않았다 [?] */
	static final Map<String, Integer> SLOTS_BY_BOARD = Map.of("ATX", 7, "M-ATX", 4);

	/** 공랭 쿨러에 이 높이 이상 램이면 주의 (01 5-1 v2.33, PM이 정한 값) */
	static final double TALL_RAM_MM = 40.0;

	/** 3D 조립 순서 (API 3-1 step) */
	static final List<String> STEP_ORDER = List.of("BOARD", "CPU", "RAM", "RADIATOR", "COOLER", "GPU", "PSU",
			"SIDE_PANEL", "POWER_ON");

	/** 검사마다 3D가 멈추는 곳. 쿨러 높이는 옆판을 닫을 때 걸리므로 SIDE_PANEL [제안] */
	static final Map<CheckName, String> STEPS = Map.of(CheckName.GPU_LENGTH, "GPU", CheckName.GPU_THICKNESS, "GPU",
			CheckName.GPU_ASSUMED, "GPU", CheckName.COOLER_GPU, "GPU", CheckName.GPU_HEIGHT, "SIDE_PANEL",
			CheckName.COOLER_HEIGHT, "SIDE_PANEL", CheckName.RADIATOR_MOUNT, "RADIATOR", CheckName.COOLER_RAM, "COOLER",
			CheckName.PSU_LENGTH, "PSU");

	private final PcBuild build;

	private final List<CheckResult> results = new ArrayList<>();

	private PhysicalCheck(PcBuild build) {
		this.build = build;
	}

	/** CompatRules.check와 같은 모양. 통과한 검사도 남긴다 */
	public static List<CheckResult> check(PcBuild build) {
		PhysicalCheck rules = new PhysicalCheck(build);
		rules.gpuLength();
		rules.gpuHeight();
		rules.gpuThickness();
		rules.radiatorMount();
		rules.coolerHeight();
		rules.coolerGpu();
		rules.coolerRam();
		rules.psuLength();
		return List.copyOf(rules.results);
	}

	/** 3D가 멈출 단계: 불가 중 조립 순서가 가장 앞인 것. 불가가 없으면 null (API 3-5) */
	public static String stopAt(List<CheckResult> results) {
		return results.stream()
			.filter(result -> result.verdict() == Verdict.FAIL && STEPS.containsKey(result.check()))
			.map(result -> STEPS.get(result.check()))
			.min((a, b) -> Integer.compare(STEP_ORDER.indexOf(a), STEP_ORDER.indexOf(b)))
			.orElse(null);
	}

	// ---------- 그래픽카드 ----------

	private void gpuLength() {
		if (!applies(Kind.GPU, Kind.CASE)) return;
		Spec.Gpu gpu = build.spec(Kind.GPU, Spec.Gpu.class);
		Spec.Case pcCase = build.spec(Kind.CASE, Spec.Case.class);
		Double length = gpu == null ? null : gpu.lengthMm();
		Double max = pcCase == null ? null : pcCase.gpuMaxMm();
		if (length == null || max == null) {
			missing(length == null ? "그래픽카드" : "케이스", "그래픽카드 길이", length, max, Kind.GPU, Kind.CASE);
			return;
		}
		double room = exact(max - length);
		if (gpu.assumed() && gpu.tier() == null) {
			// 구형(가진 부품용) 그래픽카드를 두고 케이스만 바꿀 때: 가장 긴 제품도 여유 5mm 이상이면 통과, 아니면 불가 대신 주의 (01 5-1 v2.38)
			add(CheckName.GPU_ASSUMED, room < WARN_MARGIN_MM ? Verdict.WARN : Verdict.PASS, length, max,
					"제품에 따라 안 들어갈 수 있어요. 그래픽카드 길이를 확인하세요", Kind.GPU, Kind.CASE); // API 3-2 문구
			return;
		}
		if (room < 0) {
			add(CheckName.GPU_LENGTH, Verdict.FAIL, length, max, "그래픽카드가 케이스보다 " + mm(-room) + " 길어요", Kind.GPU,
					Kind.CASE); // API 3-5 예시
		} else {
			add(CheckName.GPU_LENGTH, room < WARN_MARGIN_MM ? Verdict.WARN : Verdict.PASS, length, max,
					"그래픽카드와 케이스 사이 여유가 " + mm(room) + "뿐이에요", Kind.GPU, Kind.CASE); // [제안]
			if (gpu.assumed() && room >= WARN_MARGIN_MM) {
				// 판매 칩셋인데 제품을 모름: 가장 긴 제품으로 판정하고 통과 대신 주의 (05 P10)
				add(CheckName.GPU_ASSUMED, Verdict.WARN, length, max, "제품을 몰라 가장 긴 제품으로 확인했어요. 내 제품을 고르면 정확해요", // [제안]
						Kind.GPU, Kind.CASE);
			}
		}
	}

	private void gpuHeight() {
		if (!applies(Kind.GPU, Kind.CASE)) return;
		Spec.Gpu gpu = build.spec(Kind.GPU, Spec.Gpu.class);
		Spec.Case pcCase = build.spec(Kind.CASE, Spec.Case.class);
		Double need = gpu == null || gpu.heightMm() == null ? null : gpu.heightMm() + GPU_CABLE_MM;
		Double max = pcCase == null ? null : pcCase.coolerMaxMm();
		if (need == null || max == null) {
			missing(need == null ? "그래픽카드" : "케이스", "전원 케이블 자리", need, max, Kind.GPU, Kind.CASE);
			return;
		}
		// 그래픽카드 높이 + 케이블 35mm > 케이스 쿨러 최대 높이면 주의. 주의까지만 (01 5-1 v1.11)
		double lack = exact(need - max);
		add(CheckName.GPU_HEIGHT, lack > 0 ? Verdict.WARN : Verdict.PASS, need, max,
				"전원 케이블이 옆판에 눌릴 수 있어요. 케이블 자리까지 " + mm(lack) + " 모자라요", Kind.GPU, Kind.CASE); // API 3-5 예시
	}

	private void gpuThickness() {
		if (!applies(Kind.GPU, Kind.CASE)) return;
		Spec.Gpu gpu = build.spec(Kind.GPU, Spec.Gpu.class);
		Spec.Case pcCase = build.spec(Kind.CASE, Spec.Case.class);
		Spec.Board board = build.spec(Kind.BOARD, Spec.Board.class);
		Double thick = gpu == null ? null : gpu.thickMm();
		Integer slots = pcCase == null ? null
				: pcCase.slotCount() != null ? pcCase.slotCount() : SLOTS_BY_BOARD.get(pcCase.maxBoard());
		int pos = board != null && board.x16SlotPos() != null ? board.x16SlotPos() : DEFAULT_X16_SLOT;
		Double space = slots == null ? null : exact((slots - pos + 1) * SLOT_PITCH_MM);
		if (thick == null || space == null) {
			missing(thick == null ? "그래픽카드" : "케이스", "그래픽카드 아래쪽 여유", thick, space, Kind.GPU, Kind.CASE);
			return;
		}
		// 남는 자리 = (슬롯 수 − 그래픽카드 슬롯 위치 + 1) × 20.3 − 두께. 5mm 미만이면 주의, 불가는 없음 (01 5-1 v2.38)
		double room = exact(space - thick);
		add(CheckName.GPU_THICKNESS, room < WARN_MARGIN_MM ? Verdict.WARN : Verdict.PASS, thick, space,
				room < 0 ? "그래픽카드가 케이스 아래쪽 자리보다 " + mm(-room) + " 두꺼워요. 아래쪽 공간을 확인하세요" // [제안]
						: "그래픽카드 아래쪽 여유가 " + mm(room) + "뿐이에요", // [제안]
				Kind.GPU, Kind.CASE);
	}

	// ---------- 쿨러 ----------

	private void radiatorMount() {
		if (!applies(Kind.COOLER, Kind.CASE)) return;
		Spec.Cooler cooler = build.spec(Kind.COOLER, Spec.Cooler.class);
		Spec.Case pcCase = build.spec(Kind.CASE, Spec.Case.class);
		if (cooler == null || !cooler.isLiquid()) return;
		Integer topFans = pcCase == null ? null : pcCase.radTopFans();
		Double radiator = cooler.radFans() == null ? null : radiatorMm(cooler.radFans());
		if (pcCase != null && (topFans == null || topFans == 0)) {
			// 윗면에 들어간다고 확인되지 않은 케이스는 라디에이터 크기와 상관없이 불가. 앞면은 1차에서 안 다룸 (01 5-1 v2.31)
			add(CheckName.RADIATOR_MOUNT, Verdict.FAIL, radiator, null, "이 케이스는 윗면에 라디에이터를 달 수 있는지 확인되지 않았어요", // [제안]
					Kind.COOLER, Kind.CASE);
			return;
		}
		if (radiator == null || topFans == null) {
			missing(radiator == null ? "라디에이터" : "케이스", "케이스 윗면 장착", radiator,
					topFans == null ? null : radiatorMm(topFans), Kind.COOLER, Kind.CASE);
			return;
		}
		double top = radiatorMm(topFans);
		add(CheckName.RADIATOR_MOUNT, radiator <= top ? Verdict.PASS : Verdict.FAIL, radiator, top,
				"라디에이터(" + mm(radiator) + ")가 케이스 윗면 자리(" + mm(top) + ")보다 커요", Kind.COOLER, Kind.CASE); // [제안]
	}

	private void coolerHeight() {
		if (!applies(Kind.COOLER, Kind.CASE)) return;
		Spec.Cooler cooler = build.spec(Kind.COOLER, Spec.Cooler.class);
		Spec.Case pcCase = build.spec(Kind.CASE, Spec.Case.class);
		if (cooler != null && cooler.isLiquid()) return;
		Double height = cooler == null ? null : cooler.heightMm();
		Double max = pcCase == null ? null : pcCase.coolerMaxMm();
		if (height == null || max == null) {
			missing(height == null ? "쿨러" : "케이스", "쿨러 높이", height, max, Kind.COOLER, Kind.CASE);
			return;
		}
		double room = exact(max - height);
		if (room < 0) {
			add(CheckName.COOLER_HEIGHT, Verdict.FAIL, height, max, "쿨러가 케이스보다 " + mm(-room) + " 높아요", Kind.COOLER,
					Kind.CASE); // [제안]
		} else {
			add(CheckName.COOLER_HEIGHT, room < WARN_MARGIN_MM ? Verdict.WARN : Verdict.PASS, height, max,
					"쿨러와 옆판 사이 여유가 " + mm(room) + "뿐이에요", Kind.COOLER, Kind.CASE); // [제안]
		}
	}

	private void coolerGpu() {
		if (!applies(Kind.COOLER, Kind.GPU)) return;
		Spec.Cooler cooler = build.spec(Kind.COOLER, Spec.Cooler.class);
		Spec.Board board = build.spec(Kind.BOARD, Spec.Board.class);
		if (cooler != null && cooler.isLiquid()) return;
		if (board != null && "M-ITX".equals(board.formFactor()) && board.cpuToX16Mm() == null) {
			// M-ITX는 거리를 잰 보드가 없어 판정하지 못함 (01 5-1 v2.38, API 3-9)
			add(CheckName.DATA_MISSING, Verdict.WARN, null, null, "M-ITX 보드는 쿨러와 그래픽카드 사이를 확인하지 못했어요", // [제안]
					Kind.COOLER, Kind.GPU);
			return;
		}
		Double width = cooler == null ? null : cooler.widthMm();
		Double knownDistance = board == null ? null : board.cpuToX16Mm();
		if (width == null) {
			missing("쿨러", "쿨러와 그래픽카드 사이", null, knownDistance, Kind.COOLER, Kind.GPU);
			return;
		}
		double distance = knownDistance != null ? knownDistance : DEFAULT_CPU_TO_X16_MM;
		// 여유 = CPU에서 슬롯까지 거리 − 쿨러 폭 ÷ 2 − 뒤판 5mm. 5mm 미만이면 주의, 불가는 없음 (01 5-1 v2.38)
		double need = exact(width / 2 + GPU_BACKPLATE_MM);
		double room = exact(distance - need);
		add(CheckName.COOLER_GPU, room < WARN_MARGIN_MM ? Verdict.WARN : Verdict.PASS, need, distance,
				room < 0 ? "쿨러가 그래픽카드 자리에 " + mm(-room) + " 걸칠 수 있어요" // [제안]
						: "쿨러와 그래픽카드 사이 여유가 " + mm(room) + "뿐이에요", // [제안]
				Kind.COOLER, Kind.GPU);
	}

	private void coolerRam() {
		if (!applies(Kind.COOLER, Kind.RAM)) return;
		Spec.Cooler cooler = build.spec(Kind.COOLER, Spec.Cooler.class);
		Spec.Ram ram = build.spec(Kind.RAM, Spec.Ram.class);
		if (cooler == null || cooler.isLiquid()) return; // 수랭이면 보지 않는다 (01 5-1 v2.33)
		if (ram == null || ram.heightMm() == null) {
			// 스크린샷으로 읽은 램은 높이를 모름 (01 5-1 v2.41, API 3-9)
			add(CheckName.DATA_MISSING, Verdict.WARN, null, TALL_RAM_MM, "램 높이를 몰라 쿨러에 닿는지 확인하지 못했어요",
					Kind.COOLER, Kind.RAM);
			return;
		}
		add(CheckName.COOLER_RAM, ram.heightMm() >= TALL_RAM_MM ? Verdict.WARN : Verdict.PASS, ram.heightMm(),
				TALL_RAM_MM, "쿨러와 램이 닿을 수 있으니 확인하세요", Kind.COOLER, Kind.RAM); // 01 5-1 v2.33 문구
	}

	// ---------- 파워 ----------

	private void psuLength() {
		if (!applies(Kind.PSU, Kind.CASE)) return;
		Spec.Psu psu = build.spec(Kind.PSU, Spec.Psu.class);
		Spec.Case pcCase = build.spec(Kind.CASE, Spec.Case.class);
		Double length = psu == null ? null : psu.lengthMm();
		Double max = pcCase == null ? null : pcCase.psuMaxMm();
		if (length == null || max == null) {
			missing(length == null ? "파워" : "케이스", "파워 길이", length, max, Kind.PSU, Kind.CASE);
			return;
		}
		double room = exact(max - length);
		if (room < 0) {
			add(CheckName.PSU_LENGTH, Verdict.FAIL, length, max, "파워가 케이스 자리보다 " + mm(-room) + " 길어요", Kind.PSU,
					Kind.CASE); // [제안]
		} else {
			add(CheckName.PSU_LENGTH, room < WARN_MARGIN_MM ? Verdict.WARN : Verdict.PASS, length, max,
					"파워 자리 여유가 " + mm(room) + "뿐이에요", Kind.PSU, Kind.CASE); // [제안]
		}
	}

	// ---------- 도우미 ----------

	/** CompatRules와 같다: 모두 골랐고, 그중 새로 사는 부품이 하나라도 있나 (P26, API 3-5) */
	private boolean applies(Kind... kinds) {
		return Arrays.stream(kinds).noneMatch(kind -> build.all(kind).isEmpty())
				&& !Arrays.stream(kinds).flatMap(kind -> build.all(kind).stream()).allMatch(Part::owned);
	}

	/** over는 모자란 만큼, 통과면 0 (CheckResult). 통과면 문구 없음 */
	private void add(CheckName check, Verdict verdict, Double actual, Double limit, String message, Kind... kinds) {
		Double over = actual == null || limit == null ? null : Math.max(0, round1(actual - limit));
		results.add(new CheckResult(check, verdict, List.of(kinds), actual, limit, over, "mm",
				verdict == Verdict.PASS ? null : message));
	}

	/** 값이 없어 검사를 못 함 → 통과가 아니라 주의 (05 P9). 아는 쪽 값은 남긴다. 문구는 API 3-3 예시 꼴 [제안] */
	private void missing(String part, String what, Double actual, Double limit, Kind... kinds) {
		results.add(new CheckResult(CheckName.DATA_MISSING, Verdict.WARN, List.of(kinds), actual, limit, null, "mm",
				part + " 치수를 몰라 " + what + objectParticle(what) + " 확인하지 못했어요"));
	}

	/** 라디에이터 팬 수 → 크기 (2=240mm, 3=360mm) */
	static double radiatorMm(int fans) {
		return fans * 120.0;
	}

	/** 받침이 있으면 "을", 없으면 "를" */
	static String objectParticle(String word) {
		char last = word.charAt(word.length() - 1);
		if (last < 0xAC00 || last > 0xD7A3) return "를";
		return (last - 0xAC00) % 28 == 0 ? "를" : "을";
	}

	/** 판정 비교용. 치수는 0.1mm 단위지만 쿨러 폭 ÷ 2가 0.05mm 단위라 0.01mm까지 본다 */
	static double exact(double value) {
		return Math.round(value * 100) / 100.0;
	}

	static double round1(double value) {
		return Math.round(value * 10) / 10.0;
	}

	/** 38.0 → "38mm", 2.3 → "2.3mm" */
	static String mm(double value) {
		double rounded = round1(value);
		return (rounded == Math.rint(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded)) + "mm";
	}

}
