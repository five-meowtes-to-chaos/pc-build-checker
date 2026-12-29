package com.fivemeowtes.pcbuild.recommend.application.usecase;

import java.util.List;

/**
 * 견적 만들기 응답 (API 초안 3-2)
 *
 * @param result        OK 또는 IMPOSSIBLE
 * @param minimumBudget IMPOSSIBLE일 때만 필요한 최소 금액(원)
 */
public record RecommendationView(String result, List<Choice> options, Integer minimumBudget) {

	/** @param upgrade 업그레이드에서 바꾼 것 (#35). 새로 맞추는 견적이면 null */
	public record Choice(String variant, String code, int total, int diffFromBudget, Object upgrade) {
	}

}
