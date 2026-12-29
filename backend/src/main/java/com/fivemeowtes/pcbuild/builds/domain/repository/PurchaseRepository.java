package com.fivemeowtes.pcbuild.builds.domain.repository;

import java.time.LocalDateTime;

import com.fivemeowtes.pcbuild.builds.domain.model.PurchaseRoute;

/** 구매 시연을 누른 기록 */
public interface PurchaseRepository {

	/** @param checkId 구매를 연 간섭 확인 기록 */
	void save(long buildId, long checkId, PurchaseRoute route, int partsTotal, LocalDateTime now);

}
