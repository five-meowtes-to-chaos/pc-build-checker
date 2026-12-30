package com.fivemeowtes.pcbuild.recommend.application.command;

import java.util.List;
import java.util.Map;

/**
 * 견적 만들기. 받은 그대로라 빠진 값은 null이다.
 *
 * @param ownedItems 가진 부품. 있으면 업그레이드이고, 없으면 빈 목록이다. 안에 null이 섞여 올 수 있다
 */
public record RecommendCommand(String purpose, Integer budget, Game game, Video video, LocalAi localAi, List<Owned> ownedItems) {

	/** LIGHT면 gameGroup만 온다 */
	public record Game(String gameGroup, String resolution, Integer targetFps, boolean rayTracing) {
	}

	public record Video(String resolution, String work) {
	}

	/** @param runsLocally 내 PC에서 직접 돌리나. 답하지 않았으면 null */
	public record LocalAi(Boolean runsLocally, String task) {
	}

	/** partId, customName, unknown 중 하나만 온다. 제품을 모른다고 답한 그래픽카드만 partId와 unknown이 함께 온다. */
	public record Owned(String kind, Long partId, Integer quantity, boolean assumed, boolean unknown, String customName,
			Map<String, Object> customSpec) {
	}

}
