package com.fivemeowtes.pcbuild.builds.application.usecase;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 밖에 보여 주는 견적 (API 초안 3-3). 다른 이슈에서 채울 칸은 지금 항상 null이다.
 *
 * @param otherBrand  엔비디아/AMD 다른 쪽 견적 (#34)
 * @param verdict     고른 부품끼리의 판정. 맞춰 볼 부품이 없으면 null
 * @param performance 예상 성능 (#34)
 * @param upgrade     업그레이드에서 바꾼 것 (#35)
 * @param explanation AI 설명 (#48)
 * @param shared      공유한 날의 값. 공유용 사본이 아니면 null
 */
public record BuildView(String code, String name, int revision, boolean readOnly, String variant, String siblingCode,
		Object otherBrand, Map<String, Object> conditions, Integer budget, int total, List<Map<String, Object>> items,
		String verdict, List<CheckView.Issue> issues, Object performance, Object upgrade, Object explanation, Purchase purchase,
		Shared shared) {

	/**
	 * @param total   공유한 날의 총액
	 * @param checked 공유할 때의 부품으로 간섭 확인을 했나. 불가가 나왔어도 true
	 */
	public record Shared(LocalDate date, int total, boolean checked) {
	}

	/** 품절된 부품 대신 살 것 (05 P22) */
	public record Substitute(long partId, String name, int amount, int priceDiff, String verdictAfter) {
	}

	/** @param reason SHARED, INCOMPLETE, NOT_CHECKED, CHANGED, FAIL. 열렸으면 null */
	public record Purchase(boolean open, String reason, List<Kind> missing, List<String> unchecked) {
	}

}
