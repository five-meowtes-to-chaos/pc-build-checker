package com.fivemeowtes.pcbuild.check.application.usecase;

import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 견적 전체의 판정.
 *
 * @param verdict PASS, WARN, FAIL. 맞춰 볼 부품이 없으면 null
 * @param stopAt  3D가 멈추는 곳. 불가가 없으면 null
 * @param issues  걸린 검사 전부. 불가가 먼저 온다
 */
public record JudgementView(String verdict, String stopAt, List<Issue> issues) {

	/**
	 * 걸린 검사 하나.
	 *
	 * @param check 검사 이름 (API 초안 3-5)
	 * @param step  3D에서 이 검사가 걸리는 곳
	 * @param fixes 고칠 부품을 찾지 않았으면 빈 목록
	 */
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
