package com.fivemeowtes.pcbuild.builds.application.usecase;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 구매 시연 응답 (API 초안 3-10). 실제 주문이나 결제는 없다.
 *
 * @param fee   쇼핑몰이나 조립 업체가 내는 연결 수수료. 부품 총액에 더하지 않는다
 * @param malls PARTS일 때만
 * @param check 조립 업체에 넘긴 간섭 확인 결과. ASSEMBLY일 때만
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PurchaseView(String route, int partsTotal, int fee, String feeBasis, List<Mall> malls, CheckView check) {

	/**
	 * @param productUrl 품절이면 null (05 P20)
	 * @param offers     싼 것부터. 품절이면 빈 목록
	 */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Mall(long partId, String productUrl, List<Offer> offers) {
	}

	/** @param shippingFee 0이면 무료, 모르면 null */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Offer(String mallName, int amount, Integer shippingFee) {
	}

}
