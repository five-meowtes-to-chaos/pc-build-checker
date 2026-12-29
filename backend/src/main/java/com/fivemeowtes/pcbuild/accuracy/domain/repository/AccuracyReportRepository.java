package com.fivemeowtes.pcbuild.accuracy.domain.repository;

import com.fivemeowtes.pcbuild.accuracy.domain.model.AccuracyReport;

/** 지표 결과 파일 (06 E13) */
public interface AccuracyReportRepository {

	AccuracyReport load();

}
