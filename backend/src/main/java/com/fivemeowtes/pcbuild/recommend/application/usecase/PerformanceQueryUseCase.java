package com.fivemeowtes.pcbuild.recommend.application.usecase;

import java.util.Map;

/** 저장한 견적에 붙일 성능. 부품을 바꿀 수 있어서 읽을 때마다 다시 계산한다. */
public interface PerformanceQueryUseCase {

	/**
	 * @param conditions 추천할 때 저장한 조건. 직접 고른 견적이면 null
	 * @return 추천한 견적이 아니면 null
	 */
	PerformanceView findPerformance(Map<String, Object> conditions, CurrentParts parts);

	/**
	 * 다른 용도로 쓰면 낼 성능. 바꿀 부품은 추천하지 않는다 (12/28 확정, PM)
	 *
	 * @param parts 그래픽카드나 CPU를 고르지 않았으면 null
	 */
	PerformanceView findOtherUse(OtherUse use, CurrentParts parts);

	/** @return 알릴 것이 없으면 null */
	RamUpgradeView findRamUpgrade(Map<String, Object> conditions, CurrentRam ram);

	/**
	 * 모르는 값은 null
	 *
	 * @param chipset  그래픽카드 칩셋
	 * @param gpuPrice 견적에 담긴 그래픽카드 가격(원). 가진 것이면 0
	 * @param cpuName  CPU 상품 이름
	 * @param ramGb    램 전체 용량
	 */
	record CurrentParts(String chipset, Integer vramGb, int gpuPrice, String cpuName, Integer ramGb) {
	}

	/**
	 * @param price      견적에 담긴 램 가격(원)
	 * @param coolerSpec 견적에 담긴 쿨러 규격. 모르면 null
	 */
	record CurrentRam(String gpuTier, Integer totalGb, String ramType, int price, Map<String, Object> coolerSpec) {
	}

	/** @param priceDiff 더 드는 돈(원) */
	record RamUpgradeView(int totalGb, int priceDiff) {
	}

}
