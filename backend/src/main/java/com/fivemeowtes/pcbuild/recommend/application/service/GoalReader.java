package com.fivemeowtes.pcbuild.recommend.application.service;

import static com.fivemeowtes.pcbuild.common.domain.DomainException.badInput;

import java.util.Arrays;
import java.util.Set;

import com.fivemeowtes.pcbuild.recommend.application.command.RecommendCommand;
import com.fivemeowtes.pcbuild.recommend.domain.model.AiGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.AiPerformance;
import com.fivemeowtes.pcbuild.recommend.domain.model.AiTask;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGroup;
import com.fivemeowtes.pcbuild.recommend.domain.model.Goal;
import com.fivemeowtes.pcbuild.recommend.domain.model.Purpose;
import com.fivemeowtes.pcbuild.recommend.domain.model.Resolution;
import com.fivemeowtes.pcbuild.recommend.domain.model.VideoGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.VideoWork;
import com.fivemeowtes.pcbuild.recommend.domain.model.WorkGoal;

/** 화면이 보낸 용도 값을 목표로 읽는다. 견적 만들기와 다른 용도 확인이 같이 쓴다. */
final class GoalReader {

	private static final Set<Integer> TARGETS = Set.of(60, 144, 240);

	private GoalReader() {
	}

	static Purpose purpose(String name) {
		if (name == null) throw badInput("용도를 골라 주세요");
		return parse(Purpose.class, name);
	}

	static Goal read(Purpose purpose, RecommendCommand.Game game, RecommendCommand.Video video, RecommendCommand.LocalAi localAi) {
		return switch (purpose) {
			case GAME -> gameGoal(game);
			case VIDEO -> videoGoal(video);
			case LOCAL_AI -> aiGoal(localAi);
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

	static <E extends Enum<E>> E parse(Class<E> type, String name) {
		return Arrays.stream(type.getEnumConstants())
			.filter(value -> value.name().equals(name))
			.findFirst()
			.orElseThrow(() -> badInput("보낸 값의 모양이 맞지 않아요"));
	}

}
