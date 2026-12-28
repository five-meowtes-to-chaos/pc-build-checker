package com.fivemeowtes.pcbuild.parts.domain.model;

/** 최근 1년 가격과 비교해 지금이 싼 편인지 (04 F12). 숫자는 기획 문서에 없어서 정한 것이다 [제안]. */
public enum Trend {

	LOW, NORMAL, HIGH;

	/** 평균과 이만큼(%) 이상 차이 나면 싼 편이나 비싼 편 */
	private static final int GAP_PERCENT = 5;

	/** 모은 날이 이보다 적으면 비교할 수 없어 보통으로 둔다 */
	private static final int MIN_DAYS = 7;

	/** @param average 시연용 값을 뺀 1년 평균. 지어낸 값으로 "싼 편"이라고 말하지 않으려는 것이다 */
	public static Trend of(double now, double average, int days) {
		if (days < MIN_DAYS) {
			return NORMAL;
		}
		double percent = now * 100 / average;
		return percent <= 100 - GAP_PERCENT ? LOW : percent >= 100 + GAP_PERCENT ? HIGH : NORMAL;
	}

}
