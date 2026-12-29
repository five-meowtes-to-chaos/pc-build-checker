package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;

/**
 * 견적 하나.
 *
 * @param diffFromBudget 예산보다 더 드는 돈(원). 남으면 음수
 * @param performance 프레임 값이 없으면 판정과 숫자가 비고 안내 문구만 있다
 */
public record Option(Variant variant, List<Item> items, int total, int diffFromBudget, Performance performance) {
}
