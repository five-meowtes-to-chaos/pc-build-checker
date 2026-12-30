package com.fivemeowtes.pcbuild.recommend.presentation.request;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.recommend.application.command.RecommendCommand;

/** 견적 만들기로 받는 값 (API 초안 3-2). */
public record RecommendationRequest(String purpose, Integer budget, Game game, Video video, LocalAi localAi, List<Owned> ownedItems) {

	public record Game(String gameGroup, String resolution, Integer targetFps, Boolean rayTracing) {

		private RecommendCommand.Game toCommand() {
			return new RecommendCommand.Game(gameGroup, resolution, targetFps, Boolean.TRUE.equals(rayTracing));
		}

	}

	public record Video(String resolution, String work) {
	}

	public record LocalAi(Boolean runsLocally, String task) {
	}

	public record Owned(String kind, Long partId, Integer quantity, Boolean assumed, Boolean unknown, String customName,
			Map<String, Object> customSpec) {

		private RecommendCommand.Owned toCommand() {
			return new RecommendCommand.Owned(kind, partId, quantity, Boolean.TRUE.equals(assumed), Boolean.TRUE.equals(unknown),
					customName, customSpec);
		}

	}

	public RecommendCommand toCommand() {
		return new RecommendCommand(purpose, budget, game == null ? null : game.toCommand(),
				video == null ? null : new RecommendCommand.Video(video.resolution(), video.work()),
				localAi == null ? null : new RecommendCommand.LocalAi(localAi.runsLocally(), localAi.task()),
				ownedItems == null ? List.of() : ownedItems.stream().map(item -> item == null ? null : item.toCommand()).toList());
	}

}
