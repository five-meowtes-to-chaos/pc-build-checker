package com.fivemeowtes.pcbuild.builds.application.command;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 부품 바꾸기. 한 종류를 통째로 바꾼다.
 *
 * @param items 빈 목록이면 비운다. 받은 그대로라 null일 수 있고, 견적을 고칠 수 있는지 본 뒤에 확인한다
 */
public record ReplaceItemsCommand(String code, Kind kind, List<Item> items) {

	/** partId, customName, unknown 중 하나만 넣는다. */
	public record Item(Long partId, Integer quantity, boolean owned, boolean assumed, boolean unknown, String customName,
			Map<String, Object> customSpec) {
	}

}
