package com.fivemeowtes.pcbuild.check.domain.model;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 견적에 들어간 부품 하나.
 *
 * @param owned 쓰던 부품인가. 쓰던 부품은 총액에 넣지 않는다
 * @param price 오늘 가격(원)
 * @param spec 사용자가 "모름"을 고른 부품이면 null
 */
public record Part(Long id, String name, Kind kind, boolean owned, int price, Spec spec) {
}
