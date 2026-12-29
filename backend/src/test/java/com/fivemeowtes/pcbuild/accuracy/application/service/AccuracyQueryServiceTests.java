package com.fivemeowtes.pcbuild.accuracy.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.accuracy.application.usecase.AccuracyView;
import com.fivemeowtes.pcbuild.accuracy.application.usecase.AccuracyView.MetricView;
import com.fivemeowtes.pcbuild.accuracy.domain.model.AccuracyReport;
import com.fivemeowtes.pcbuild.accuracy.domain.model.Comparison;
import com.fivemeowtes.pcbuild.accuracy.domain.model.Metric;

/** 파일 대신 가짜 저장소로 돈다. 숫자는 시험용이다. */
class AccuracyQueryServiceTests {

	static final LocalDate DAY = LocalDate.of(2027, 1, 13);

	static AccuracyView find(Metric... metrics) {
		return new AccuracyQueryService(() -> new AccuracyReport(List.of(metrics), List.of())).find();
	}

	@Test
	void 목표에_못_미친_지표도_그대로_보인다() {
		Metric low = new Metric("SCREENSHOT", "①", 85.0, "%", 90.0, Comparison.AT_LEAST, 120, "칸", DAY, null, null);
		MetricView view = find(low).metrics().get(0);
		assertEquals(85.0, view.value());
		assertEquals(DAY, view.measuredOn());
		assertFalse(view.passed());
	}

	@Test
	void 날짜가_없는_값은_숫자를_내보내지_않는다() {
		Metric noDate = new Metric("SCREENSHOT", "①", 95.0, "%", 90.0, Comparison.AT_LEAST, 120, "칸", null, null, null);
		AccuracyView view = find(noDate);
		assertFalse(view.measured());
		assertNull(view.metrics().get(0).value());
		assertNull(view.metrics().get(0).passed());
		assertEquals(90.0, view.metrics().get(0).target());
	}

	@Test
	void 같이_봐야_하는_조건에_지표의_날짜와_개수를_채워_보낸다() {
		Metric fatal = new Metric("FATAL", "치명 오류", 0.0, "건", 0.0, Comparison.AT_MOST, null, null, null, null, null);
		Metric explanation = new Metric("EXPLANATION", "④", 99.0, "%", 98.0, Comparison.AT_LEAST, 100, "개", DAY, null,
				List.of(fatal));
		MetricView view = find(explanation).metrics().get(0);
		assertTrue(view.passed());
		assertEquals(Integer.valueOf(100), view.details().get(0).cases());
		assertEquals(DAY, view.details().get(0).measuredOn());
		assertEquals("AT_MOST", view.details().get(0).comparison());
	}

}
