package com.fivemeowtes.pcbuild.builds.domain.model;

import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 견적이 부품 목록에서 알아야 하는 것.
 *
 * @param sellable 새로 살 수 있는 부품인지
 * @param price    받은 적이 없으면 null
 */
public record ListedPart(long partId, Kind kind, String name, boolean sellable, ItemPrice price, Map<String, Object> spec) {
}
