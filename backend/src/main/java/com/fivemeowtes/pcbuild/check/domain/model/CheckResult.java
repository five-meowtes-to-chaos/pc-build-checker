package com.fivemeowtes.pcbuild.check.domain.model;

import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 검사 하나의 결과. 통과한 검사도 근거 숫자와 함께 남긴다.
 *
 * @param actual 필요한 값
 * @param limit 가진 값
 * @param over 모자란 만큼. 통과면 0. 숫자로 재지 않는 검사는 셋 다 null
 * @param message 통과면 null
 */
public record CheckResult(CheckName check, Verdict verdict, List<Kind> kinds, Double actual, Double limit, Double over,
		String unit, String message) {
}
