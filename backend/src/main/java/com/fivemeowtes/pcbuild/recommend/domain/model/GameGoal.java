package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** 사용자가 고른 게임 목표. LIGHT면 group 말고는 쓰지 않는다. */
public record GameGoal(GameGroup group, Resolution resolution, int targetFps, boolean rayTracing) implements Goal {

	public static GameGoal light() {
		return new GameGoal(GameGroup.LIGHT, null, 0, false);
	}

	@Override
	public Purpose purpose() {
		return Purpose.GAME;
	}

	@Override
	public Map<String, Object> toConditions() {
		Map<String, Object> game = new LinkedHashMap<>();
		game.put("gameGroup", group.name());
		if (group != GameGroup.LIGHT) {
			game.put("resolution", resolution.name());
			game.put("targetFps", targetFps);
			game.put("rayTracing", rayTracing);
		}
		return Map.of("purpose", purpose().name(), "game", game);
	}

	/** 게임 견적이 아니면 null */
	public static GameGoal from(Map<String, Object> conditions) {
		if (conditions == null || !(conditions.get("game") instanceof Map<?, ?> game)) return null;
		GameGroup group = GameGroup.valueOf((String) game.get("gameGroup"));
		return group == GameGroup.LIGHT ? light() : new GameGoal(group, Resolution.valueOf((String) game.get("resolution")),
				(Integer) game.get("targetFps"), (Boolean) game.get("rayTracing"));
	}

}
