package com.fivemeowtes.pcbuild.builds.application.usecase;

import java.util.List;
import java.util.Map;

/**
 * 저장할 추천 견적. 한 번에 함께 나온 것을 모두 담는다.
 *
 * @param sides 먼저 보여 줄 브랜드부터. 그 안에서는 먼저 보여 줄 안부터 하나나 둘
 */
public record RecommendedBuilds(Map<String, Object> conditions, int budget, List<List<Choice>> sides) {

	/** @param variant ENOUGH, IN_BUDGET, MEET_GOAL */
	public record Choice(String variant, List<Long> partIds) {
	}

}
