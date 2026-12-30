package com.fivemeowtes.pcbuild.check.domain.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 규격 · 전력 · 발열 · 부품 균형 판정. 기준은 문서 레포 01-problem.md 5-1이다. */
public final class CompatRules {

	private static final int REST_POWER_W = 80;

	/** 작은 것부터 */
	private static final List<String> BOARD_SIZES = List.of("M-ITX", "M-ATX", "ATX");

	private static final List<String> GPU_TIERS = List.of("입문", "보급", "중급", "중상급", "상급", "최상급");

	private static final int TOP_TIER = GPU_TIERS.size() - 1;

	/** 낮은 것부터. 표에 없는 칩셋(가진 보드)은 비교하지 않는다 */
	private static final List<List<String>> CHIPSETS = List.of(List.of("A620", "B650", "B850", "X870"),
			List.of("H810", "B860", "Z890"));

	/** CPU 등급마다 기본 보드 칩셋 (AMD, 인텔) */
	private static final Map<String, List<String>> DEFAULT_CHIPSETS = Map.of("입문", List.of("A620", "H810"), "보급",
			List.of("B650", "B860"), "중상급", List.of("B650", "B860"), "상급", List.of("B850", "Z890"), "작업 최상급",
			List.of("X870", "Z890"));

	private final PcBuild build;

	private final List<CheckResult> results = new ArrayList<>();

	private CompatRules(PcBuild build) {
		this.build = build;
	}

	public static List<CheckResult> check(PcBuild build) {
		CompatRules rules = new CompatRules(build);
		rules.socket();
		rules.ramType();
		rules.boardSize();
		rules.power();
		rules.cooling();
		rules.ramBalance();
		rules.gpuBalance();
		rules.boardBalance();
		return List.copyOf(rules.results);
	}

	private void socket() {
		if (!applies(Kind.CPU, Kind.BOARD)) return;
		Spec.Cpu cpu = build.spec(Kind.CPU, Spec.Cpu.class);
		Spec.Board board = build.spec(Kind.BOARD, Spec.Board.class);
		String cpuSocket = cpu == null ? null : cpu.socket();
		String boardSocket = board == null ? null : board.socket();
		if (cpuSocket == null || boardSocket == null) {
			missing("소켓을 몰라 CPU와 메인보드가 맞는지 확인하지 못했어요", cpuSocket == null ? Kind.CPU : null,
					boardSocket == null ? Kind.BOARD : null);
			return;
		}
		fits(CheckName.SOCKET, cpuSocket.equals(boardSocket),
				"CPU와 메인보드의 소켓이 달라요. CPU는 %s, 메인보드는 %s".formatted(cpuSocket, boardSocket), Kind.CPU, Kind.BOARD);
	}

	/** 램은 보드와 CPU 둘 다에 맞아야 한다 */
	private void ramType() {
		boolean withBoard = applies(Kind.RAM, Kind.BOARD);
		boolean withCpu = applies(Kind.RAM, Kind.CPU);
		if (!withBoard && !withCpu) return;
		Spec.Ram ram = build.spec(Kind.RAM, Spec.Ram.class);
		Spec.Board board = build.spec(Kind.BOARD, Spec.Board.class);
		Spec.Cpu cpu = build.spec(Kind.CPU, Spec.Cpu.class);
		String ramType = ram == null ? null : ram.ramType();
		String boardType = board == null ? null : board.ramType();
		String cpuTypes = cpu == null ? null : cpu.ramTypes();
		boolean boardMissing = withBoard && boardType == null;
		boolean cpuMissing = withCpu && cpuTypes == null;

		boolean differs = ramType != null && (withBoard && boardType != null && !boardType.equals(ramType)
				|| withCpu && cpuTypes != null && !List.of(cpuTypes.split("/")).contains(ramType));
		if (!differs && (ramType == null || boardMissing || cpuMissing)) {
			missing("램 종류를 몰라 맞는지 확인하지 못했어요", ramType == null ? Kind.RAM : null, boardMissing ? Kind.BOARD : null,
					cpuMissing ? Kind.CPU : null);
			return;
		}
		Kind[] kinds = Stream.of(Kind.RAM, withBoard ? Kind.BOARD : null, withCpu ? Kind.CPU : null)
			.filter(kind -> kind != null)
			.toArray(Kind[]::new);
		fits(CheckName.RAM_TYPE, !differs, "%s 램은 이 메인보드나 CPU에 맞지 않아요".formatted(ramType), kinds);
	}

	private void boardSize() {
		if (!applies(Kind.BOARD, Kind.CASE)) return;
		Spec.Board board = build.spec(Kind.BOARD, Spec.Board.class);
		Spec.Case pcCase = build.spec(Kind.CASE, Spec.Case.class);
		int size = board == null ? -1 : BOARD_SIZES.indexOf(String.valueOf(board.formFactor()));
		int max = pcCase == null ? -1 : BOARD_SIZES.indexOf(String.valueOf(pcCase.maxBoard()));
		if (size < 0 || max < 0) {
			missing("크기를 몰라 메인보드가 케이스에 들어가는지 확인하지 못했어요", size < 0 ? Kind.BOARD : null,
					max < 0 ? Kind.CASE : null);
			return;
		}
		fits(CheckName.BOARD_SIZE, size <= max, "메인보드가 케이스보다 커요. 메인보드는 %s, 케이스는 %s까지"
			.formatted(BOARD_SIZES.get(size), BOARD_SIZES.get(max)), Kind.BOARD, Kind.CASE);
	}

	/** (CPU + 그래픽카드 + 80W) × 1.3 ≤ 파워. 소수 오차가 없게 10배 한 정수로 비교한다 */
	private void power() {
		Spec.Gpu gpu = build.spec(Kind.GPU, Spec.Gpu.class);
		Spec.Psu psu = build.spec(Kind.PSU, Spec.Psu.class);
		Integer gpuW = gpu == null ? null : gpu.powerW();
		Integer psuW = psu == null ? null : psu.watt();
		boolean isShort = false;

		if (applies(Kind.CPU, Kind.GPU, Kind.PSU)) {
			Spec.Cpu cpu = build.spec(Kind.CPU, Spec.Cpu.class);
			Integer cpuW = cpu == null ? null : cpu.maxPowerW();
			if (psuW == null) {
				missing("파워 용량을 몰라 확인하지 못했어요", Kind.PSU);
			}
			else if (cpuW == null || gpuW == null) {
				missing("전력을 몰라 파워가 충분한지 확인하지 못했어요", cpuW == null ? Kind.CPU : null,
						gpuW == null ? Kind.GPU : null);
			}
			else {
				int need = (cpuW + gpuW + REST_POWER_W) * 13;
				isShort = need > psuW * 10;
				measured(CheckName.PSU_POWER, isShort ? Verdict.FAIL : Verdict.PASS, need, psuW * 10, "파워가 %dW 모자라요",
						Kind.CPU, Kind.GPU, Kind.PSU);
			}
		}

		// 계산식에서 이미 모자라면 권장 파워는 따로 알리지 않는다
		if (isShort || !applies(Kind.GPU, Kind.PSU) || psuW == null || gpu == null || gpu.recommendedPsuW() == null) return;
		int recommended = gpu.recommendedPsuW();
		measured(CheckName.PSU_RECOMMENDED, psuW < recommended ? Verdict.WARN : Verdict.PASS, recommended * 10, psuW * 10,
				"제조사 권장 %dW, 지금 %dW".formatted(recommended, psuW), Kind.GPU, Kind.PSU);
	}

	/** 쿨러 등급 ≥ CPU 발열 × 1.1 */
	private void cooling() {
		if (!applies(Kind.CPU, Kind.COOLER)) return;
		Spec.Cpu cpu = build.spec(Kind.CPU, Spec.Cpu.class);
		Spec.Cooler cooler = build.spec(Kind.COOLER, Spec.Cooler.class);
		Integer cpuW = cpu == null ? null : cpu.maxPowerW();
		Integer coolerW = cooler == null ? null : cooler.tdpW();
		if (coolerW == null) {
			missing("쿨러를 몰라 CPU 열을 식힐 수 있는지 확인하지 못했어요", Kind.COOLER);
			return;
		}
		if (cpuW == null) {
			missing("CPU 발열을 몰라 쿨러가 충분한지 확인하지 못했어요", Kind.CPU);
			return;
		}
		int need = cpuW * 11;
		Verdict verdict = coolerW * 10 >= need ? Verdict.PASS : coolerW >= cpuW ? Verdict.WARN : Verdict.FAIL;
		measured(CheckName.COOLER_POWER, verdict, need, coolerW * 10,
				verdict == Verdict.WARN ? "쿨러 여유가 %dW 모자라요" : "쿨러가 CPU 열을 다 식히지 못해요. %dW 모자라요", Kind.CPU, Kind.COOLER);
	}

	/** 그래픽카드 등급의 기본 용량과, 작업용 9950X의 64GB 중 큰 쪽과 비교한다 */
	private void ramBalance() {
		Spec.Ram ram = build.spec(Kind.RAM, Spec.Ram.class);
		if (ram == null || ram.totalGb() == null) return;
		Spec.Cpu cpu = build.spec(Kind.CPU, Spec.Cpu.class);
		if (applies(Kind.CPU, Kind.RAM) && isWork() && cpu != null && "작업 최상급".equals(cpu.tier())) {
			atLeast(CheckName.BALANCE_RAM, ram.totalGb(), 64, "이 CPU로 작업할 때는 램 %dGB를 추천해요. 지금 %dGB", Kind.CPU,
					Kind.RAM);
			return;
		}
		int tier = gpuTier();
		if (tier < 0 || !applies(Kind.GPU, Kind.RAM)) return;
		// 게임은 최상급 그래픽카드도 32GB면 충분하다
		int base = tier == 0 ? 16 : tier == TOP_TIER && build.purpose() != Purpose.GAME ? 64 : 32;
		atLeast(CheckName.BALANCE_RAM, ram.totalGb(), base, "이 그래픽카드에는 램 %dGB를 추천해요. 지금 %dGB", Kind.GPU,
				Kind.RAM);
	}

	/** 그래픽카드 등급으로 정하는 기본값과 비교한다. 가진 그래픽카드처럼 등급이 없으면 보지 않는다 */
	private void gpuBalance() {
		int tier = gpuTier();
		if (tier < 0) return;
		boolean isUpper = tier >= GPU_TIERS.indexOf("중상급");

		List<Integer> capacities = build.all(Kind.STORAGE)
			.stream()
			.map(part -> part.spec() instanceof Spec.Storage storage ? storage.capacityGb() : null)
			.toList();
		if (applies(Kind.GPU, Kind.STORAGE) && !capacities.stream().anyMatch(gb -> gb == null)) {
			int base = (tier == TOP_TIER ? 2000 : 1000) + (isWork() ? 1000 : 0);
			atLeast(CheckName.BALANCE_STORAGE, capacities.stream().mapToInt(Integer::intValue).sum(), base,
					"이 견적에는 저장장치 %dGB를 추천해요. 지금 %dGB", Kind.GPU, Kind.STORAGE);
		}
		Spec.Psu psu = build.spec(Kind.PSU, Spec.Psu.class);
		if (applies(Kind.GPU, Kind.PSU) && psu != null && psu.efficiency() != null) {
			balance(CheckName.BALANCE_PSU, !isUpper || psu.efficiency().equals("GOLD"),
					"이 그래픽카드에는 골드 등급 파워를 추천해요", Kind.GPU, Kind.PSU);
		}
		Spec.Case pcCase = build.spec(Kind.CASE, Spec.Case.class);
		if (applies(Kind.GPU, Kind.CASE) && pcCase != null && pcCase.frontType() != null
				&& pcCase.hasIntakeFan() != null) {
			balance(CheckName.BALANCE_CASE, !isUpper || pcCase.frontType().equals("MESH") || pcCase.hasIntakeFan(),
					"케이스 앞면이 막혀 있고 바람을 넣는 팬이 없어 그래픽카드가 뜨거워질 수 있어요", Kind.GPU, Kind.CASE);
		}
	}

	private void boardBalance() {
		if (!applies(Kind.CPU, Kind.BOARD)) return;
		Spec.Cpu cpu = build.spec(Kind.CPU, Spec.Cpu.class);
		Spec.Board board = build.spec(Kind.BOARD, Spec.Board.class);
		if (cpu == null || cpu.tier() == null || board == null || board.chipset() == null) return;
		List<String> defaults = DEFAULT_CHIPSETS.getOrDefault(cpu.tier(), List.of());
		for (int brand = 0; brand < defaults.size(); brand++) {
			int actual = CHIPSETS.get(brand).indexOf(board.chipset());
			if (actual < 0) continue;
			String base = defaults.get(brand);
			balance(CheckName.BALANCE_BOARD, actual >= CHIPSETS.get(brand).indexOf(base),
					"이 CPU에는 %s 메인보드를 추천해요. 지금 %s".formatted(base, board.chipset()), Kind.CPU, Kind.BOARD);
		}
	}

	/** 등급이 없으면 -1 */
	private int gpuTier() {
		Spec.Gpu gpu = build.spec(Kind.GPU, Spec.Gpu.class);
		return gpu == null ? -1 : GPU_TIERS.indexOf(String.valueOf(gpu.tier()));
	}

	private boolean isWork() {
		return build.purpose() == Purpose.VIDEO || build.purpose() == Purpose.LOCAL_AI;
	}

	/** 모두 골랐고, 그중 새로 사는 부품이 하나라도 있나. 쓰던 부품끼리는 이미 같이 쓰고 있어 보지 않는다 */
	private boolean applies(Kind... kinds) {
		return Arrays.stream(kinds).noneMatch(kind -> build.all(kind).isEmpty())
				&& !Arrays.stream(kinds).flatMap(kind -> build.all(kind).stream()).allMatch(Part::owned);
	}

	private void missing(String message, Kind... kinds) {
		add(CheckName.DATA_MISSING, Verdict.WARN, message, kinds);
	}

	private void fits(CheckName check, boolean isFit, String message, Kind... kinds) {
		add(check, isFit ? Verdict.PASS : Verdict.FAIL, message, kinds);
	}

	private void balance(CheckName check, boolean isEnough, String message, Kind... kinds) {
		add(check, isEnough ? Verdict.PASS : Verdict.WARN, message, kinds);
	}

	private void atLeast(CheckName check, int actual, int base, String message, Kind... kinds) {
		boolean isEnough = actual >= base;
		results.add(new CheckResult(check, isEnough ? Verdict.PASS : Verdict.WARN, List.of(kinds), (double) base,
				(double) actual, (double) Math.max(0, base - actual), "GB",
				isEnough ? null : message.formatted(base, actual)));
	}

	/** need와 limit은 W의 10배. 문구의 모자란 W는 올림해서, 그만큼 채우면 꼭 통과하게 한다 */
	private void measured(CheckName check, Verdict verdict, int need, int limit, String message, Kind... kinds) {
		int over = Math.max(0, need - limit);
		results.add(new CheckResult(check, verdict, List.of(kinds), need / 10.0, limit / 10.0, over / 10.0, "W",
				verdict == Verdict.PASS ? null : message.formatted((over + 9) / 10)));
	}

	private void add(CheckName check, Verdict verdict, String message, Kind... kinds) {
		List<Kind> related = Arrays.stream(kinds).filter(kind -> kind != null).toList();
		results.add(new CheckResult(check, verdict, related, null, null, null, null,
				verdict == Verdict.PASS ? null : message));
	}

}
