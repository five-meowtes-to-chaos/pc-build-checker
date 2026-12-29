package com.fivemeowtes.pcbuild.parts.application.usecase;

import java.util.Collection;
import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 부품과 가격을 읽는 문. 다른 컨텍스트도 부품은 여기로만 읽는다. */
public interface PartQueryUseCase {

	/** 싼 것부터 준다. */
	List<PartView> findParts(Kind kind, String chipset, boolean includeOwned);

	/** 없는 번호는 빼고 준다. */
	List<PartView> findPartsByIds(Collection<Long> ids);

	/** 파는 곳을 싼 것부터 준다. 없는 번호는 빼고 준다. */
	List<PartMallsView> findMalls(Collection<Long> ids);

	PricesView findPrices(long partId, int days);

}
