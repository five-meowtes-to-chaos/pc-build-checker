package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.Map;

/** 영상 편집이나 로컬 AI로 하고 싶은 일 */
public sealed interface WorkGoal extends Goal permits VideoGoal, AiGoal {

	/** 이 작업에 필요한 램(GB). 따로 정한 것이 없으면 0이고, 그래픽카드 등급의 기본값을 쓴다 */
	int neededRamGb();

	/** 이 부품으로 낼 수 있는 예상 성능 */
	Level judge(String cpuName, String chipset, int vramGb, int ramGb);

	/** 영상 편집이나 로컬 AI 견적이 아니면 null */
	static WorkGoal from(Map<String, Object> conditions) {
		if (conditions == null) return null;
		if (conditions.get("video") instanceof Map<?, ?> video)
			return new VideoGoal(Resolution.valueOf((String) video.get("resolution")), VideoWork.valueOf((String) video.get("work")));
		if (conditions.get("localAi") instanceof Map<?, ?> localAi) return new AiGoal(AiTask.valueOf((String) localAi.get("task")));
		return null;
	}

}
