package com.fivemeowtes.pcbuild.recommend.application.usecase;

import java.time.LocalDate;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 예상 성능 (API 초안 3-3 performance). 자료가 없으면 판정과 숫자가 비고 안내 문구만 있다. */
public record PerformanceView(String purpose, String level, Integer target, Integer value, String unit, Integer gpuFps,
		Integer cpuFps, Kind bottleneck, boolean estimated, String settings, LocalDate measuredOn, String notice) {
}
