package com.fivemeowtes.pcbuild.parts.domain.repository;

import java.util.Optional;

import com.fivemeowtes.pcbuild.parts.domain.model.PriceBatch;

public interface PriceRepository {

	/** 다나와 상품번호로 부품을 찾는다. */
	Optional<Long> findPartId(String pcode);

	void saveRun(PriceBatch batch);

	/** 같은 날 시연용 값이 있으면 진짜 가격으로 바꾼다. */
	void savePrice(long partId, PriceBatch.Item item);

	/** 쇼핑몰별 가격은 가장 최근 것만 둔다. */
	void saveOffers(long partId, PriceBatch.Item item);

}
