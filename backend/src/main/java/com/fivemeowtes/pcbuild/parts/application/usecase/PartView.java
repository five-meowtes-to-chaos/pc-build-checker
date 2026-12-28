package com.fivemeowtes.pcbuild.parts.application.usecase;

import java.time.LocalDate;
import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.parts.domain.model.Part;
import com.fivemeowtes.pcbuild.parts.domain.model.Price;

/** 밖에 보여 주는 부품. 칸의 뜻은 {@link Part}와 {@link Price}에 있다. */
public record PartView(long partId, Kind kind, String name, boolean sellable, PriceView price, Map<String, Object> spec) {

	public record PriceView(int amount, LocalDate date, boolean stale, String trend, boolean soldOut) {
	}

	public static PartView of(Part part) {
		Price price = part.price();
		return new PartView(part.id(), part.kind(), part.name(), part.sellable(), price == null ? null
				: new PriceView(price.amount(), price.date(), price.stale(), price.trend().name(), price.soldOut()), part.spec());
	}

}
