package com.fivemeowtes.pcbuild.recommend.infrastructure.adapter;

import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartQueryUseCase;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartView;
import com.fivemeowtes.pcbuild.recommend.application.port.PartPort;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;

/** 부품 컨텍스트의 말을 추천의 말로 바꾼다. */
@Component
class ShopAdapter implements PartPort {

	private final PartQueryUseCase parts;

	ShopAdapter(PartQueryUseCase parts) {
		this.parts = parts;
	}

	@Override
	public List<Item> findSellable(Kind kind) {
		return parts.findParts(kind, null, false)
			.stream()
			.filter(part -> !part.price().soldOut() && !part.spec().isEmpty())
			.map(ShopAdapter::toItem)
			.toList();
	}

	@Override
	public List<Item> findByIds(Collection<Long> partIds) {
		return parts.findPartsByIds(partIds).stream().map(ShopAdapter::toItem).toList();
	}

	private static Item toItem(PartView part) {
		return new Item(part.partId(), part.kind(), part.name(), part.price() == null ? 0 : part.price().amount(), part.spec());
	}

}
