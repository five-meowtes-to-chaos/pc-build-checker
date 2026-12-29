package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;

/** 게임 프레임 표. 값은 DB에서 읽어 넣는다. */
public final class FrameTable {

	private record Game(GameGroup group, boolean rayTracing) {
	}

	private record GpuKey(String chipset, Game game, Resolution resolution) {
	}

	private record CpuKey(String model, Game game) {
	}

	private final Map<GpuKey, Frame> gpus = new HashMap<>();

	private final Map<CpuKey, Frame> cpus = new HashMap<>();

	public FrameTable gpu(String chipset, GameGroup group, boolean rayTracing, Resolution resolution, Frame frame) {
		gpus.put(new GpuKey(chipset, new Game(group, rayTracing), resolution), frame);
		return this;
	}

	/** 정품과 멀티팩은 같은 CPU라 모델 이름으로 넣는다 */
	public FrameTable cpu(String name, GameGroup group, boolean rayTracing, Frame frame) {
		cpus.put(new CpuKey(modelOf(name), new Game(group, rayTracing)), frame);
		return this;
	}

	/** 값이 비어 있으면 더 무거운 해상도의 값을 추정으로 쓴다. 가벼운 해상도에서는 그보다 느릴 수 없다. 그것도 없으면 null */
	public Frame gpu(String chipset, GameGoal goal) {
		for (Resolution resolution : Resolution.values()) {
			if (resolution.compareTo(goal.resolution()) < 0) continue;
			Frame frame = gpus.get(new GpuKey(chipset, game(goal), resolution));
			if (frame == null) continue;
			return resolution == goal.resolution() ? frame
					: new Frame(frame.fps(), true, frame.settings(), frame.measuredOn());
		}
		return null;
	}

	/** @param name 모델 이름이나 상품 이름. 값이 없으면 null을 준다 */
	public Frame cpu(String name, GameGoal goal) {
		return cpus.get(new CpuKey(modelOf(name), game(goal)));
	}

	/** 급 표에 없는 CPU는 상품 이름을 그대로 쓴다 */
	private static String modelOf(String name) {
		return GameRecommender.cpuModels().stream().filter(model -> BuildFinder.isModel(name, model)).findFirst().orElse(name);
	}

	/** 표에 있는 가장 빠른 그래픽카드와 CPU로 나오는 프레임 */
	double limit(GameGoal goal) {
		OptionalDouble gpu = gpus.keySet()
			.stream()
			.filter(key -> key.game().equals(game(goal)))
			.map(key -> gpu(key.chipset(), goal))
			.filter(frame -> frame != null)
			.mapToDouble(Frame::fps)
			.max();
		OptionalDouble cpu = cpus.entrySet()
			.stream()
			.filter(entry -> entry.getKey().game().equals(game(goal)))
			.mapToDouble(entry -> entry.getValue().fps())
			.max();
		return Math.min(gpu.orElse(0), cpu.orElse(0));
	}

	private static Game game(GameGoal goal) {
		return new Game(goal.group(), goal.rayTracing());
	}

}
