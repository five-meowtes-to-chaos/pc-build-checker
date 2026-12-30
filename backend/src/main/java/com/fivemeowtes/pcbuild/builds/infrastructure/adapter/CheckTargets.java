package com.fivemeowtes.pcbuild.builds.infrastructure.adapter;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.ItemPrice;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.check.application.usecase.CheckTarget;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 견적의 부품을 간섭 확인에 넘길 모양으로 바꾼다. */
final class CheckTargets {

	private CheckTargets() {
	}

	static CheckTarget of(Build build, Map<Long, ListedPart> found) {
		return of(build, build.getItems(), found);
	}

	/** 용도는 그대로 두고 부품만 이것으로 바꿔 본 견적 */
	static CheckTarget of(Build build, List<BuildItem> items, Map<Long, ListedPart> found) {
		Object purpose = build.getConditions() == null ? null : build.getConditions().get("purpose");
		return new CheckTarget((String) purpose, items.stream().map(item -> chosen(item, found.get(item.partId()))).toList());
	}

	/** 목록에서 하나 고른 부품 */
	static CheckTarget.Part listed(ListedPart part) {
		return new CheckTarget.Part(part.partId(), part.name(), part.kind(), !part.sellable(),
				part.price() == null ? 0 : part.price().amount(), 1, part.spec(), isOldGpu(part));
	}

	private static CheckTarget.Part chosen(BuildItem item, ListedPart part) {
		ItemPrice price = item.priceFrom(part);
		Map<String, Object> spec = part == null ? item.customSpec() : part.spec();
		return new CheckTarget.Part(item.partId(), part == null ? item.customName() : part.name(), item.kind(), item.owned(),
				price == null ? 0 : price.amount(), item.quantity(), item.unknown() ? null : spec,
				item.assumed() || part != null && isOldGpu(part));
	}

	/** 구형 그래픽카드(칩셋 등급이 없음)의 길이는 그 칩셋에서 가장 긴 제품의 값이라, 제품을 모르는 것과 같게 본다 */
	private static boolean isOldGpu(ListedPart part) {
		return part.kind() == Kind.GPU && part.spec().get("tier") == null;
	}

}
