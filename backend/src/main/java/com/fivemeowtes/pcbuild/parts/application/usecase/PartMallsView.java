package com.fivemeowtes.pcbuild.parts.application.usecase;

import java.util.List;

import com.fivemeowtes.pcbuild.parts.domain.model.PartMalls;

/**
 * 밖에 보여 주는 파는 곳. 칸의 뜻은 {@link PartMalls}에 있다.
 *
 * @param productUrl 다나와 상품 주소. 상품번호가 없으면 null
 */
public record PartMallsView(long partId, String productUrl, List<Offer> offers) {

	public record Offer(String mallName, int amount, Integer shippingFee) {
	}

	public static PartMallsView of(PartMalls malls) {
		return new PartMallsView(malls.partId(),
				malls.pcode() == null ? null : "https://prod.danawa.com/info/?pcode=" + malls.pcode(),
				malls.offers().stream().map(offer -> new Offer(offer.mallName(), offer.amount(), offer.shippingFee())).toList());
	}

}
