package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 가진 부품 하나.
 *
 * @param partId       목록에서 찾지 못했거나 모르면 null
 * @param name         목록의 이름이나 읽은 글자. 모르면 null
 * @param spec         아는 규격만. 칸 이름은 {@link Item}과 같다
 * @param assumed      그래픽카드 제품을 몰라 칩셋만 아나
 * @param productAsked 그 제품을 물었는데 모른다고 했나
 * @param unknown      사용자가 모른다고 한 부품
 */
public record OwnedItem(Kind kind, Long partId, String name, Map<String, Object> spec, int quantity, boolean assumed,
		boolean productAsked, boolean unknown) {

	String text(String key) {
		return spec.get(key) instanceof String text ? text : null;
	}

	/** 판매가 끝나 칩셋 등급이 없는 그래픽카드. 길이는 그 칩셋에서 가장 긴 제품의 값이다 */
	boolean isOldGpu() {
		return kind == Kind.GPU && spec.get("chipset") != null && spec.get("tier") == null;
	}

	/** 레이 트레이싱 전용 회로가 없는 GTX와 RX 5000번대까지. 켠 프레임 값이 일부러 비어 있다 */
	boolean lacksRayTracing() {
		return kind == Kind.GPU && text("chipset") != null && text("chipset").matches("(GTX |RX 5\\d0).*");
	}

}
