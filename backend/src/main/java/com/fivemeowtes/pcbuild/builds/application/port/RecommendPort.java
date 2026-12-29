package com.fivemeowtes.pcbuild.builds.application.port;

import java.util.Map;

import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Performance;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.RamUpgrade;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;

/** 견적이 추천에 묻는 것 */
public interface RecommendPort {

	/**
	 * @param gpu 목록에 없는 부품이면 null
	 * @param cpu 목록에 없는 부품이면 null
	 * @return 게임 견적이 아니면 null
	 */
	Performance findPerformance(Map<String, Object> conditions, ListedPart gpu, ListedPart cpu);

	/**
	 * @param cooler 목록에 없는 부품이면 null
	 * @return 알릴 것이 없으면 null
	 */
	RamUpgrade findRamUpgrade(Map<String, Object> conditions, ListedPart gpu, ListedPart ram, ListedPart cooler);

}
