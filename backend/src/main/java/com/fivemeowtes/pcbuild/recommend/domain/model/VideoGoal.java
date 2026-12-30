package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;
import java.util.Map;

/** @param resolution FHD나 UHD */
public record VideoGoal(Resolution resolution, VideoWork work) implements WorkGoal {

	@Override
	public Purpose purpose() {
		return Purpose.VIDEO;
	}

	@Override
	public int neededRamGb() {
		return VideoPerformance.neededRam(resolution, work);
	}

	@Override
	public Level judge(String cpuName, String chipset, int vramGb, int ramGb) {
		return VideoPerformance.judge(resolution, work, ramGb, vramGb, cpuName, chipset, List.of()).level();
	}

	@Override
	public Map<String, Object> toConditions() {
		return Map.of("purpose", purpose().name(), "video", Map.of("resolution", resolution.name(), "work", work.name()));
	}

}
