package com.fivemeowtes.pcbuild.accuracy.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

/** 보여 줄 수 있는 값(05 P21)과 목표 달성. 숫자는 시험용이다. */
class MetricTests {

	static final LocalDate DAY = LocalDate.of(2027, 1, 13);

	static Metric screenshot(Double value, Integer cases, LocalDate on) {
		return new Metric("SCREENSHOT", "① 스크린샷", value, "%", 90.0, Comparison.AT_LEAST, cases, "칸", on, null, null);
	}

	static Metric explanation(double value, double fatal) {
		Metric detail = new Metric("FATAL", "치명 오류", fatal, "건", 0.0, Comparison.AT_MOST, null, null, null, null, null);
		return new Metric("EXPLANATION", "④ 설명", value, "%", 98.0, Comparison.AT_LEAST, 100, "개", DAY, null,
				List.of(detail));
	}

	@Test
	void 날짜와_시험_개수와_목표가_있어야_보여_줄_수_있다() {
		assertTrue(screenshot(92.5, 120, DAY).showable());
		assertFalse(screenshot(92.5, 120, null).showable());
		assertFalse(screenshot(92.5, null, DAY).showable());
		assertFalse(screenshot(null, 120, DAY).showable());
		Metric noTarget = new Metric("X", "x", 1.0, "%", null, Comparison.AT_LEAST, 10, "개", DAY, null, null);
		assertFalse(noTarget.showable());
	}

	@Test
	void 목표_없이_숫자만_보고하는_항목은_목표가_없어도_보이고_달성은_없다() {
		Metric total = new Metric("COMMUNITY_TOTAL", "총액 차이", 120000.0, "원", null, Comparison.NONE, 19, "개", DAY,
				null, null);
		assertTrue(total.showable());
		assertNull(total.passed());
	}

	@Test
	void 목표_이상과_이하를_비교한다() {
		assertTrue(screenshot(90.0, 120, DAY).passed());
		assertFalse(screenshot(89.9, 120, DAY).passed());
		Metric errors = new Metric("COMPATIBILITY", "②", 1.0, "%", 0.0, Comparison.AT_MOST, 100, "개", DAY, null, null);
		assertFalse(errors.passed());
	}

	@Test
	void 측정_전이면_달성도_없다() {
		assertNull(screenshot(null, 120, null).passed());
	}

	@Test
	void 같이_봐야_하는_조건이_하나라도_못_닿으면_실패다() {
		assertTrue(explanation(99, 0).passed());
		assertFalse(explanation(99, 1).passed());
		assertFalse(explanation(97, 0).passed());
	}

	@Test
	void 같이_봐야_하는_조건은_지표의_시험_개수와_날짜를_물려받는다() {
		Metric filled = explanation(99, 0).withDetailsFilled().details().get(0);
		assertEquals(Integer.valueOf(100), filled.cases());
		assertEquals("개", filled.caseUnit());
		assertEquals(DAY, filled.measuredOn());
		assertTrue(filled.showable());
	}

	@Test
	void 하나라도_보여_줄_수_있으면_측정한_것이다() {
		assertFalse(new AccuracyReport(List.of(screenshot(null, 120, null)), List.of()).measured());
		assertTrue(new AccuracyReport(List.of(screenshot(92.5, 120, DAY)), List.of()).measured());
	}

}
