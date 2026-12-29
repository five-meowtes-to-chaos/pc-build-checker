package com.fivemeowtes.pcbuild.recommend.application.service;

import static com.fivemeowtes.pcbuild.common.domain.DomainException.badInput;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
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
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGroup;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommender;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;
import com.fivemeowtes.pcbuild.recommend.domain.model.Option;
import com.fivemeowtes.pcbuild.recommend.domain.model.Purpose;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation;
import com.fivemeowtes.pcbuild.recommend.domain.model.Resolution;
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
		GameGoal goal = goal(command);
		int budget = command.budget();
		List<Item> shop = Arrays.stream(Kind.values()).flatMap(kind -> parts.findSellable(kind).stream()).toList();
		Recommendation result = new GameRecommender(shop, frames.findAll(), compat.prepare(shop)).recommend(goal, budget);
		if (result.sides().isEmpty()) {
			Integer minimum = result.minimumBudget();
			// 최소 금액보다 예산이 많은데도 못 만들었으면 예산이 아니라 팔 부품이 모자란 것이다
			if (minimum == null || minimum <= budget) {
				throw DomainException.unavailable("NO_PARTS", "지금은 견적을 만들 부품이 모자라요. 잠시 뒤 다시 시도해 주세요");
			}
			return new RecommendationView("IMPOSSIBLE", List.of(), minimum);
		}
		List<Option> options = result.sides().getFirst().options();
		List<String> codes = builds.save(result.sides(), goal.toConditions(), budget);
		return new RecommendationView("OK", IntStream.range(0, options.size()).mapToObj(i -> {
			Option option = options.get(i);
			return new Choice(option.variant().name(), codes.get(i), option.total(), option.diffFromBudget(), null);
		}).toList(), null);
	}

	private static GameGoal goal(RecommendCommand command) {
		if (command.purpose() == null) throw badInput("용도를 골라 주세요");
		if (parse(Purpose.class, command.purpose()) != Purpose.GAME) throw badInput("영상 편집과 로컬 AI 견적은 아직 준비하고 있어요");
		if (command.hasOwnedItems()) throw badInput("업그레이드 견적은 아직 준비하고 있어요");
		if (command.budget() == null || command.budget() < MIN_BUDGET) throw badInput("예산은 80만 원부터 넣을 수 있어요");
		RecommendCommand.Game game = command.game();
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
