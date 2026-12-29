package com.fivemeowtes.pcbuild.accuracy.domain.model;

import java.time.LocalDate;
import java.util.List;

/**
 * AI 지표 하나의 결과 (06 E13, 01 5-2). 측정 전에는 value와 measuredOn이 null이다.
 *
 * @param key        지표 이름. 예: SCREENSHOT
 * @param name       화면에 보일 이름
 * @param value      잰 값. 측정 전이면 null
 * @param unit       값의 단위. 예: %, 건, 개
 * @param target     목표. 목표 없이 숫자만 보고하는 항목은 null (01 5-2 커뮤니티 비교의 총액 차이)
 * @param comparison 목표와 비교하는 방법
 * @param cases      시험 개수
 * @param caseUnit   시험 개수의 단위. 예: 칸, 개
 * @param measuredOn 잰 날짜
 * @param note       재는 방법 한 줄
 * @param details    같이 봐야 통과인 조건. 예: 지표 ④의 치명 오류 0건
 */
public record Metric(String key, String name, Double value, String unit, Double target, Comparison comparison,
		Integer cases, String caseUnit, LocalDate measuredOn, String note, List<Metric> details) {

	public Metric {
		comparison = comparison == null ? Comparison.NONE : comparison;
		details = details == null ? List.of() : List.copyOf(details);
	}

	/**
	 * 측정 날짜 · 시험 개수 · 목표 없이 숫자만 보여 줄 수 없다 (05 P21).
	 * 목표 없이 숫자만 보고하기로 정한 항목(NONE)은 목표가 없어도 된다.
	 */
	public boolean showable() {
		return value != null && measuredOn != null && cases != null
				&& (comparison == Comparison.NONE || target != null);
	}

	/** 목표에 닿았나. 목표가 없거나 보여 줄 수 없으면 null. 같이 봐야 하는 조건이 하나라도 못 닿으면 false */
	public Boolean passed() {
		if (!showable() || comparison == Comparison.NONE) {
			return null;
		}
		boolean own = comparison == Comparison.AT_LEAST ? value >= target : value <= target;
		return own && details.stream().map(this::detailOf).map(Metric::passed).noneMatch(Boolean.FALSE::equals);
	}

	/** 같이 봐야 하는 조건은 시험 개수와 날짜를 따로 적지 않으면 이 지표의 것을 쓴다 */
	public Metric detailOf(Metric detail) {
		return new Metric(detail.key, detail.name, detail.value, detail.unit, detail.target, detail.comparison,
				detail.cases != null ? detail.cases : cases, detail.cases != null ? detail.caseUnit : caseUnit,
				detail.measuredOn != null ? detail.measuredOn : measuredOn, detail.note, detail.details);
	}

	/** 같이 봐야 하는 조건에 이 지표의 시험 개수와 날짜를 채운 것 */
	public Metric withDetailsFilled() {
		return new Metric(key, name, value, unit, target, comparison, cases, caseUnit, measuredOn, note,
				details.stream().map(this::detailOf).toList());
	}

}
