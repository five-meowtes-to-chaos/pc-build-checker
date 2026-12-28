package com.fivemeowtes.pcbuild.parts.domain.model;

import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 부품 하나.
 *
 * @param sellable 새로 살 수 있는 부품인지. 가진 부품용이거나 단종이면 false
 * @param price    한 세트 가격(낱개 램은 개수만큼 곱한 값). 받은 적이 없으면 null
 * @param spec     종류별 규격. 키는 DB 칸 이름의 낙타 표기이고, 모르는 값은 null
 */
public record Part(long id, Kind kind, String name, boolean sellable, Price price, Map<String, Object> spec) {
}
