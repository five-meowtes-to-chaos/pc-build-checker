package com.fivemeowtes.pcbuild.recommend.application.command;

/**
 * 견적 만들기. 받은 그대로라 빠진 값은 null이다.
 *
 * @param hasOwnedItems 가진 부품이 있나. 있으면 업그레이드다
 */
public record RecommendCommand(String purpose, Integer budget, Game game, boolean hasOwnedItems) {

	/** LIGHT면 gameGroup만 온다 */
	public record Game(String gameGroup, String resolution, Integer targetFps, boolean rayTracing) {
	}

}
