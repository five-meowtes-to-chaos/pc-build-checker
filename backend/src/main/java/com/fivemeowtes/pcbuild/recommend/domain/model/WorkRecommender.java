package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;

/** 영상 편집과 로컬 AI 견적. 규칙은 문서 레포 01-problem.md 5-1이다. 한 번 만들어 한 요청에만 쓴다. */
public final class WorkRecommender {

	private final List<Item> shop;

	private final BuildFinder finder;

	private final Map<String, Optional<Priced>> found = new HashMap<>();

	private record Priced(String cpu, Level level, int vramGb, boolean isRamLowered, List<Item> items, int total) {
	}

	public WorkRecommender(List<Item> shop, Compatibility compatibility) {
		this.shop = shop;
		this.finder = new BuildFinder(shop, compatibility);
	}

	/** 엔비디아를 늘 앞에 둔다 */
	public Recommendation recommend(WorkGoal goal, int budget) {
		GradeTable.Row row = GradeTable.find(goal);
		List<Side> sides = new ArrayList<>();
		for (Brand brand : Brand.values()) {
			if (!row.gpus().containsKey(brand)) continue;
			List<Option> options = options(goal, budget, brand, row);
			if (!options.isEmpty()) sides.add(new Side(brand, options));
		}
		return sides.isEmpty() ? new Recommendation(List.of(), minimum(goal, row)) : new Recommendation(sides, null);
	}

	/** 예산 안에 드는 견적이 없으면 빈 목록 */
	private List<Option> options(WorkGoal goal, int budget, Brand brand, GradeTable.Row row) {
		Priced full = row.cpus()
			.stream()
			.map(cpu -> price(goal, row.gpus().get(brand), cpu, fullMemory(goal, row.gpus().get(brand))))
			.flatMap(Optional::stream)
			.min(Comparator.comparing(Priced::total))
			.orElse(null);
		if (full != null && full.total() <= budget) return List.of(option(Variant.ENOUGH, full, budget));
		Priced best = upTo(goal, brand, row).filter(priced -> priced.total() <= budget).min(betterFirst(row.cpus())).orElse(null);
		if (best == null) return List.of();
		// 이미 쾌적이면 더 비싼 견적을 권하지 않는다
		if (best.level() == Level.GOOD) return List.of(option(Variant.ENOUGH, best, budget));
		Option inBudget = option(Variant.IN_BUDGET, best, budget);
		return full == null ? List.of(inBudget) : List.of(inBudget, option(Variant.MEET_GOAL, full, budget));
	}

	/** 예상 성능, 낮추지 않은 램 (12/30 확정, PM), [제안] 그래픽카드 메모리, 표에 있는 CPU, CPU 등급 순으로 좋은 것. 다 같으면 싼 것 */
	private static Comparator<Priced> betterFirst(List<String> wantedCpus) {
		return Comparator.comparing(Priced::level)
			.thenComparing(Priced::isRamLowered)
			.thenComparing(priced -> -priced.vramGb())
			.thenComparing(priced -> !wantedCpus.contains(priced.cpu()))
			.thenComparing(priced -> -GameRecommender.cpuTier(priced.cpu()))
			.thenComparing(Priced::total);
	}

	/** 표보다 높지 않은 그래픽카드와 CPU로 만들 수 있는 모든 견적. 영상 편집은 램을 한 단계 낮춘 것도 넣는다 (12/30 확정, PM) */
	private Stream<Priced> upTo(WorkGoal goal, Brand brand, GradeTable.Row row) {
		List<String> cpus = GameRecommender.cpusUpTo(row.cpus());
		return GameRecommender.gpusUpTo(brand, row.gpus().get(brand))
			.stream()
			.flatMap(gpu -> memories(goal, gpu).flatMap(memory -> cpus.stream().map(cpu -> price(goal, gpu, cpu, memory))))
			.flatMap(Optional::stream);
	}

	private static Memory fullMemory(WorkGoal goal, String gpu) {
		return Memory.forWork(GameRecommender.tierOf(gpu), goal.neededRamGb());
	}

	private static Stream<Memory> memories(WorkGoal goal, String gpu) {
		return Stream.of(fullMemory(goal, gpu), Memory.loweredForWork(GameRecommender.tierOf(gpu), goal.neededRamGb()))
			.filter(Objects::nonNull);
	}

	/** 만들 수 없거나 그래픽카드 메모리를 모르면 비어 있다 */
	private Optional<Priced> price(WorkGoal goal, String gpu, String cpu, Memory memory) {
		return found.computeIfAbsent(gpu + "/" + cpu + "/" + memory.gb(), key -> {
			Integer vramGb = shop.stream()
				.filter(item -> item.kind() == Kind.GPU && gpu.equals(item.text("chipset")))
				.map(item -> item.number("vramGb"))
				.filter(Objects::nonNull)
				.findFirst()
				.orElse(null);
			if (vramGb == null) return Optional.empty();
			List<Item> items = finder.cheapest(gpu, cpu, memory);
			if (items == null) return Optional.empty();
			String cpuName = items.stream().filter(item -> item.kind() == Kind.CPU).findFirst().orElseThrow().name();
			return Optional.of(new Priced(cpu, goal.judge(cpuName, gpu, vramGb, memory.gb()), vramGb, memory.isLowered(), items,
					BuildFinder.total(items)));
		});
	}

	private static Option option(Variant variant, Priced priced, int budget) {
		return new Option(variant, priced.items(), priced.total(), priced.total() - budget, null, null);
	}

	/** 이 예산이면 견적이 나온다. 만들 수 있는 것이 없으면 null */
	private Integer minimum(WorkGoal goal, GradeTable.Row row) {
		return row.gpus()
			.keySet()
			.stream()
			.flatMap(brand -> upTo(goal, brand, row))
			.map(Priced::total)
			.min(Comparator.naturalOrder())
			.orElse(null);
	}

}
