package com.fivemeowtes.pcbuild.builds.application.port;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.builds.application.usecase.PurchaseView;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 견적이 부품에 묻는 것 */
public interface PartPort {

	/** 부품 번호로 찾는다. 없는 번호는 빠진다. */
	Map<Long, ListedPart> findParts(Collection<Long> partIds);

	/** 오늘 살 수 있는 부품. 품절은 뺀다. */
	List<ListedPart> findOnSale(Kind kind);

	/** 부품 하나를 파는 곳. 부품 번호로 찾는다. */
	Map<Long, PurchaseView.Mall> findMalls(Collection<Long> partIds);

}
