package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;

/** 게임 목적 견적. 규칙은 문서 레포 01-problem.md 5-1이다. 한 번 만들어 한 요청에만 쓴다. */
public final class GameRecommender {

	/** 낮은 등급부터. 우리가 파는 것만 적는다 */
	private static final Map<Brand, List<String>> GPUS = Map.of(Brand.NVIDIA,
			List.of("RTX 5050", "RTX 5060", "RTX 5060 Ti 16GB", "RTX 5070", "RTX 5070 Ti", "RTX 5080", "RTX 5090"),
			Brand.AMD, List.of("RX 7600", "RX 9060 XT 8GB", "RX 9060 XT 16GB", "RX 9070", "RX 9070 XT"));

	private static final Map<String, String> GPU_TIERS = Map.ofEntries(Map.entry("RTX 5050", "입문"),
			Map.entry("RX 7600", "입문"), Map.entry("RTX 5060", "보급"), Map.entry("RX 9060 XT 8GB", "보급"),
			Map.entry("RTX 5060 Ti 16GB", "중급"), Map.entry("RX 9060 XT 16GB", "중급"), Map.entry("RTX 5070", "중상급"),
			Map.entry("RX 9070", "중상급"), Map.entry("RTX 5070 Ti", "상급"), Map.entry("RX 9070 XT", "상급"),
			Map.entry("RTX 5080", "최상급"), Map.entry("RTX 5090", "최상급"));

	private static final List<String> TIERS = List.of("입문", "보급", "중급", "중상급", "상급", "최상급");

	/** 낮은 등급부터 (AMD, 인텔). 작업용 9950X는 게임 견적에 쓰지 않는다 */
	private static final List<List<String>> CPUS = List.of(List.of("7500F", "225F"), List.of("9600X", "250K Plus"),
			List.of("7800X3D", "270K Plus"), List.of("9800X3D", "285K"));

	/** 예상 성능이 좋은 브랜드부터, 같으면 싼 것부터 */
	static final Comparator<Side> BETTER_FIRST = Comparator
		.comparing((Side side) -> rank(side.options().getFirst().performance()))
		.thenComparing(side -> side.options().getFirst().total());

	private record Pair(String gpu, String cpu, Memory memory) {
	}

	private final BuildFinder finder;

	private final FrameTable frames;

	private final Map<Pair, Priced> found = new HashMap<>();

	/** @param items 만들 수 없으면 null */
	private record Priced(Pair pair, List<Item> items, int total) {
	}

	public GameRecommender(List<Item> shop, FrameTable frames, Compatibility compatibility) {
		this.finder = new BuildFinder(shop, compatibility);
		this.frames = frames;
	}

	public Recommendation recommend(GameGoal goal, int budget) {
		GradeTable.Row row = GradeTable.find(goal);
		List<Side> sides = new ArrayList<>();
		row.gpus().forEach((brand, gpu) -> {
			List<Option> options = options(goal, budget, brand, gpu, row.cpus());
			if (!options.isEmpty()) sides.add(new Side(brand, options));
		});
		if (sides.isEmpty()) return new Recommendation(List.of(), minimum(row));
		sides.sort(BETTER_FIRST);
		return new Recommendation(sides, null);
	}

	/** 예산 안에 드는 견적이 없으면 빈 목록 */
	private List<Option> options(GameGoal goal, int budget, Brand brand, String gpu, List<String> cpus) {
		String tier = GPU_TIERS.get(gpu);
		Priced full = cheapest(cpus.stream().map(cpu -> new Pair(gpu, cpu, Memory.basic(tier))));
		if (full != null && full.total() <= budget) return List.of(option(Variant.ENOUGH, full, goal, budget));
		if (goal.group() == GameGroup.LIGHT) return List.of();
		Memory less = Memory.lowered(tier);
		Priced lowered = less == null ? null : cheapest(cpus.stream().map(cpu -> new Pair(gpu, cpu, less)));
		boolean fits = lowered != null && lowered.total() <= budget;
		// 게임은 32GB로 충분해서, 최상급은 낮춰도 목표를 맞춘 견적으로 본다
		if (fits && tier.equals("최상급")) return List.of(option(Variant.ENOUGH, lowered, goal, budget));
		Priced best = fits ? lowered : bestWithin(goal, budget, brand, gpu, cpus);
		if (best == null) return List.of();
		Option inBudget = option(Variant.IN_BUDGET, best, goal, budget);
		// 이미 목표를 넘었으면 더 비싼 견적을 권하지 않는다
		if (rank(inBudget.performance()) == Level.GOOD.ordinal())
			return List.of(option(Variant.ENOUGH, best, goal, budget));
		return full == null ? List.of(inBudget) : List.of(inBudget, option(Variant.MEET_GOAL, full, goal, budget));
	}

	/**
	 * [제안] 급 표보다 높지 않은 그래픽카드와 CPU 중에서 예산 안에 들고 프레임이 가장 높은 것. 프레임이 같으면 램을 낮추지 않은 것, 그다음 싼 것.
	 * 프레임 값이 있는 것이 없으면 등급이 가장 높은 그래픽카드를 쓴다.
	 */
	private Priced bestWithin(GameGoal goal, int budget, Brand brand, String topGpu, List<String> topCpus) {
		List<String> gpus = GPUS.get(brand);
		Comparator<Priced> byFrame = Comparator.comparingDouble(priced -> -fps(priced.pair(), goal));
		return upTo(brand, topGpu, topCpus).map(this::price)
			.filter(priced -> priced.items() != null && priced.total() <= budget)
			.min(byFrame.thenComparing(priced -> fps(priced.pair(), goal) < 0 ? -gpus.indexOf(priced.pair().gpu()) : 0)
				.thenComparing(priced -> priced.pair().memory().isLowered())
				.thenComparing(Priced::total))
			.orElse(null);
	}

	/** 급 표보다 높지 않은 모든 짝 */
	private static Stream<Pair> upTo(Brand brand, String topGpu, List<String> topCpus) {
		List<String> cpus = cpusUpTo(topCpus);
		return gpusUpTo(brand, topGpu).stream()
			.flatMap(gpu -> memories(gpu).flatMap(memory -> cpus.stream().map(cpu -> new Pair(gpu, cpu, memory))));
	}

	/** 낮은 등급부터 이 그래픽카드까지 */
	static List<String> gpusUpTo(Brand brand, String top) {
		return GPUS.get(brand).subList(0, GPUS.get(brand).indexOf(top) + 1);
	}

	/** 낮은 등급부터 이 중 가장 높은 등급까지 */
	static List<String> cpusUpTo(List<String> top) {
		int topTier = top.stream().mapToInt(GameRecommender::cpuTier).max().orElseThrow();
		return CPUS.subList(0, topTier + 1).stream().flatMap(List::stream).toList();
	}

	/** 우리가 파는 그래픽카드의 등급 */
	static String tierOf(String gpu) {
		return GPU_TIERS.get(gpu);
	}

	/** 파는 그래픽카드를 낮은 등급부터. 등급이 같으면 엔비디아가 앞이다 */
	static List<String> gpusByTier() {
		return Stream.of(Brand.values())
			.flatMap(brand -> GPUS.get(brand).stream())
			.sorted(Comparator.comparing(gpu -> TIERS.indexOf(GPU_TIERS.get(gpu))))
			.toList();
	}

	/** 급 표에 나오는 CPU 모델 이름 */
	static List<String> cpuModels() {
		return CPUS.stream().flatMap(List::stream).toList();
	}

	private static Stream<Memory> memories(String gpu) {
		String tier = GPU_TIERS.get(gpu);
		return Stream.of(Memory.basic(tier), Memory.lowered(tier)).filter(Objects::nonNull);
	}

	static int cpuTier(String cpu) {
		for (int tier = 0; tier < CPUS.size(); tier++) {
			if (CPUS.get(tier).contains(cpu)) return tier;
		}
		throw new IllegalArgumentException("등급을 모르는 CPU: " + cpu);
	}

	/** 값이 없으면 -1 */
	private double fps(Pair pair, GameGoal goal) {
		Frame gpu = frames.gpu(pair.gpu(), goal);
		Frame cpu = frames.cpu(pair.cpu(), goal);
		return gpu == null || cpu == null ? -1 : Math.min(gpu.fps(), cpu.fps());
	}

	/** 만들 수 있는 것 중 가장 싼 것. 없으면 null */
	private Priced cheapest(Stream<Pair> pairs) {
		return pairs.map(this::price)
			.filter(priced -> priced.items() != null)
			.min(Comparator.comparing(Priced::total))
			.orElse(null);
	}

	private Priced price(Pair pair) {
		return found.computeIfAbsent(pair, key -> {
			List<Item> items = finder.cheapest(key.gpu(), key.cpu(), key.memory());
			return new Priced(key, items, items == null ? 0 : BuildFinder.total(items));
		});
	}

	private Option option(Variant variant, Priced priced, GameGoal goal, int budget) {
		Pair pair = priced.pair();
		return new Option(variant, priced.items(), priced.total(), priced.total() - budget,
				Performance.judge(goal, pair.gpu(), pair.cpu(), frames), null);
	}

	/** 이 조건에서 추천할 수 있는 견적 중 가장 싼 것의 총액. 이 예산이면 견적이 나온다 */
	private Integer minimum(GradeTable.Row row) {
		Priced lowest = cheapest(row.gpus().entrySet().stream().flatMap(entry -> upTo(entry.getKey(), entry.getValue(), row.cpus())));
		return lowest == null ? null : lowest.total();
	}

	/** 판정이 좋은 것부터. 판정이 없으면 맨 뒤 */
	private static int rank(Performance performance) {
		return performance.level() == null ? Level.values().length
				: performance.level().ordinal();
	}

}
