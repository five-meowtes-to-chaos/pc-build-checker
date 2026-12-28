package com.fivemeowtes.pcbuild.parts;

import java.time.LocalDate;

/**
 * 부품 가격 (API 초안 3-3).
 *
 * @param amount  마지막으로 받은 가격. 품절이어도 남긴다
 * @param date    그 가격을 받은 날 (한국 날짜)
 * @param stale   오늘 받은 가격이 아니면 true. 화면에 날짜를 보여 준다 (05 P15)
 * @param trend   LOW 싼 편, NORMAL 보통, HIGH 비싼 편. 가격 흐름(#37)을 만들 때까지는 NORMAL
 * @param soldOut 품절
 */
public record Price(int amount, LocalDate date, boolean stale, String trend, boolean soldOut) {

	public Price times(int quantity) {
		return new Price(amount * quantity, date, stale, trend, soldOut);
	}

}
