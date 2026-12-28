package com.fivemeowtes.pcbuild.builds.presentation.request;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.builds.application.command.ReplaceItemsCommand;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 부품 바꾸기로 받는 값 (API 초안 3-4). */
public record ItemsRequest(List<Item> items) {

	public record Item(Long partId, Integer quantity, Boolean owned, Boolean assumed, Boolean unknown, String customName,
			Map<String, Object> customSpec) {

		private ReplaceItemsCommand.Item toCommand() {
			return new ReplaceItemsCommand.Item(partId, quantity, Boolean.TRUE.equals(owned), Boolean.TRUE.equals(assumed),
					Boolean.TRUE.equals(unknown), customName, customSpec);
		}
	}

	public ReplaceItemsCommand toCommand(String code, Kind kind) {
		return new ReplaceItemsCommand(code, kind,
				items == null ? null : items.stream().map(item -> item == null ? null : item.toCommand()).toList());
	}

}
