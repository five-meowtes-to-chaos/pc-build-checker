package com.fivemeowtes.pcbuild.check.domain.model;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 걸린 검사를 푸는 부품.
 *
 * @param priceDiff 지금보다 더 드는 돈(원). 덜 들면 음수
 * @param verdictAfter 이 부품 하나만 바꾸거나 더했을 때 견적 전체의 판정
 * @param added true면 쓰던 것을 두고 하나 더 산다. SSD만 그렇다
 */
public record Fix(Kind kind, Long partId, String name, int priceDiff, Verdict verdictAfter, boolean added) {
}
