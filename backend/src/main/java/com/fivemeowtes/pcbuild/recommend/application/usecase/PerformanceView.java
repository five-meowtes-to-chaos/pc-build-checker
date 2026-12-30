package com.fivemeowtes.pcbuild.recommend.application.usecase;

import java.time.LocalDate;
import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 예상 성능 (API 초안 3-3 performance). 자료가 없으면 판정과 숫자가 비고 안내 문구만 있다.
 *
 * @param requirements 영상 편집의 근거. 다른 용도면 null
 * @param fix          예상 성능을 올릴 그래픽카드. 없으면 null
 */
public record PerformanceView(String purpose, String level, Integer target, Integer value, String unit, Integer gpuFps,
		Integer cpuFps, Kind bottleneck, boolean estimated, String settings, LocalDate measuredOn, String notice, List<Requirement> requirements,
		Fix fix) {

	/** @param name RAM, VRAM, DECODER. DECODER는 숫자 칸이 null이다 */
	public record Requirement(String name, Integer needed, Integer actual, String unit, boolean ok) {
	}

	/** @param priceDiff 그래픽카드만 바꿀 때 더 드는 돈(원) */
	public record Fix(String message, int priceDiff) {
	}

}
