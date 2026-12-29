package com.fivemeowtes.pcbuild.parts.domain.repository;

import java.util.Collection;
import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.parts.domain.model.Part;
import com.fivemeowtes.pcbuild.parts.domain.model.PartMalls;
import com.fivemeowtes.pcbuild.parts.domain.model.PricePoint;

public interface PartRepository {

	/** 싼 것부터. 가진 부품용은 가격이 없어서 맨 뒤에 온다. */
	List<Part> findAll(Kind kind, String chipset, boolean includeOwned);

	List<Part> findByIds(Collection<Long> ids);

	/** 파는 곳. 없는 번호는 빠진다. */
	List<PartMalls> findMalls(Collection<Long> ids);

	/** 최근 days일 동안 받은 가격. 품절이던 날은 가격이 없어서 빠진다. */
	List<PricePoint> findPrices(long partId, int days);

}
