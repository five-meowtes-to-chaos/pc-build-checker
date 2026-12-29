package com.fivemeowtes.pcbuild.accuracy.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.fivemeowtes.pcbuild.accuracy.application.usecase.AccuracyQueryUseCase;
import com.fivemeowtes.pcbuild.accuracy.application.usecase.AccuracyView;
import com.fivemeowtes.pcbuild.accuracy.application.usecase.AccuracyView.MetricView;
import com.fivemeowtes.pcbuild.accuracy.domain.model.AccuracyReport;
import com.fivemeowtes.pcbuild.accuracy.domain.model.Metric;
import com.fivemeowtes.pcbuild.accuracy.domain.repository.AccuracyReportRepository;

/** 결과 파일을 읽어 그대로 보여 준다. 목표에 못 미친 지표도 숨기지 않는다 (05 P21). */
@Service
class AccuracyQueryService implements AccuracyQueryUseCase {

	private final AccuracyReportRepository reports;

	AccuracyQueryService(AccuracyReportRepository reports) {
		this.reports = reports;
	}

	@Override
	public AccuracyView find() {
		AccuracyReport report = reports.load();
		return new AccuracyView(report.measured(), viewsOf(report.metrics()), viewsOf(report.community()));
	}

	private static List<MetricView> viewsOf(List<Metric> metrics) {
		return metrics.stream().map(Metric::withDetailsFilled).map(AccuracyQueryService::viewOf).toList();
	}

	/** 날짜 · 시험 개수 · 목표 중 하나라도 없으면 숫자를 내보내지 않는다 (05 P21) */
	static MetricView viewOf(Metric metric) {
		boolean showable = metric.showable();
		return new MetricView(metric.key(), metric.name(), showable ? metric.value() : null, metric.unit(),
				metric.target(), metric.comparison().name(), metric.cases(), metric.caseUnit(),
				showable ? metric.measuredOn() : null, metric.passed(), metric.note(),
				metric.details().stream().map(AccuracyQueryService::viewOf).toList());
	}

}
