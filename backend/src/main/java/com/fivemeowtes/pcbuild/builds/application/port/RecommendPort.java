package com.fivemeowtes.pcbuild.builds.application.port;

import java.util.Map;

import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Performance;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.RamUpgrade;
import com.fivemeowtes.pcbuild.builds.application.usecase.OtherUse;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;

/** 견적이 추천에 묻는 것 */
public interface RecommendPort {

	/** @return 추천한 견적이 아니면 null */
	Performance findPerformance(Map<String, Object> conditions, Picked picked);

	/** @param picked 그래픽카드나 CPU를 고르지 않았으면 null */
	Performance findOtherUse(OtherUse use, Picked picked);

	/**
	 * 견적에 담긴 부품
	 *
	 * @param gpu      목록에 없는 부품이면 null
	 * @param gpuPrice 가진 것이면 0
	 * @param cpuName  목록의 이름이나 사용자가 적은 이름. 모르면 null
	 * @param ramGb    램 전체 용량. 모르면 null
	 */
	record Picked(ListedPart gpu, int gpuPrice, String cpuName, Integer ramGb) {
	}

	/**
	 * @param cooler 목록에 없는 부품이면 null
	 * @return 알릴 것이 없으면 null
	 */
	RamUpgrade findRamUpgrade(Map<String, Object> conditions, ListedPart gpu, ListedPart ram, ListedPart cooler);

}
