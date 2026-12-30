package com.fivemeowtes.pcbuild.builds.application.usecase;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 밖에 보여 주는 견적 (API 초안 3-3). 다른 이슈에서 채울 칸은 지금 항상 null이다.
 *
 * @param otherBrand  엔비디아/AMD 다른 쪽 견적. 없거나 두 견적의 브랜드가 같아졌으면 null
 * @param verdict     고른 부품끼리의 판정. 맞춰 볼 부품이 없으면 null
 * @param performance 예상 성능. 추천한 견적이 아니면 null
 * @param ramUpgrade  최상급 게임 견적에서 램을 32GB로 낮췄으면 64GB로 올릴 때의 차액. 아니면 null
 * @param upgrade     업그레이드에서 바꾼 것. 아니면 null
 * @param explanation AI 설명 (#48)
 * @param shared      공유한 날의 값. 공유용 사본이 아니면 null
 */
public record BuildView(String code, String name, int revision, boolean readOnly, String variant, String siblingCode,
		OtherBrand otherBrand, Map<String, Object> conditions, Integer budget, int total, List<Map<String, Object>> items,
		String verdict, List<CheckView.Issue> issues, Performance performance, RamUpgrade ramUpgrade, UpgradeView upgrade,
		Object explanation, Purchase purchase, Shared shared) {

	/**
	 * @param level   예상 성능 판정. 자료가 없으면 null
	 * @param changed 부품을 바꾼 견적인가. 가진 부품으로 바꾸면 총액이 줄어서 화면에 알린다
	 */
	public record OtherBrand(String brand, String code, int total, String level, boolean changed) {
	}

	/**
	 * @param level        GOOD, OK, HARD. 자료가 없으면 숫자와 함께 null이고 notice만 있다
	 * @param requirements 영상 편집의 근거. 다른 용도에는 이 칸이 없다
	 * @param fix          예상 성능을 올릴 방법. 없으면 이 칸도 없다
	 */
	public record Performance(String purpose, String level, Integer target, Integer value, String unit, Integer gpuFps,
			Integer cpuFps, Kind bottleneck, boolean estimated, String settings, LocalDate measuredOn, String notice,
			@JsonInclude(JsonInclude.Include.NON_NULL) List<Requirement> requirements,
			@JsonInclude(JsonInclude.Include.NON_NULL) Fix fix) {
	}

	/** @param name RAM, VRAM, DECODER. DECODER는 숫자 칸이 null이다 */
	public record Requirement(String name, Integer needed, Integer actual, String unit, boolean ok) {
	}

	/**
	 * 예상 성능을 올릴 그래픽카드
	 *
	 * @param priceDiff 그래픽카드만 바꿀 때 더 드는 돈(원)
	 */
	public record Fix(String message, int priceDiff) {
	}

	/** @param priceDiff 더 드는 돈(원) */
	public record RamUpgrade(int totalGb, int priceDiff) {
	}

	/**
	 * @param total   공유한 날의 총액
	 * @param checked 공유할 때의 부품으로 간섭 확인을 했나. 불가가 나왔어도 true
	 */
	public record Shared(LocalDate date, int total, boolean checked) {
	}

	/** 품절된 부품 대신 살 것 (05 P22) */
	public record Substitute(long partId, String name, int amount, int priceDiff, String verdictAfter) {
	}

	/** @param reason SHARED, INCOMPLETE, NOT_CHECKED, CHANGED, FAIL. 열렸으면 null */
	public record Purchase(boolean open, String reason, List<Kind> missing, List<String> unchecked) {
	}

}
