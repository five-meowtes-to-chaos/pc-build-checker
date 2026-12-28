package com.fivemeowtes.pcbuild.builds;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.parts.Kind;

/**
 * 견적 읽기 응답 (API 초안 3-3). 다른 이슈에서 채울 칸은 지금 항상 null이다.
 *
 * @param otherBrand  엔비디아/AMD 다른 쪽 견적 (#34)
 * @param verdict     고른 부품끼리의 판정. 판정 규칙(#30, #31)을 잇기 전에는 null
 * @param performance 예상 성능 (#34)
 * @param upgrade     업그레이드에서 바꾼 것 (#35)
 * @param explanation AI 설명 (#48)
 * @param shared      공유한 날의 값 (#39)
 */
record BuildResponse(String code, String name, int revision, boolean readOnly, String variant, String siblingCode,
		Object otherBrand, Map<String, Object> conditions, Integer budget, int total, List<Map<String, Object>> items,
		String verdict, List<Object> issues, Object performance, Object upgrade, Object explanation, Purchase purchase,
		Object shared) {

	/** @param reason INCOMPLETE, NOT_CHECKED, CHANGED, FAIL. 열렸으면 null */
	record Purchase(boolean open, String reason, List<Kind> missing, List<String> unchecked) {
	}

}
