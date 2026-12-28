package com.fivemeowtes.pcbuild.builds.application.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.builds.application.port.CheckPort;
import com.fivemeowtes.pcbuild.builds.application.port.PartPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Purchase;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.ItemPrice;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 견적에 부품 이름, 가격, 구매 조건을 붙여 보여 줄 모양으로 만든다. */
@Component
class BuildViewAssembler {

	private final BuildRepository builds;

	private final PartPort parts;

	private final CheckPort checks;

	BuildViewAssembler(BuildRepository builds, PartPort parts, CheckPort checks) {
		this.builds = builds;
		this.parts = parts;
		this.checks = checks;
	}

	BuildView toView(Build build) {
		List<BuildItem> items = build.getItems();
		Map<Long, ListedPart> found = parts
			.findParts(items.stream().map(BuildItem::partId).filter(Objects::nonNull).distinct().toList());
		int total = items.stream().map(item -> item.priceFrom(found.get(item.partId()))).filter(Objects::nonNull).mapToInt(ItemPrice::amount).sum();
		String siblingCode = build.getSiblingBuildId() == null ? null
				: builds.findById(build.getSiblingBuildId()).map(Build::getCode).orElse(null);
		// 판정 규칙(#30, #31)은 간섭 확인 API(#42)에서 합쳐 여기에 잇는다. 그 전에 PASS로 답하면 확인한 것처럼 보여서 null로 둔다
		return new BuildView(build.getCode(), build.getName(), build.getRevision(), build.isReadOnly(),
				build.getVariant(), siblingCode, null, build.getConditions(), build.getBudget(), total,
				items.stream().map(item -> toItem(item, found)).toList(), null, List.of(), null, null, null,
				purchaseOf(build), null);
	}

	private static Map<String, Object> toItem(BuildItem item, Map<Long, ListedPart> found) {
		ListedPart part = found.get(item.partId());
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("kind", item.kind());
		body.put("partId", item.partId());
		body.put("name", part == null ? null : part.name());
		if (item.customName() != null) {
			body.put("customName", item.customName());
			body.put("customSpec", item.customSpec());
		}
		if (item.unknown()) {
			body.put("unknown", true);
		}
		if (item.kind() == Kind.COOLER) {
			Map<String, Object> spec = part != null ? part.spec() : item.customSpec();
			body.put("coolerType", spec == null ? null : spec.get("coolerType"));
		}
		body.put("quantity", item.quantity());
		body.put("owned", item.owned());
		body.put("assumed", item.assumed());
		body.put("price", item.priceFrom(part));
		return body;
	}

	private Purchase purchaseOf(Build build) {
		String reason = build.purchaseClosedReason(checks.findLast(build.getId()));
		// unchecked(몰라서 확인하지 못한 항목)는 판정 규칙을 이은 뒤 채운다 (#43)
		return new Purchase(reason == null, reason, build.missingKinds(), List.of());
	}

}
