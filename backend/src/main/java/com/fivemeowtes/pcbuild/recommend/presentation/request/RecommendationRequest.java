package com.fivemeowtes.pcbuild.recommend.presentation.request;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.recommend.application.command.RecommendCommand;

/** 견적 만들기로 받는 값 (API 초안 3-2). */
public record RecommendationRequest(String purpose, Integer budget, Game game, List<Map<String, Object>> ownedItems) {

	public record Game(String gameGroup, String resolution, Integer targetFps, Boolean rayTracing) {

		private RecommendCommand.Game toCommand() {
			return new RecommendCommand.Game(gameGroup, resolution, targetFps, Boolean.TRUE.equals(rayTracing));
		}

	}

	public RecommendCommand toCommand() {
		return new RecommendCommand(purpose, budget, game == null ? null : game.toCommand(),
				ownedItems != null && !ownedItems.isEmpty());
	}

}
