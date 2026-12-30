package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.Map;

/** 견적으로 이루려는 것. 용도마다 고르는 값이 다르다. */
public sealed interface Goal permits GameGoal, WorkGoal {

	Purpose purpose();

	/** 견적에 저장하는 모양 (API 초안 3-3 conditions) */
	Map<String, Object> toConditions();

}
