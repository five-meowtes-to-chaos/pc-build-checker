package com.fivemeowtes.pcbuild.accuracy.application.usecase;

import java.time.LocalDate;
import java.util.List;

/**
 * 밖에 보여 주는 AI 정확도 결과 (GET /accuracy).
 *
 * @param measured  하나라도 잰 결과가 있나. false면 화면은 "1/14에 측정 결과를 올려요"를 보인다 (07 S9)
 * @param metrics   지표 ①~⑤
 * @param community 커뮤니티 견적 비교
 */
public record AccuracyView(boolean measured, List<MetricView> metrics, List<MetricView> community) {

	/**
	 * 날짜 · 시험 개수 · 목표가 없는 값은 value가 null로 나간다 (05 P21).
	 *
	 * @param comparison AT_LEAST, AT_MOST, NONE(목표 없이 숫자만)
	 * @param passed     목표에 닿았나. 측정 전이거나 목표가 없으면 null. 못 닿아도 그대로 보인다 (05 P21)
	 */
	public record MetricView(String key, String name, Double value, String unit, Double target, String comparison,
			Integer cases, String caseUnit, LocalDate measuredOn, Boolean passed, String note, List<MetricView> details) {
	}

}
