package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;

/**
 * 로컬 AI 예상 성능 (REC-4, rec34-work-rules.md 2절). 그래픽카드 메모리가 문턱 이상이면 쾌적, 그래픽카드 메모리에 (시스템 램 − 8GB)를 더해
 * 문턱 이상이면 가능(느림), 아니면 버거움이다. 브랜드는 보지 않는다.
 *
 * @param target 그래픽카드 메모리 문턱(GB). 서비스만 쓰면 null
 * @param value 그래픽카드 메모리(GB). 모르면 null
 * @param notice 계산하지 않은 까닭. 계산했으면 null
 * @param fix 쾌적하려면 고를 그래픽카드. 금액은 견적 코드가 붙인다. 없으면 null
 */
public record AiPerformance(Level level, Integer target, Integer value, String notice, String fix) {

	static final String SERVICE_ONLY = "서비스만 쓰면 PC 성능과 거의 상관없어요. 다른 용도를 골라 주세요";

	static final String UNKNOWN_VRAM = "그래픽카드 메모리를 몰라 로컬 AI 예상 성능을 계산하지 못했어요";

	static final String UNKNOWN_RAM = "램 용량을 몰라 로컬 AI 예상 성능을 계산하지 못했어요";

	/** 시스템 램 중 윈도우와 앱이 쓰는 몫 (석민 12/28, 01 v2.41) */
	static final int OS_RESERVE_GB = 8;

	/** 파는 그래픽카드 칩셋과 메모리. 등급 순으로 넘긴다 */
	public record Card(String chipset, int vramGb) {
	}

	/**
	 * @param runsLocally "내 PC에서 직접 돌리나요?"에 예라고 했는지 (05 P13)
	 * @param vramGb 목록 밖 그래픽카드라 모르면 null
	 * @param ramGb 시스템 램 전체. 모르면 null. 그래픽카드 메모리만으로 쾌적이면 보지 않는다
	 * @param selling 쾌적하려면 고를 카드를 찾을 목록. 안 붙이려면 빈 목록 (API 초안 3-7)
	 */
	public static AiPerformance judge(AiTask task, boolean runsLocally, Integer vramGb, Integer ramGb, List<Card> selling) {
		if (!runsLocally) return new AiPerformance(null, null, null, SERVICE_ONLY, null);
		int needed = task.neededVramGb();
		if (vramGb == null) return new AiPerformance(null, needed, null, UNKNOWN_VRAM, null);
		Level level;
		if (vramGb >= needed) level = Level.GOOD;
		else if (ramGb == null) return new AiPerformance(null, needed, vramGb, UNKNOWN_RAM, null);
		else if (vramGb + Math.max(ramGb - OS_RESERVE_GB, 0) >= needed) level = Level.OK;
		else level = Level.HARD;
		String fix = level == Level.GOOD ? null
				: selling.stream().filter(card -> card.vramGb() >= needed).findFirst().map(card -> "쾌적하려면 " + card.chipset()).orElse(null);
		return new AiPerformance(level, needed, vramGb, null, fix);
	}

}
