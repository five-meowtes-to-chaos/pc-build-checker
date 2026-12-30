package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.time.LocalDate;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 게임 예상 성능. 프레임은 소수점을 버린 값이고, 판정은 버리기 전 값으로 한다. */
public record Performance(Level level, Integer target, Integer value, Integer gpuFps, Integer cpuFps, Kind bottleneck,
		boolean estimated, String settings, LocalDate measuredOn, String notice) {

	private static final String NO_DATA = "이 조건에서 잰 자료가 없어 예상 프레임을 보여 드리지 못해요";

	private static final String FRAME_GENERATION = "프레임 생성을 지원하는 게임이면 켰을 때 화면에는 더 높게 나와요";

	/** 그래픽카드와 CPU 중 낮은 쪽으로 판정한다. 프레임 값이 없으면 판정과 숫자를 비우고 이유만 알린다 */
	public static Performance judge(GameGoal goal, String chipset, String cpuModel, FrameTable frames) {
		if (goal.group() == GameGroup.LIGHT)
			return unjudged(null, "가벼운 게임은 입문 등급으로 맞춰요");
		Frame gpu = frames.gpu(chipset, goal);
		Frame cpu = frames.cpu(cpuModel, goal);
		if (gpu == null || cpu == null) return unjudged(goal.targetFps(), noDataNotice(goal.targetFps(), frames.limit(goal)));
		Kind bottleneck = cpu.fps() < gpu.fps() ? Kind.CPU : Kind.GPU;
		Frame low = bottleneck == Kind.CPU ? cpu : gpu;
		Level level = level(low.fps(), goal.targetFps());
		return new Performance(level, goal.targetFps(), (int) low.fps(), (int) gpu.fps(), (int) cpu.fps(), bottleneck,
				low.estimated(), low.settings(), low.measuredOn(),
				notice(level, bottleneck, goal.targetFps(), frames.limit(goal)));
	}

	private static Performance unjudged(Integer target, String notice) {
		return new Performance(null, target, null, null, null, null, false, null, null, notice);
	}

	/** 소수 오차가 없게 10배 한 정수로 비교한다 */
	private static Level level(double fps, int target) {
		long tenths = Math.round(fps * 10);
		return tenths >= target * 10L ? Level.GOOD : tenths >= target * 8L ? Level.OK : Level.HARD;
	}

	/** 자료가 없어도 가장 빠른 조합이 목표에 못 닿으면 한계를 이어서 알린다. 프레임 자료가 하나도 없으면 한계가 0이라 붙이지 않는다 (12/30 PM) */
	private static String noDataNotice(int target, double limit) {
		return limit > 0 && level(limit, target) != Level.GOOD ? NO_DATA + ". " + limitNotice(limit) : NO_DATA;
	}

	private static String limitNotice(double limit) {
		return "이 게임은 지금 나온 부품으로 %d프레임 정도가 한계예요. %s".formatted((int) limit, FRAME_GENERATION);
	}

	private static String notice(Level level, Kind bottleneck, int target, double limit) {
		if (level == Level.GOOD) return null;
		if (level(limit, target) != Level.GOOD) return limitNotice(limit);
		if (bottleneck == Kind.CPU) return "CPU가 한계라 옵션을 낮춰도 크게 안 올라요. " + FRAME_GENERATION;
		return level == Level.OK ? "옵션을 조금 낮추거나 업스케일링을 켜면 목표에 닿을 만해요" : "옵션을 낮춰도 목표에 닿기 어려워요";
	}

}
