package com.fivemeowtes.pcbuild.builds.application.usecase;

import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 업그레이드에서 바꾼 것 (API 초안 3-2 upgrade)
 *
 * @param keep      그대로 쓰는 종류. 모르는 부품도 넣는다
 * @param unknown   사용자가 모른다고 한 종류
 * @param uncertain 추정값이 기준과 가까워 바꿀지가 확실하지 않은 종류 [제안]
 */
public record UpgradeView(List<Kind> keep, List<Replaced> replace, List<Kind> unknown, List<Uncertain> uncertain) {

	/** @param ownedName 가진 것이 없거나 모르면 null */
	public record Replaced(Kind kind, String ownedName, String reason, String message, long partId, String name, int amount,
			List<Alternative> alternatives) {
	}

	/** @param priceDiff 바꿀 부품보다 더 드는 돈(원). 싸면 음수 */
	public record Alternative(long partId, String name, int amount, int priceDiff, String verdictAfter, String message) {
	}

	public record Uncertain(Kind kind, String message) {

		public static Uncertain of(Kind kind) {
			return new Uncertain(kind, "기준 근처라 확실하지 않아요");
		}

	}

}
