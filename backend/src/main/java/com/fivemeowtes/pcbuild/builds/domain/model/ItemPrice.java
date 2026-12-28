package com.fivemeowtes.pcbuild.builds.domain.model;

import java.time.LocalDate;

/** 견적에 담긴 부품의 가격 (API 초안 3-3). 칸의 뜻은 부품 쪽 가격과 같다. */
public record ItemPrice(int amount, LocalDate date, boolean stale, String trend, boolean soldOut) {

	ItemPrice times(int quantity) {
		return new ItemPrice(amount * quantity, date, stale, trend, soldOut);
	}

}
