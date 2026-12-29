package com.fivemeowtes.pcbuild.builds.domain.model;

import java.util.List;
import java.util.Map;

/**
 * AI 설명에 쓸 수 있는 사실. 설명 문장의 부품명 · 가격 · 숫자는 여기 있는 것만 쓸 수 있다 (01 5-2 지표 ④, 05 P19).
 *
 * @param conditions  견적을 만든 조건. 직접 고르기면 null
 * @param budget      예산. 없으면 null
 * @param total       새로 사는 부품의 합계
 * @param items       담긴 부품
 * @param verdict     간섭 판정 PASS, WARN, FAIL. 맞춰 볼 부품이 없으면 null
 * @param issues      걸린 검사
 * @param performance 예상 성능 (#34). 아직 없으면 null
 */
public record ExplanationFacts(Map<String, Object> conditions, Integer budget, int total, List<Line> items, String verdict,
		List<Issue> issues, Map<String, Object> performance) {

	public ExplanationFacts {
		items = List.copyOf(items);
		issues = List.copyOf(issues);
	}

	/**
	 * @param name  부품 이름. 직접 넣은 부품은 사용자가 넣은 이름, 모르는 부품은 null
	 * @param price 개수를 곱한 가격. 가진 부품이나 가격이 없으면 null
	 */
	public record Line(String kind, String name, Integer price, int quantity, boolean owned) {
	}

	/**
	 * @param priceDiffs 고칠 부품으로 바꿀 때의 가격 차이
	 */
	public record Issue(String verdict, String message, Double actual, Double limit, Double over, String unit,
			List<Integer> priceDiffs) {

		public Issue {
			priceDiffs = priceDiffs == null ? List.of() : List.copyOf(priceDiffs);
		}

	}

}
