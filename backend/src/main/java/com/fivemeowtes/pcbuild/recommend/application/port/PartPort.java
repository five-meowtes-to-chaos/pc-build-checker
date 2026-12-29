package com.fivemeowtes.pcbuild.recommend.application.port;

import java.util.Collection;
import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;

/** 추천이 부품에 묻는 것 */
public interface PartPort {

	/** 오늘 새로 살 수 있는 부품. 품절이거나 규격이 없으면 빠진다. */
	List<Item> findSellable(Kind kind);

	/** 팔지 않는 부품도 준다. 가격은 뜻이 없고, 없는 번호는 빠진다. */
	List<Item> findByIds(Collection<Long> partIds);

}
