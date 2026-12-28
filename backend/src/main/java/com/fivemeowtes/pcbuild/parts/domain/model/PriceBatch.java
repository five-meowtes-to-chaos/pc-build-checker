package com.fivemeowtes.pcbuild.parts.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Collectors;

/** 한 번에 모은 가격 묶음. 수집기가 남긴 파일(collector/collect.py의 batch-N.json)과 모양이 같다. */
public record PriceBatch(LocalDate runDate, int batchNo, OffsetDateTime startedAt, OffsetDateTime finishedAt, int okCount,
		int failCount, String stopReason, List<Failure> failures, List<Item> prices) {

	public record Failure(String pcode, String reason) {
	}

	/** 수집 기록에 남길 실패 내용. 모두 받았으면 null */
	public String failNote() {
		String reasons = failures.stream().map(f -> f.pcode() + ": " + f.reason()).collect(Collectors.joining("\n"));
		String note = stopReason == null ? reasons : "멈춤: " + stopReason + "\n" + reasons;
		return note.isBlank() ? null : note;
	}

	/** @param unitPrice 상품 1개 최저가. 배송비는 뺀 값 */
	public record Item(String pcode, LocalDate priceDate, int unitPrice, Integer mallCount, List<Offer> offers,
			OffsetDateTime collectedAt) {

		/** 0원 이하는 잘못 읽은 값이라 저장하지 않는다. */
		public boolean isValid() {
			return unitPrice > 0;
		}

	}

	/** @param shippingFee 0이면 무료, null이면 모름 */
	public record Offer(String mallName, int unitPrice, Integer shippingFee) {
	}

}
