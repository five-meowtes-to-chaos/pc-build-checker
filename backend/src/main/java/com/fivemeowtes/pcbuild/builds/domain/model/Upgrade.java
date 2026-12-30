package com.fivemeowtes.pcbuild.builds.domain.model;

import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 업그레이드에서 바꾼 이유. 이름과 가격은 바뀌므로 저장하지 않고 읽을 때 채운다 (API 초안 3-3).
 *
 * @param uncertain 추정값이 바꿀지 정하는 기준과 가까워 확실하지 않은 종류
 */
public record Upgrade(List<Replaced> replace, List<Kind> uncertain) {

	/**
	 * @param ownedName 가진 것이 없거나 모르면 null
	 * @param partId    추천한 부품. 사용자가 다른 것으로 바꾸면 대체안은 옛것이 된다
	 */
	public record Replaced(Kind kind, String ownedName, String reason, String message, long partId, List<Alternative> alternatives) {
	}

	public record Alternative(long partId, String message) {
	}

}
