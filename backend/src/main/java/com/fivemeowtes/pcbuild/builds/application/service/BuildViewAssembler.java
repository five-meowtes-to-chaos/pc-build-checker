package com.fivemeowtes.pcbuild.builds.application.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.builds.application.port.CheckPort;
import com.fivemeowtes.pcbuild.builds.application.port.PartPort;
import com.fivemeowtes.pcbuild.builds.application.port.RecommendPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.OtherBrand;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Performance;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Purchase;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.RamUpgrade;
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

	private final RecommendPort recommends;

	BuildViewAssembler(BuildRepository builds, PartPort parts, CheckPort checks, RecommendPort recommends) {
		this.builds = builds;
		this.parts = parts;
		this.checks = checks;
		this.recommends = recommends;
	}

	BuildView toView(Build build) {
		List<BuildItem> items = build.getItems();
		Map<Long, ListedPart> found = parts.findParts(build.partIds());
		String siblingCode = build.getSiblingBuildId() == null ? null
				: builds.findById(build.getSiblingBuildId()).map(Build::getCode).orElse(null);
		CheckPort.Judged judged = checks.judge(build, found);
		return new BuildView(build.getCode(), build.getName(), build.getRevision(), build.isReadOnly(),
				build.getVariant(), siblingCode, otherBrandOf(build, items, found), build.getConditions(), build.getBudget(),
				totalOf(items, found),
				items.stream().map(item -> toItem(item, found)).toList(), judged.verdict(), judged.issues(),
				performanceOf(build, items, found), ramUpgradeOf(build, items, found), null, null, purchaseOf(build), null);
	}

	private static int totalOf(List<BuildItem> items, Map<Long, ListedPart> found) {
		return items.stream().map(item -> item.priceFrom(found.get(item.partId()))).filter(Objects::nonNull).mapToInt(ItemPrice::amount).sum();
	}

	private static Optional<BuildItem> first(Kind kind, List<BuildItem> items) {
		return items.stream().filter(item -> item.kind() == kind).findFirst();
	}

	/** 추천한 견적이 아니거나 CPU, 그래픽카드 중 하나라도 고르지 않았으면 null */
	private Performance performanceOf(Build build, List<BuildItem> items, Map<Long, ListedPart> found) {
		Optional<BuildItem> gpu = first(Kind.GPU, items);
		Optional<BuildItem> cpu = first(Kind.CPU, items);
		return build.getConditions() == null || gpu.isEmpty() || cpu.isEmpty() ? null : recommends
			.findPerformance(build.getConditions(), found.get(gpu.get().partId()), found.get(cpu.get().partId()));
	}

	/** 가진 램이거나 그래픽카드, 램 중 하나라도 목록에 없으면 null */
	private RamUpgrade ramUpgradeOf(Build build, List<BuildItem> items, Map<Long, ListedPart> found) {
		ListedPart gpu = first(Kind.GPU, items).map(item -> found.get(item.partId())).orElse(null);
		ListedPart ram = first(Kind.RAM, items).filter(item -> !item.owned() && item.quantity() == 1)
			.map(item -> found.get(item.partId()))
			.orElse(null);
		return build.getConditions() == null || gpu == null || ram == null || ram.price() == null ? null
				: recommends.findRamUpgrade(build.getConditions(), gpu, ram,
						first(Kind.COOLER, items).map(item -> found.get(item.partId())).orElse(null));
	}

	/** 그쪽 그래픽카드의 브랜드를 모르거나 이 견적과 같아졌으면 null */
	private OtherBrand otherBrandOf(Build build, List<BuildItem> myItems, Map<Long, ListedPart> myParts) {
		if (!build.isComparable()) {
			return null;
		}
		Build other = builds.findById(build.getOtherBrandBuildId()).orElseThrow();
		List<BuildItem> items = other.getItems();
		Map<Long, ListedPart> found = parts.findParts(other.partIds());
		String brand = brandOf(items, found);
		if (brand == null || brand.equals(brandOf(myItems, myParts))) {
			return null;
		}
		Performance performance = performanceOf(other, items, found);
		return new OtherBrand(brand, other.getCode(), totalOf(items, found), performance == null ? null : performance.level(),
				other.isChanged());
	}

	/** 그래픽카드를 비웠거나 목록에 없는 것이면 null */
	private static String brandOf(List<BuildItem> items, Map<Long, ListedPart> found) {
		return first(Kind.GPU, items).map(item -> found.get(item.partId())).map(gpu -> (String) gpu.spec().get("brand")).orElse(null);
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
		// unchecked(몰라서 확인하지 못한 항목)는 구매 API에서 채운다 (#43)
		return new Purchase(reason == null, reason, build.missingKinds(), List.of());
	}

}
