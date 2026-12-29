package com.fivemeowtes.pcbuild.owned.domain.model;

/** 읽은 이름을 목록과 맞춘 결과 (API 초안 v0.3 3-9 match). */
public enum Match {

	/** 찾음 */
	FOUND,
	/** 칩셋은 알지만 제품을 골라야 함 */
	PICK_PRODUCT,
	/** 제품은 모르지만 판정할 규격은 앎 (램, 보드) */
	SPEC_FOUND,
	/** 내장 그래픽만 있음 (그래픽카드만) */
	INTEGRATED,
	/** 두 목록에 없어 직접 입력 */
	NOT_IN_LIST,
	/** 못 읽음 */
	UNREADABLE

}
