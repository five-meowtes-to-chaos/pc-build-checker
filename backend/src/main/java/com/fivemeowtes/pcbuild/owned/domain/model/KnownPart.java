package com.fivemeowtes.pcbuild.owned.domain.model;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 맞추기에 쓰는 목록의 부품 하나 (판매 목록과 가진 부품용 목록).
 *
 * @param sellable 판매 목록이면 true, 가진 부품용이면 false
 * @param socket   CPU만
 * @param chipset  그래픽카드만. 판매 칩셋은 "RTX 5060 Ti 16GB"처럼 메모리까지 붙은 이름일 수 있다
 * @param lengthMm 그래픽카드만. 모르면 null
 */
public record KnownPart(long partId, Kind kind, String name, boolean sellable, String socket, String chipset,
		Double lengthMm) {
}
