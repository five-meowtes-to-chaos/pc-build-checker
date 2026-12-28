package com.fivemeowtes.pcbuild.parts.domain.model;

import java.util.List;

/**
 * 부품 하나를 파는 곳.
 *
 * @param pcode  다나와 상품번호. 없으면 null
 * @param offers 싼 것부터
 */
public record PartMalls(long partId, String pcode, List<Offer> offers) {

	/**
	 * @param amount      한 세트 가격(낱개 램은 개수만큼 곱한 값)
	 * @param shippingFee 0이면 무료, null이면 모름
	 */
	public record Offer(String mallName, int amount, Integer shippingFee) {
	}

}
