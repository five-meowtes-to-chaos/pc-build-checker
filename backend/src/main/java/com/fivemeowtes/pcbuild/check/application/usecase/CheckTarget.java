package com.fivemeowtes.pcbuild.check.application.usecase;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 판정할 견적. 아직 고르지 않은 부품은 넣지 않는다.
 *
 * @param purpose GAME, VIDEO, LOCAL_AI. 직접 고른 견적이면 null
 */
public record CheckTarget(String purpose, List<Part> parts) {

	/**
	 * @param owned    쓰던 부품인가. 쓰던 부품끼리는 보지 않는다
	 * @param price    개수를 다 합한 오늘 가격(원)
	 * @param spec     칸 이름은 부품 목록(API 초안 3-8)과 같다. 모르는 칸은 비우고, 사용자가 "모름"을 고른 부품이면 통째로 null
	 * @param assumed  그래픽카드 제품을 몰라 가장 긴 제품의 치수를 넣었나
	 */
	public record Part(Long partId, String name, Kind kind, boolean owned, int price, int quantity, Map<String, Object> spec,
			boolean assumed) {
	}

	/** 그 종류의 부품을 이것 하나로 바꾼 견적 */
	public CheckTarget with(Part part) {
		return new CheckTarget(purpose,
				Stream.concat(parts.stream().filter(each -> each.kind() != part.kind()), Stream.of(part)).toList());
	}

}
