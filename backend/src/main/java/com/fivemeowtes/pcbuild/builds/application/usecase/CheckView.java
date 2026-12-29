package com.fivemeowtes.pcbuild.builds.application.usecase;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 간섭 확인 응답 (API 초안 3-5).
 *
 * @param stopAt     3D가 멈추는 곳. 불가가 없으면 null
 * @param dimensions 3D가 쓰는 크기. 모르는 값은 null
 */
public record CheckView(String code, int revision, String verdict, String stopAt, List<Issue> issues,
		Map<Kind, Map<String, Object>> dimensions) {

	/** 걸린 검사 하나. 통과한 검사는 보내지 않는다 */
	public record Issue(String check, String verdict, String step, List<Kind> kinds, Double actual, Double limit,
			Double over, String unit, String message, List<Fix> fixes) {
	}

	/**
	 * 이 부품으로 바꾸면 풀린다.
	 *
	 * @param verdictAfter 바꾼 뒤 견적 전체의 판정
	 * @param added        true면 쓰던 것을 두고 하나 더 산다
	 */
	public record Fix(Kind kind, Long partId, String name, int priceDiff, String verdictAfter, boolean added) {
	}

}
