package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;

/**
 * @param sides 먼저 보여 줄 브랜드부터. 이 예산으로 만들 수 없으면 빈 목록
 * @param minimumBudget 만들 수 없을 때만 필요한 최소 금액(원). 아니면 null
 */
public record Recommendation(List<Side> sides, Integer minimumBudget) {

	/**
	 * @param brand 그래픽카드를 그대로 쓰는 업그레이드면 null
	 * @param options 먼저 보여 줄 견적부터
	 */
	public record Side(Brand brand, List<Option> options) {
	}

}
