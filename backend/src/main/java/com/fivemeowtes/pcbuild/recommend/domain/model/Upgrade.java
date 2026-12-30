package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 업그레이드에서 바꾼 것 (API 초안 3-2 upgrade)
 *
 * @param kept      그대로 쓰는 부품
 * @param uncertain 추정값이 바꿀지 정하는 기준과 가까워 확실하지 않은 종류
 */
public record Upgrade(List<OwnedItem> kept, List<Replaced> replaced, List<Kind> uncertain) {

	/** 목표를 못 넘음, 다른 부품을 바꿔서 같이 바꿔야 함, 가진 것이 없음 */
	public enum Reason {

		PERFORMANCE, COMPATIBILITY, NOT_OWNED

	}

	/**
	 * @param ownedName 가진 것이 없거나 모르면 null
	 * @param item      새로 살 부품
	 */
	public record Replaced(Kind kind, String ownedName, Reason reason, String message, Item item, List<Alternative> alternatives) {
	}

	/** 확인할 것이 있지만 더 싼 부품 */
	public record Alternative(Item item, String message) {
	}

}
