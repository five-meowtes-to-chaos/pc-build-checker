package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 오늘 살 수 있는 부품. 품절은 넣지 않는다.
 *
 * @param spec 칸 이름은 부품 목록(API 초안 3-8)과 같다. 모르는 값은 null
 */
public record Item(long partId, Kind kind, String name, int price, Map<String, Object> spec) {

	public String text(String key) {
		return spec.get(key) instanceof String text ? text : null;
	}

	public Integer number(String key) {
		return spec.get(key) instanceof Number number ? (Integer) number.intValue() : null;
	}

	boolean has(String key, int value) {
		return number(key) != null && number(key) == value;
	}

	/** 그래픽카드면 16핀이 필요한가, 파워면 12V-2x6 케이블이 들어 있나. 단자를 모르는 그래픽카드는 케이블 없는 파워를 권하지 않게 16핀으로 본다 */
	boolean has16Pin() {
		return switch (kind) {
			case PSU -> Boolean.TRUE.equals(spec.get("has16pin"));
			case GPU -> spec.get("powerPort") == null || text("powerPort").startsWith("16");
			default -> false;
		};
	}

}
