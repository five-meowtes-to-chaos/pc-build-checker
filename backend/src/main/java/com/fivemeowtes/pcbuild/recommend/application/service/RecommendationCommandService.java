package com.fivemeowtes.pcbuild.recommend.application.service;

import static com.fivemeowtes.pcbuild.common.domain.DomainException.badInput;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;

import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.application.command.RecommendCommand;
import com.fivemeowtes.pcbuild.recommend.application.port.BuildPort;
import com.fivemeowtes.pcbuild.recommend.application.port.CompatPort;
import com.fivemeowtes.pcbuild.recommend.application.port.PartPort;
import com.fivemeowtes.pcbuild.recommend.application.usecase.RecommendationCommandUseCase;
import com.fivemeowtes.pcbuild.recommend.application.usecase.RecommendationView;
import com.fivemeowtes.pcbuild.recommend.application.usecase.RecommendationView.Choice;
import com.fivemeowtes.pcbuild.recommend.application.usecase.RecommendationView.QuestionView;
import com.fivemeowtes.pcbuild.recommend.application.usecase.RecommendationView.Uncertain;
import com.fivemeowtes.pcbuild.recommend.application.usecase.RecommendationView.UpgradeChoice;
import com.fivemeowtes.pcbuild.recommend.domain.model.AiGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.AiPerformance;
import com.fivemeowtes.pcbuild.recommend.domain.model.AiTask;
import com.fivemeowtes.pcbuild.recommend.domain.model.Compatibility;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGroup;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommender;
import com.fivemeowtes.pcbuild.recommend.domain.model.Goal;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;
import com.fivemeowtes.pcbuild.recommend.domain.model.Option;
import com.fivemeowtes.pcbuild.recommend.domain.model.OwnedItem;
import com.fivemeowtes.pcbuild.recommend.domain.model.OwnedPc;
import com.fivemeowtes.pcbuild.recommend.domain.model.Purpose;
import com.fivemeowtes.pcbuild.recommend.domain.model.Question;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;
import com.fivemeowtes.pcbuild.recommend.domain.model.Resolution;
import com.fivemeowtes.pcbuild.recommend.domain.model.Upgrade;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeRecommender;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeResult;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeResult.Status;
import com.fivemeowtes.pcbuild.recommend.domain.model.VideoGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.VideoWork;
import com.fivemeowtes.pcbuild.recommend.domain.model.WorkGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.WorkRecommender;
import com.fivemeowtes.pcbuild.recommend.domain.repository.FrameRepository;

@Service
class RecommendationCommandService implements RecommendationCommandUseCase {

	private static final int MIN_BUDGET = 800_000;

	private static final Set<Integer> TARGETS = Set.of(60, 144, 240);

	private final PartPort parts;

	private final CompatPort compat;

	private final BuildPort builds;

	private final FrameRepository frames;

	RecommendationCommandService(PartPort parts, CompatPort compat, BuildPort builds, FrameRepository frames) {
		this.parts = parts;
		this.compat = compat;
		this.builds = builds;
		this.frames = frames;
	}

	@Override
	public RecommendationView recommend(RecommendCommand command) {
		boolean isUpgrade = !command.ownedItems().isEmpty();
		Goal goal = goal(command, isUpgrade);
		if (isUpgrade) {
			if (!(goal instanceof GameGoal game)) throw badInput("영상 편집과 로컬 AI 업그레이드는 아직 준비하고 있어요");
			return upgrade(game, command.budget(), OwnedPc.of(owned(command.ownedItems())));
		}
		int budget = command.budget();
		List<Item> shop = shop();
		Compatibility compatibility = compat.prepare(goal.purpose(), shop);
		Recommendation result = switch (goal) {
			case GameGoal game -> new GameRecommender(shop, frames.findAll(), compatibility).recommend(game, budget);
			case WorkGoal work -> new WorkRecommender(shop, compatibility).recommend(work, budget);
		};
		if (result.sides().isEmpty()) {
			Integer minimum = result.minimumBudget();
			// 최소 금액보다 예산이 많은데도 못 만들었으면 예산이 아니라 팔 부품이 모자란 것이다
			if (minimum == null || minimum <= budget) {
				throw noParts();
			}
			return new RecommendationView("IMPOSSIBLE", List.of(), minimum, null, null);
		}
		return save(result.sides(), goal, budget);
	}

	private RecommendationView upgrade(GameGoal goal, Integer budget, OwnedPc owned) {
		List<Item> shop = shop();
		UpgradeResult result = new UpgradeRecommender(shop, owned, frames.findAll(), compat.prepareUpgrade(shop, owned.items()))
			.recommend(goal, budget);
		if (result.status() != Status.OK) {
			return new RecommendationView(result.status().name(), List.of(), null,
					result.status() == Status.NEED_INFO ? result.questions().stream().map(RecommendationCommandService::toView).toList() : null,
					result.status() == Status.NO_CHANGE ? toUncertain(result.uncertain()) : null);
		}
		if (result.sides().isEmpty()) throw noParts();
		return save(result.sides(), goal, budget);
	}

	private List<Item> shop() {
		return Arrays.stream(Kind.values()).flatMap(kind -> parts.findSellable(kind).stream()).toList();
	}

	private static DomainException noParts() {
		return DomainException.unavailable("NO_PARTS", "지금은 견적을 만들 부품이 모자라요. 잠시 뒤 다시 시도해 주세요");
	}

	private RecommendationView save(List<Side> sides, Goal goal, Integer budget) {
		List<Option> options = sides.getFirst().options();
		List<String> codes = builds.save(sides, goal.toConditions(), budget);
		return new RecommendationView("OK", IntStream.range(0, options.size()).mapToObj(i -> {
			Option option = options.get(i);
			return new Choice(option.variant().name(), codes.get(i), option.total(), option.diffFromBudget(), toView(option.upgrade()));
		}).toList(), null, null, null);
	}

	private static UpgradeChoice toView(Upgrade upgrade) {
		return upgrade == null ? null : new UpgradeChoice(upgrade.kept().stream().map(OwnedItem::kind).distinct().toList(),
				upgrade.replaced().stream().map(RecommendationCommandService::toView).toList(),
				upgrade.kept().stream().filter(OwnedItem::unknown).map(OwnedItem::kind).toList(), toUncertain(upgrade.uncertain()));
	}

	private static RecommendationView.Replaced toView(Upgrade.Replaced part) {
		Item item = part.item();
		// 대체안은 불가 없이 주의가 하나 더 뜨는 것이라 판정은 늘 주의다
		return new RecommendationView.Replaced(part.kind(), part.ownedName(), part.reason().name(), part.message(), item.partId(),
				item.name(), item.price(),
				part.alternatives()
					.stream()
					.map(other -> new RecommendationView.Alternative(other.item().partId(), other.item().name(), other.item().price(),
							other.item().price() - item.price(), "WARN", other.message()))
					.toList());
	}

	private static QuestionView toView(Question question) {
		return new QuestionView(question.code(), question.kind(), question.message(), question.next());
	}

	private static List<Uncertain> toUncertain(List<Kind> kinds) {
		return kinds.stream().map(kind -> new Uncertain(kind, "기준 근처라 확실하지 않아요")).toList();
	}

	/** 치수와 개수의 범위는 저장할 때 견적이 확인한다. */
	private List<OwnedItem> owned(List<RecommendCommand.Owned> sent) {
		if (sent.stream().anyMatch(Objects::isNull)) throw badInput("가진 부품을 확인해 주세요");
		Map<Long, Item> found = parts.findByIds(sent.stream().map(RecommendCommand.Owned::partId).filter(Objects::nonNull).distinct().toList())
			.stream()
			.collect(Collectors.toMap(Item::partId, Function.identity()));
		List<OwnedItem> items = sent.stream().map(item -> toOwned(item, found)).toList();
		for (Kind kind : Kind.values()) {
			if (kind != Kind.STORAGE && items.stream().filter(item -> item.kind() == kind).count() > 1)
				throw badInput("같은 종류의 부품은 하나만 보내 주세요");
		}
		return items;
	}

	private static OwnedItem toOwned(RecommendCommand.Owned item, Map<Long, Item> found) {
		if (item.kind() == null) throw badInput("부품 종류를 보내 주세요");
		Kind kind = parse(Kind.class, item.kind());
		int quantity = item.quantity() == null ? 1 : item.quantity();
		if (quantity < 1) throw badInput("개수를 확인해 주세요");
		// 제품을 물었는데 모른다고 한 그래픽카드는 칩셋만 아는 부품이다
		boolean isProductUnknown = kind == Kind.GPU && item.partId() != null && item.unknown();
		boolean isUnknown = item.unknown() && !isProductUnknown;
		if ((item.partId() != null ? 1 : 0) + (item.customName() != null ? 1 : 0) + (isUnknown ? 1 : 0) != 1)
			throw badInput("partId, customName, unknown 중 하나만 넣어 주세요");
		if (item.partId() == null)
			return new OwnedItem(kind, null, item.customName(), item.customSpec() == null || isUnknown ? Map.of() : item.customSpec(), quantity,
					false, false, isUnknown);
		Item part = found.get(item.partId());
		if (part == null || part.kind() != kind) throw badInput("이 종류에 없는 부품이에요");
		return new OwnedItem(kind, part.partId(), part.name(), part.spec(), quantity, item.assumed() || isProductUnknown,
				isProductUnknown, false);
	}

	private static Goal goal(RecommendCommand command, boolean isUpgrade) {
		if (command.purpose() == null) throw badInput("용도를 골라 주세요");
		Purpose purpose = parse(Purpose.class, command.purpose());
		// 업그레이드 예산은 비울 수 있고 하한이 없다 (05 P6, P25)
		if (isUpgrade && command.budget() != null && command.budget() <= 0) throw badInput("예산을 확인해 주세요");
		if (!isUpgrade && (command.budget() == null || command.budget() < MIN_BUDGET)) throw badInput("예산은 80만 원부터 넣을 수 있어요");
		return switch (purpose) {
			case GAME -> gameGoal(command.game());
			case VIDEO -> videoGoal(command.video());
			case LOCAL_AI -> aiGoal(command.localAi());
		};
	}

	private static WorkGoal videoGoal(RecommendCommand.Video video) {
		if (video == null || video.resolution() == null || video.work() == null) throw badInput("편집 해상도와 작업을 골라 주세요");
		Resolution resolution = parse(Resolution.class, video.resolution());
		if (resolution == Resolution.QHD) throw badInput("영상 편집 해상도는 FHD와 4K 중에서 골라 주세요");
		return new VideoGoal(resolution, parse(VideoWork.class, video.work()));
	}

	private static WorkGoal aiGoal(RecommendCommand.LocalAi ai) {
		if (ai == null || ai.runsLocally() == null) throw badInput("내 PC에서 직접 돌리는지 골라 주세요");
		if (!ai.runsLocally()) throw badInput(AiPerformance.SERVICE_ONLY);
		if (ai.task() == null) throw badInput("하고 싶은 일을 골라 주세요");
		return new AiGoal(parse(AiTask.class, ai.task()));
	}

	private static GameGoal gameGoal(RecommendCommand.Game game) {
		if (game == null || game.gameGroup() == null) throw badInput("게임 종류를 골라 주세요");
		GameGroup group = parse(GameGroup.class, game.gameGroup());
		if (group == GameGroup.LIGHT) return GameGoal.light();
		if (game.resolution() == null || game.targetFps() == null || !TARGETS.contains(game.targetFps()))
			throw badInput("해상도와 목표 프레임을 골라 주세요");
		if (game.rayTracing() && group != GameGroup.AAA) throw badInput("레이 트레이싱은 최신 대작에서만 고를 수 있어요");
		return new GameGoal(group, parse(Resolution.class, game.resolution()), game.targetFps(), game.rayTracing());
	}

	private static <E extends Enum<E>> E parse(Class<E> type, String name) {
		return Arrays.stream(type.getEnumConstants())
			.filter(value -> value.name().equals(name))
			.findFirst()
			.orElseThrow(() -> badInput("보낸 값의 모양이 맞지 않아요"));
	}

}
