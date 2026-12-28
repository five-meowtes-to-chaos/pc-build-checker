package com.fivemeowtes.pcbuild.parts;

import java.time.LocalDate;

/** 하루 가격. 매일 모으기 전 구간을 채운 시연용 값이면 demo가 true다. */
record PricePoint(LocalDate date, int amount, boolean demo) {
}
