package com.fivemeowtes.pcbuild.builds;

import java.util.List;
import java.util.Map;

/** 부품 바꾸기로 받는 값 (API 초안 3-4). */
record ItemsRequest(List<Item> items) {

	record Item(Long partId, Integer quantity, Boolean owned, Boolean assumed, Boolean unknown, String customName,
			Map<String, Object> customSpec) {
	}

}
