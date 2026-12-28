package com.fivemeowtes.pcbuild.parts.application.usecase;

import java.time.LocalDate;
import java.util.List;

/** 가격 흐름 (API 초안 3-8). */
public record PricesView(long partId, String trend, List<Point> points) {

	/** @param demo 매일 모으기 전 구간을 채운 시연용 값이면 true */
	public record Point(LocalDate date, int amount, boolean demo) {
	}

}
