package com.fivemeowtes.pcbuild.builds.application.usecase;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 저장할 추천 견적. 한 번에 함께 나온 것을 모두 담는다.
 *
 * @param budget 업그레이드에서 비웠으면 null
 * @param sides  먼저 보여 줄 브랜드부터. 그 안에서는 먼저 보여 줄 안부터 하나나 둘
 */
public record RecommendedBuilds(Map<String, Object> conditions, Integer budget, List<List<Choice>> sides) {

	/**
	 * @param variant ENOUGH, IN_BUDGET, MEET_GOAL
	 * @param partIds 새로 살 부품
	 * @param upgrade 새로 맞추는 견적이면 null
	 */
	public record Choice(String variant, List<Long> partIds, Upgrade upgrade) {
	}

	/**
	 * @param kept      그대로 쓰는 부품
	 * @param uncertain 추정값이 기준과 가까워 확실하지 않은 종류
	 */
	public record Upgrade(List<Kept> kept, List<Replaced> replaced, List<Kind> uncertain) {
	}

	/** partId, customName, unknown 중 하나만 있다. */
	public record Kept(Kind kind, Long partId, int quantity, boolean assumed, boolean unknown, String customName,
			Map<String, Object> customSpec) {
	}

	/** @param alternatives 확인할 것이 있지만 더 싼 부품 */
	public record Replaced(Kind kind, String ownedName, String reason, String message, long partId, List<Alternative> alternatives) {
	}

	public record Alternative(long partId, String message) {
	}

}
