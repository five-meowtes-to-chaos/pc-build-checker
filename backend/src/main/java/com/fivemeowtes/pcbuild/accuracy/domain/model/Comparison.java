package com.fivemeowtes.pcbuild.accuracy.domain.model;

/** 목표와 비교하는 방법 */
public enum Comparison {

	/** 목표 이상이면 통과. 예: 스크린샷 90% 이상 */
	AT_LEAST,

	/** 목표 이하면 통과. 예: 호환 오류 0% */
	AT_MOST,

	/** 목표 없이 숫자만 보고한다 (01 5-2 커뮤니티 비교의 총액 차이 · 부품 균형 경고 수) */
	NONE

}
