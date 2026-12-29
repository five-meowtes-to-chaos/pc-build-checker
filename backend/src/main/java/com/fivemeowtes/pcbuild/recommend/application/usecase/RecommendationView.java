package com.fivemeowtes.pcbuild.recommend.application.usecase;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 견적 만들기 응답 (API 초안 3-2)
 *
 * @param result        OK, IMPOSSIBLE. 업그레이드면 NEED_INFO, NO_CHANGE, NO_PERFORMANCE_DATA도 있다
 * @param minimumBudget IMPOSSIBLE일 때만 필요한 최소 금액(원)
 * @param questions     NEED_INFO일 때만 있는 칸
 * @param uncertain     NO_CHANGE일 때만 있는 칸. 추정값이 기준과 가까워 확실하지 않은 종류 [제안]
 */
public record RecommendationView(String result, List<Choice> options, Integer minimumBudget,
		@JsonInclude(JsonInclude.Include.NON_NULL) List<QuestionView> questions,
		@JsonInclude(JsonInclude.Include.NON_NULL) List<Uncertain> uncertain) {

	/**
	 * @param diffFromBudget 예산을 비웠으면 null
	 * @param upgrade        새로 맞추는 견적이면 null
	 */
	public record Choice(String variant, String code, int total, Integer diffFromBudget, UpgradeChoice upgrade) {
	}

	/** 모양은 견적 읽기의 upgrade와 같다 (API 초안 3-3) */
	public record UpgradeChoice(List<Kind> keep, List<Replaced> replace, List<Kind> unknown, List<Uncertain> uncertain) {
	}

	/** @param ownedName 가진 것이 없거나 모르면 null */
	public record Replaced(Kind kind, String ownedName, String reason, String message, long partId, String name, int amount,
			List<Alternative> alternatives) {
	}

	/** @param priceDiff 바꿀 부품보다 더 드는 돈(원). 싸면 음수 */
	public record Alternative(long partId, String name, int amount, int priceDiff, String verdictAfter, String message) {
	}

	public record Uncertain(Kind kind, String message) {
	}

	public record QuestionView(String code, Kind kind, String message, String next) {
	}

}
