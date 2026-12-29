package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.Comparator;
import java.util.List;

/**
 * 최상급 게임 견적에서 램을 기본 용량으로 올릴 때 (01 5-1 "예산이 모자랄 때")
 *
 * @param priceDiff 더 드는 돈(원)
 */
public record RamUpgrade(int totalGb, int priceDiff) {

	private static final String TOP_TIER = "최상급";

	/**
	 * 보급에서 낮춘 램은 균형 검사 주의가 차액을 알리므로 최상급만 본다.
	 *
	 * @param goal  게임 견적이 아니면 null
	 * @param ramGb 지금 견적의 램 용량. 모르면 null
	 * @param rams  오늘 살 수 있는 램
	 * @return 알릴 것이 없으면 null
	 */
	public static RamUpgrade find(GameGoal goal, String gpuTier, Integer ramGb, String ramType, int ramPrice, List<Item> rams) {
		if (goal == null || goal.group() == GameGroup.LIGHT || !TOP_TIER.equals(gpuTier)) return null;
		if (ramGb == null || ramGb != Memory.lowered(TOP_TIER).gb()) return null;
		Memory basic = Memory.basic(TOP_TIER);
		return rams.stream()
			.filter(ram -> ram.has("totalGb", basic.gb()) && ram.has("speedMhz", basic.speedMhz())
					&& ram.text("ramType").equals(ramType))
			.min(Comparator.comparing(Item::price))
			.map(cheapest -> new RamUpgrade(basic.gb(), cheapest.price() - ramPrice))
			.filter(upgrade -> upgrade.priceDiff() > 0)
			.orElse(null);
	}

}
