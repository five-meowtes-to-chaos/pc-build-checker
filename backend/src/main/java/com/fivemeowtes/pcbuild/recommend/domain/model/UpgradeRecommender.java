package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Stream;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;
import com.fivemeowtes.pcbuild.recommend.domain.model.Upgrade.Alternative;
import com.fivemeowtes.pcbuild.recommend.domain.model.Upgrade.Reason;
import com.fivemeowtes.pcbuild.recommend.domain.model.Upgrade.Replaced;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeCheck.Clash;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeFinder.Found;

/** 가진 PC에서 목표를 못 넘는 부품만 바꾼다. 규칙은 문서 레포 01-problem.md 5-1과 API 초안 3-2다. 한 요청에만 쓴다. */
public final class UpgradeRecommender {

	private static final int MAX_ALTERNATIVES = 3;

	private static final Set<Kind> CHEAPER_KINDS = EnumSet.of(Kind.BOARD, Kind.GPU, Kind.CASE);

	/** 싸다고 권할 수 없는 주의. 우리 견적은 제조사 권장 파워를 지키고, 치수를 모르는 것은 고를 근거가 없다 */
	private static final Set<String> NOT_A_CHOICE = Set.of("PSU_RECOMMENDED", "DATA_MISSING");

	private final List<Item> shop;

	private final OwnedPc owned;

	private final FrameTable frames;

	private final UpgradeCheck compatibility;

	private final UpgradeFinder finder;

	private final Map<Pair, Priced> found = new HashMap<>();

	/** 새로 살 그래픽카드와 CPU. 그대로 쓰면 null */
	private record Pair(String gpu, String cpu, Memory memory) {
	}

	/** @param found 만들 수 없으면 null */
	private record Priced(Pair pair, Found found) {

		private int total() {
			return found.total();
		}

		private int count() {
			return found.bought().size();
		}

	}

	/**
	 * 가진 부품을 바꿀지
	 *
	 * @param uncertain 추정값이 기준의 25% 안이라 답이 바뀔 수 있나
	 */
	private record Need(boolean replace, boolean uncertain) {
	}

	/** 한 요청에서 바꿀 종류와 고를 수 있는 급 표 부품 */
	private record Plan(GameGoal goal, Integer budget, boolean replacesGpu, List<String> topCpus, List<Kind> uncertain) {
	}

	public UpgradeRecommender(List<Item> shop, OwnedPc owned, FrameTable frames, UpgradeCheck compatibility) {
		this.shop = shop;
		this.owned = owned;
		this.frames = frames;
		this.compatibility = compatibility;
		this.finder = new UpgradeFinder(shop, compatibility);
	}

	/** @param budget 비웠으면 null */
	public UpgradeResult recommend(GameGoal goal, Integer budget) {
		GradeTable.Row row = GradeTable.find(goal);
		boolean hasGpu = owned.get(Kind.GPU) != null;
		boolean lacksRayTracing = lacksRayTracing(goal);
		Need gpu = new Need(!hasGpu || lacksRayTracing, false);
		Need cpu = new Need(false, false);
		if (goal.group() != GameGroup.LIGHT) {
			Frame gpuFrame = gpuFrame(goal);
			Frame cpuFrame = cpuFrame(goal);
			boolean needsGpuFrame = hasGpu && !lacksRayTracing;
			if (needsGpuFrame && gpuFrame == null || cpuFrame == null) return UpgradeResult.noPerformanceData();
			if (needsGpuFrame) gpu = need(gpuFrame, goal, row.gpus().values().stream().map(chipset -> frames.gpu(chipset, goal)));
			cpu = need(cpuFrame, goal, row.cpus().stream().map(model -> frames.cpu(model, goal)));
		}
		List<Kind> uncertain = new ArrayList<>();
		if (cpu.uncertain()) uncertain.add(Kind.CPU);
		if (gpu.uncertain()) uncertain.add(Kind.GPU);
		if (!gpu.replace() && !cpu.replace()) return UpgradeResult.noChange(uncertain);

		List<Question> questions = questions(gpu.replace(), cpu.replace());
		if (!questions.isEmpty()) return UpgradeResult.needInfo(questions);

		Plan plan = new Plan(goal, budget, gpu.replace(), cpu.replace() ? row.cpus() : List.of(), uncertain);
		List<Side> sides = new ArrayList<>();
		if (gpu.replace()) row.gpus().forEach((brand, chipset) -> sides.add(new Side(brand, options(plan, brand, chipset))));
		else sides.add(new Side(null, options(plan, null, row.gpus().get(Brand.NVIDIA))));
		sides.removeIf(side -> side.options().isEmpty());
		sides.sort(GameRecommender.BETTER_FIRST);

		List<Question> more = questionsAbout(sides);
		return more.isEmpty() ? UpgradeResult.ok(sides) : UpgradeResult.needInfo(more);
	}

	// ---------- 바꿀지 ----------

	/** 목표와 급 표 프레임 중 낮은 쪽의 80%에 못 미치면 바꾼다. 급 표 부품이 둘이면 낮은 쪽을 본다 */
	private static Need need(Frame frame, GameGoal goal, Stream<Frame> grades) {
		OptionalDouble grade = grades.filter(Objects::nonNull).mapToDouble(Frame::fps).min();
		// 소수 오차가 없게 100배 한 정수로 비교한다
		long threshold = Math.round(Math.min(goal.targetFps(), grade.orElse(goal.targetFps())) * 10) * 8;
		long now = Math.round(frame.fps() * 10) * 10;
		return new Need(now < threshold, frame.estimated() && Math.abs(now - threshold) * 4 <= threshold);
	}

	/** 레이 트레이싱을 켜는 목표인데 지원하지 않는 그래픽카드면, 프레임 값이 없어도 바꿔야 한다 */
	private boolean lacksRayTracing(GameGoal goal) {
		OwnedItem gpu = owned.get(Kind.GPU);
		return goal.rayTracing() && gpu != null && gpu.lacksRayTracing();
	}

	private Frame gpuFrame(GameGoal goal) {
		OwnedItem gpu = owned.get(Kind.GPU);
		String chipset = gpu == null ? null : gpu.text("chipset");
		return chipset == null ? null : frames.gpu(chipset, goal);
	}

	private Frame cpuFrame(GameGoal goal) {
		String name = owned.get(Kind.CPU).name();
		return name == null ? null : frames.cpu(name, goal);
	}

	// ---------- 더 묻기 (API 초안 3-2 "묻는 것") ----------

	private List<Question> questions(boolean replacesGpu, boolean replacesCpu) {
		List<Question> questions = new ArrayList<>();
		if (replacesGpu && !owned.isSent(Kind.PSU)) questions.add(Question.notInScreenshot(Kind.PSU, "파워는"));
		if (replacesGpu && !owned.isSent(Kind.CASE)) questions.add(Question.notInScreenshot(Kind.CASE, "케이스는"));
		if (replacesCpu && !owned.isSent(Kind.COOLER)) questions.add(Question.notInScreenshot(Kind.COOLER, "쿨러는"));
		if (replacesCpu && owned.get(Kind.RAM).text("ramType") == null) questions.add(Question.RAM_TYPE);
		return questions;
	}

	/** 케이스를 바꾸게 된 뒤에야 필요한 것. 보드와 그래픽카드를 그대로 쓸 때만 묻는다 */
	private List<Question> questionsAbout(List<Side> sides) {
		List<List<Kind>> bought = sides.stream()
			.flatMap(side -> side.options().stream())
			.map(option -> option.items().stream().map(Item::kind).toList())
			.filter(kinds -> kinds.contains(Kind.CASE))
			.toList();
		List<Question> questions = new ArrayList<>();
		if (owned.get(Kind.BOARD).text("formFactor") == null && bought.stream().anyMatch(kinds -> !kinds.contains(Kind.BOARD)))
			questions.add(Question.BOARD_SIZE);
		OwnedItem gpu = owned.get(Kind.GPU);
		if (gpu != null && gpu.assumed() && !gpu.productAsked() && !gpu.isOldGpu()
				&& bought.stream().anyMatch(kinds -> !kinds.contains(Kind.GPU)))
			questions.add(Question.GPU_PRODUCT);
		return questions;
	}

	// ---------- 견적 ----------

	/** @param gradeGpu 급 표 그래픽카드. 바꾸지 않아도 램 용량을 정하는 등급으로 쓴다 */
	private List<Option> options(Plan plan, Brand brand, String gradeGpu) {
		Integer budget = plan.budget();
		String tier = GameRecommender.tierOf(gradeGpu);
		String gpu = plan.replacesGpu() ? gradeGpu : null;
		Priced full = best(gradePairs(gpu, plan.topCpus(), Memory.basic(tier)));
		if (full != null && (budget == null || full.total() <= budget)) return List.of(option(Variant.ENOUGH, full, plan));

		Priced best = null;
		// 가벼운 게임은 프레임이 없어 나아지는지 알 수 없다
		if (budget != null && plan.goal().group() != GameGroup.LIGHT) {
			Memory less = Memory.lowered(tier);
			Priced lowered = less == null ? null : best(gradePairs(gpu, plan.topCpus(), less));
			boolean fits = lowered != null && lowered.total() <= budget;
			// 게임은 32GB로 충분해서, 최상급은 낮춰도 목표를 맞춘 견적으로 본다 (새 견적과 같음)
			if (fits && tier.equals("최상급")) return List.of(option(Variant.ENOUGH, lowered, plan));
			best = fits ? lowered : bestWithin(plan, brand, gradeGpu);
		}
		if (best == null) return full == null ? List.of() : List.of(option(Variant.MEET_GOAL, full, plan));
		Option inBudget = option(Variant.IN_BUDGET, best, plan);
		// 이미 목표를 넘었으면 더 비싼 견적을 권하지 않는다
		if (inBudget.performance().level() == Level.GOOD) return List.of(option(Variant.ENOUGH, best, plan));
		return full == null ? List.of(inBudget) : List.of(inBudget, option(Variant.MEET_GOAL, full, plan));
	}

	private static Stream<Pair> gradePairs(String gpu, List<String> cpus, Memory memory) {
		return cpus.isEmpty() ? Stream.of(new Pair(gpu, null, memory)) : cpus.stream().map(cpu -> new Pair(gpu, cpu, memory));
	}

	/** 바꾸는 부품이 적은 것, 주의가 적은 것, 싼 것 순서. 만들 수 없으면 null */
	private Priced best(Stream<Pair> pairs) {
		return pairs.map(this::price).filter(priced -> priced.found() != null).min(FEWER_CHANGES).orElse(null);
	}

	private static final Comparator<Priced> FEWER_CHANGES = Comparator.comparing(Priced::count)
		.thenComparing(priced -> priced.found().warnings())
		.thenComparing(Priced::total);

	/** 모자란 부품을 급 표까지 올려 보며, 예산 안에서 지금보다 프레임이 가장 많이 오르는 것. 없으면 null */
	private Priced bestWithin(Plan plan, Brand brand, String gradeGpu) {
		GameGoal goal = plan.goal();
		double gpuNow = fps(gpuFrame(goal));
		double cpuNow = fps(cpuFrame(goal));
		List<String> gpus = new ArrayList<>();
		if (owned.get(Kind.GPU) != null) gpus.add(null);
		if (plan.replacesGpu()) gpus.addAll(GameRecommender.gpusUpTo(brand, gradeGpu));
		List<String> cpus = new ArrayList<>();
		cpus.add(null);
		if (!plan.topCpus().isEmpty()) cpus.addAll(GameRecommender.cpusUpTo(plan.topCpus()));

		Map<Pair, Double> values = new HashMap<>();
		for (String gpu : gpus) {
			double gpuFps = gpu == null ? gpuNow : fps(frames.gpu(gpu, goal));
			if (gpu != null && gpuFps <= gpuNow) continue;
			for (String cpu : cpus) {
				double cpuFps = cpu == null ? cpuNow : fps(frames.cpu(cpu, goal));
				double value = Math.min(gpuFps, cpuFps);
				if (cpu != null && cpuFps <= cpuNow || value <= Math.min(gpuNow, cpuNow)) continue;
				String tier = GameRecommender.tierOf(gpu == null ? gradeGpu : gpu);
				Stream.of(Memory.basic(tier), Memory.lowered(tier))
					.filter(Objects::nonNull)
					.forEach(memory -> values.put(new Pair(gpu, cpu, memory), value));
			}
		}
		return values.keySet()
			.stream()
			.map(this::price)
			.filter(priced -> priced.found() != null && priced.total() <= plan.budget())
			.min(Comparator.comparing((Priced priced) -> -values.get(priced.pair()))
				.thenComparing(priced -> priced.pair().memory().isLowered())
				.thenComparing(FEWER_CHANGES))
			.orElse(null);
	}

	private static double fps(Frame frame) {
		return frame == null ? 0 : frame.fps();
	}

	private Priced price(Pair pair) {
		return found.computeIfAbsent(pair, key -> new Priced(key, finder.find(key.gpu(), key.cpu(), key.memory())));
	}

	private Option option(Variant variant, Priced priced, Plan plan) {
		Pair pair = priced.pair();
		OwnedItem gpu = owned.get(Kind.GPU);
		Performance performance = Performance.judge(plan.goal(), pair.gpu() == null ? gpu.text("chipset") : pair.gpu(),
				pair.cpu() == null ? owned.get(Kind.CPU).name() : pair.cpu(), frames);
		List<Item> bought = priced.found().bought().stream().sorted(Comparator.comparing(Item::kind)).toList();
		Upgrade upgrade = new Upgrade(owned.items().stream().filter(item -> priced.found().kept().contains(item.kind())).toList(),
				bought.stream().map(item -> replaced(item, priced.found(), plan)).toList(), plan.uncertain());
		return new Option(variant, bought, priced.total(), plan.budget() == null ? null : priced.total() - plan.budget(),
				performance, upgrade);
	}

	// ---------- 바꾼 이유 ----------

	private Replaced replaced(Item item, Found found, Plan plan) {
		OwnedItem old = owned.get(item.kind());
		if (old == null) return new Replaced(item.kind(), null, Reason.NOT_OWNED, "그래픽카드가 없어 새로 사야 해요", item,
				alternatives(item, found));
		// 제품을 모르는 그래픽카드에 붙은 이름은 짐작한 제품이라 칩셋으로 부른다
		String ownedName = old.assumed() && old.text("chipset") != null ? old.text("chipset") : old.name();
		if (item.kind() == Kind.GPU && lacksRayTracing(plan.goal()))
			return new Replaced(item.kind(), ownedName, Reason.PERFORMANCE, "레이 트레이싱을 지원하지 않는 그래픽카드예요", item,
					alternatives(item, found));
		if (item.kind() == Kind.GPU || item.kind() == Kind.CPU)
			return new Replaced(item.kind(), ownedName, Reason.PERFORMANCE,
					"목표 %d프레임에 모자라요".formatted(plan.goal().targetFps()), item, alternatives(item, found));
		return new Replaced(item.kind(), ownedName, Reason.COMPATIBILITY, whyTogether(item, found), item,
				alternatives(item, found));
	}

	/** 쓰던 부품을 다시 넣어 보고, 처음 불가가 나는 검사로 이유를 정한다. 문구는 소켓, 램, 보드 크기만 화면 예시에 있고 나머지는 [제안] */
	private String whyTogether(Item item, Found found) {
		List<Item> others = found.bought().stream().filter(each -> each != item).toList();
		Set<Kind> kept = EnumSet.copyOf(found.kept());
		kept.add(item.kind());
		String check = compatibility.check(others, kept)
			.stream()
			.filter(Clash::blocks)
			.map(Clash::check)
			.findFirst()
			.orElse("");
		return switch (check) {
			case "SOCKET" -> "새 CPU와 소켓이 달라 같이 바꿔야 해요";
			case "RAM_TYPE" -> item.kind() == Kind.RAM ? "새 메인보드에는 %s 램만 맞아요".formatted(item.text("ramType"))
					: "지금 메인보드에는 새 부품에 맞는 램을 꽂을 수 없어요";
			case "BOARD_SIZE" -> "새 메인보드가 지금 케이스보다 커요";
			case "PSU_POWER" -> "새 부품을 쓰기에는 지금 파워 용량이 모자라요";
			case "COOLER_POWER" -> "지금 쿨러로는 새 CPU의 열을 다 식히지 못해요";
			case "GPU_LENGTH" -> "새 그래픽카드가 지금 케이스보다 길어요";
			case "PSU_LENGTH" -> "새 파워가 지금 케이스에 들어가지 않아요";
			case "COOLER_HEIGHT", "RADIATOR_MOUNT" ->
				item.kind() == Kind.COOLER ? "지금 쿨러가 새 케이스에 들어가지 않아요" : "새 쿨러가 지금 케이스에 들어가지 않아요";
			default -> "새 부품과 맞지 않아 같이 바꿔야 해요";
		};
	}

	/**
	 * 주의가 하나 더 뜨는 대신 더 싼 부품 (API 초안 3-2 alternatives). 보드와 같은 칩셋의 그래픽카드, 그리고 구형 그래픽카드를
	 * 그대로 쓸 때 내 제품 길이만 확인하면 되는 케이스를 준다. 파워 권장 용량은 우리 견적이 늘 지키므로 못 미치면 뺀다.
	 */
	private List<Alternative> alternatives(Item best, Found found) {
		if (!CHEAPER_KINDS.contains(best.kind())) return List.of();
		OwnedItem gpu = owned.get(Kind.GPU);
		boolean isCase = best.kind() == Kind.CASE;
		if (isCase && (gpu == null || !gpu.isOldGpu() || !found.kept().contains(Kind.GPU))) return List.of();
		List<Clash> now = compatibility.check(found.bought(), found.kept());
		return shop.stream()
			.filter(item -> item.kind() == best.kind() && item.price() < best.price())
			.filter(item -> item.kind() != Kind.GPU || Objects.equals(item.text("chipset"), best.text("chipset")))
			.sorted(Comparator.comparing(Item::price))
			.flatMap(item -> {
				List<Item> bought = new ArrayList<>(found.bought());
				bought.replaceAll(each -> each == best ? item : each);
				if (!BuildFinder.hasPowerCable(bought)) return Stream.empty();
				List<Clash> added = new ArrayList<>(compatibility.check(bought, found.kept()));
				added.removeAll(now);
				boolean isChoice = added.size() == 1 && !added.getFirst().blocks()
						&& (isCase ? added.getFirst().check().equals("GPU_ASSUMED") : !NOT_A_CHOICE.contains(added.getFirst().check()));
				return isChoice ? Stream.of(new Alternative(item, added.getFirst().message())) : Stream.empty();
			})
			.limit(MAX_ALTERNATIVES)
			.toList();
	}

}
