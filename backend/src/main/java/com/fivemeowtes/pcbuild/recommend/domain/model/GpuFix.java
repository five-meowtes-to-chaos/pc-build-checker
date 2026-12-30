package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;

/**
 * 예상 성능을 올리는 그래픽카드. 금액은 이 중 가장 싼 제품으로 붙인다.
 *
 * @param chipsets 바꾸면 예상 성능이 오르는 칩셋
 */
public record GpuFix(String message, List<String> chipsets) {
}
