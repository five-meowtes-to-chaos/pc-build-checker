package com.fivemeowtes.pcbuild.prices;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** 수집기가 남긴 파일 하나 (collector/collect.py의 batch-N.json). */
record PriceFile(LocalDate runDate, int batchNo, OffsetDateTime startedAt, OffsetDateTime finishedAt, int okCount,
		int failCount, String stopReason, List<Failure> failures, List<Item> prices) {

	record Failure(String pcode, String reason) {
	}

	/** @param unitPrice 상품 1개 최저가. 배송비는 뺀 값 */
	record Item(String pcode, LocalDate priceDate, int unitPrice, Integer mallCount, List<Offer> offers,
			OffsetDateTime collectedAt) {
	}

	/** @param shippingFee 0이면 무료, null이면 모름 */
	record Offer(String mallName, int unitPrice, Integer shippingFee) {
	}

}
