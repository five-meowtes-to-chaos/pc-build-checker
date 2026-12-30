package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;
import java.util.Map;

/** 내 PC에서 직접 돌리는 로컬 AI. 서비스만 쓰면 견적을 만들지 않는다 (05 P13) */
public record AiGoal(AiTask task) implements WorkGoal {

	@Override
	public Purpose purpose() {
		return Purpose.LOCAL_AI;
	}

	@Override
	public int neededRamGb() {
		return 0;
	}

	@Override
	public Level judge(String cpuName, String chipset, int vramGb, int ramGb) {
		return AiPerformance.judge(task, true, vramGb, ramGb, List.of()).level();
	}

	@Override
	public Map<String, Object> toConditions() {
		return Map.of("purpose", purpose().name(), "localAi", Map.of("runsLocally", true, "task", task.name()));
	}

}
