package com.fivemeowtes.pcbuild.builds.infrastructure.adapter;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.builds.application.port.PartPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.PurchaseView;
import com.fivemeowtes.pcbuild.builds.domain.model.ItemPrice;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartMallsView;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartQueryUseCase;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartView;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartView.PriceView;

/** 부품 컨텍스트의 말을 견적의 말로 바꾼다. */
@Component
class PartAdapter implements PartPort {

	private final PartQueryUseCase parts;

	PartAdapter(PartQueryUseCase parts) {
		this.parts = parts;
	}

	@Override
	public Map<Long, ListedPart> findParts(Collection<Long> partIds) {
		return parts.findPartsByIds(partIds).stream().collect(Collectors.toMap(PartView::partId, PartAdapter::toListed));
	}

	@Override
	public List<ListedPart> findOnSale(Kind kind) {
		return parts.findParts(kind, null, false).stream().filter(part -> !part.price().soldOut()).map(PartAdapter::toListed).toList();
	}

	@Override
	public Map<Long, PurchaseView.Mall> findMalls(Collection<Long> partIds) {
		return parts.findMalls(partIds).stream().collect(Collectors.toMap(PartMallsView::partId, PartAdapter::toMall));
	}

	private static PurchaseView.Mall toMall(PartMallsView malls) {
		return new PurchaseView.Mall(malls.partId(), malls.productUrl(), malls.offers()
			.stream()
			.map(offer -> new PurchaseView.Offer(offer.mallName(), offer.amount(), offer.shippingFee()))
			.toList());
	}

	private static ListedPart toListed(PartView part) {
		PriceView price = part.price();
		return new ListedPart(part.partId(), part.kind(), part.name(), part.sellable(), price == null ? null
				: new ItemPrice(price.amount(), price.date(), price.stale(), price.trend(), price.soldOut()), part.spec());
	}

}
