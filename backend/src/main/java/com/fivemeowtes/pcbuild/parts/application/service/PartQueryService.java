package com.fivemeowtes.pcbuild.parts.application.service;

import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Service;

import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartMallsView;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartQueryUseCase;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartView;
import com.fivemeowtes.pcbuild.parts.application.usecase.PricesView;
import com.fivemeowtes.pcbuild.parts.domain.model.Part;
import com.fivemeowtes.pcbuild.parts.domain.model.Trend;
import com.fivemeowtes.pcbuild.parts.domain.repository.PartRepository;

@Service
class PartQueryService implements PartQueryUseCase {

	private final PartRepository parts;

	PartQueryService(PartRepository parts) {
		this.parts = parts;
	}

	@Override
	public List<PartView> findParts(Kind kind, String chipset, boolean includeOwned) {
		return parts.findAll(kind, chipset, includeOwned).stream().map(PartView::of).toList();
	}

	@Override
	public List<PartView> findPartsByIds(Collection<Long> ids) {
		return parts.findByIds(ids).stream().map(PartView::of).toList();
	}

	@Override
	public List<PartMallsView> findMalls(Collection<Long> ids) {
		return parts.findMalls(ids).stream().map(PartMallsView::of).toList();
	}

	@Override
	public PricesView findPrices(long partId, int days) {
		if (days < 1 || days > 366) {
			throw DomainException.badInput("days는 1부터 366까지 넣을 수 있어요");
		}
		Part part = parts.findByIds(List.of(partId)).stream().findFirst()
			.orElseThrow(() -> DomainException.notFound("없는 부품이에요"));
		Trend trend = part.price() == null ? Trend.NORMAL : part.price().trend();
		return new PricesView(partId, trend.name(), parts.findPrices(partId, days).stream()
			.map(point -> new PricesView.Point(point.date(), point.amount(), point.demo()))
			.toList());
	}

}
