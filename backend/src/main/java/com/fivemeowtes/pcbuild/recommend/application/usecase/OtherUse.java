package com.fivemeowtes.pcbuild.recommend.application.usecase;

/**
 * 이 견적을 다른 용도로 쓰면 어떤지 묻는 값. 받은 그대로라 빠진 값은 null이다 (API 초안 3-7).
 *
 * <p>게임은 gameGroup, resolution, targetFps, rayTracing, 영상 편집은 resolution, work, 로컬 AI는 task를 쓴다.
 */
public record OtherUse(String purpose, String gameGroup, String resolution, Integer targetFps, boolean rayTracing, String work,
		String task) {
}
