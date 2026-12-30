package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;

/**
 * 견적 하나.
 *
 * @param diffFromBudget 예산보다 더 드는 돈(원). 남으면 음수이고, 업그레이드에서 예산을 비웠으면 null
 * @param performance 게임의 예상 성능. 영상 편집과 로컬 AI는 저장한 견적을 읽을 때 계산해서 null이다. 프레임 값이 없으면 판정과 숫자가 비고 안내 문구만 있다
 * @param upgrade 업그레이드에서 바꾼 것. 새로 맞추는 견적이면 null
 */
public record Option(Variant variant, List<Item> items, int total, Integer diffFromBudget, Performance performance,
		Upgrade upgrade) {
}
