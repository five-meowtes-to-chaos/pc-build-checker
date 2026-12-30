package com.fivemeowtes.pcbuild.builds.application.service;

import java.util.Comparator;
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
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Shared;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Substitute;
import com.fivemeowtes.pcbuild.builds.application.usecase.CheckView;
import com.fivemeowtes.pcbuild.builds.application.usecase.OtherUse;
import com.fivemeowtes.pcbuild.builds.application.usecase.UpgradeView;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.ItemPrice;
import com.fivemeowtes.pcbuild.builds.domain.model.LastCheck;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.builds.domain.model.Upgrade;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.builds.domain.repository.ExplanationRepository;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 견적에 부품 이름, 가격, 구매 조건을 붙여 보여 줄 모양으로 만든다. */
@Component
class BuildViewAssembler {

	/** 가벼운 것부터. 순서로 어느 쪽이 더 나쁜지 비교한다 */
	private static final List<String> VERDICTS = List.of("PASS", "WARN", "FAIL");

	private final BuildRepository builds;

	private final PartPort parts;

	private final CheckPort checks;

	private final RecommendPort recommends;

	private final ExplanationRepository explanations;

	BuildViewAssembler(BuildRepository builds, PartPort parts, CheckPort checks, RecommendPort recommends,
			ExplanationRepository explanations) {
		this.builds = builds;
		this.parts = parts;
		this.checks = checks;
		this.recommends = recommends;
		this.explanations = explanations;
	}

	BuildView toView(Build build) {
		List<BuildItem> items = build.getItems();
		Map<Long, ListedPart> found = parts.findParts(build.partIds());
		String siblingCode = build.getSiblingBuildId() == null ? null
				: builds.findById(build.getSiblingBuildId()).map(Build::getCode).orElse(null);
		CheckPort.Judged judged = checks.judge(build, found);
		Optional<LastCheck> last = checks.findLast(build.getId());
		return new BuildView(build.getCode(), build.getName(), build.getRevision(), build.isReadOnly(),
				build.getVariant(), siblingCode, otherBrandOf(build, items, found), build.getConditions(), build.getBudget(),
				build.totalFrom(found),
				items.stream().map(item -> toItem(build, item, found, judged.verdict())).toList(), judged.verdict(), judged.issues(),
				performanceOf(build, items, found), ramUpgradeOf(build, items, found), upgradeOf(build, items, found),
				explanationOf(build),
				purchaseOf(build, last, judged.issues()), sharedOf(build, last));
	}

	/** 지금 번호의 설명이 이미 있으면 같이 준다. 없으면 화면이 6번을 따로 부른다 (API 초안 3-6) */
	private Object explanationOf(Build build) {
		return build.getId() == null ? null
				: explanations.find(build.getId(), build.getRevision()).map(ExplanationService::toView).orElse(null);
	}

	private static Shared sharedOf(Build build, Optional<LastCheck> last) {
		return build.isReadOnly() ? new Shared(build.getSharedAt().toLocalDate(), build.sharedTotal(), build.isChecked(last)) : null;
	}

	private static Optional<BuildItem> first(Kind kind, List<BuildItem> items) {
		return items.stream().filter(item -> item.kind() == kind).findFirst();
	}

	/** 추천한 견적이 아니거나 CPU, 그래픽카드 중 하나라도 고르지 않았으면 null */
	private Performance performanceOf(Build build, List<BuildItem> items, Map<Long, ListedPart> found) {
		RecommendPort.Picked picked = pickedOf(items, found);
		return build.getConditions() == null || picked == null ? null : recommends.findPerformance(build.getConditions(), picked);
	}

	Performance otherUseOf(Build build, OtherUse use) {
		return recommends.findOtherUse(use, pickedOf(build.getItems(), parts.findParts(build.partIds())));
	}

	/** CPU, 그래픽카드 중 하나라도 고르지 않았으면 null */
	private static RecommendPort.Picked pickedOf(List<BuildItem> items, Map<Long, ListedPart> found) {
		Optional<BuildItem> gpu = first(Kind.GPU, items);
		Optional<BuildItem> cpu = first(Kind.CPU, items);
		if (gpu.isEmpty() || cpu.isEmpty()) return null;
		ListedPart listed = found.get(gpu.get().partId());
		ListedPart listedCpu = found.get(cpu.get().partId());
		ItemPrice price = gpu.get().priceFrom(listed);
		return new RecommendPort.Picked(listed, price == null ? 0 : price.amount(),
				listedCpu == null ? cpu.get().customName() : listedCpu.name(),
				first(Kind.RAM, items).map(item -> totalGb(item, found.get(item.partId()))).orElse(null));
	}

	/** 목록에 없는 램은 사용자가 넣은 용량을 쓴다. 모르면 null */
	private static Integer totalGb(BuildItem ram, ListedPart part) {
		Map<String, Object> spec = part == null ? ram.customSpec() : part.spec();
		return spec != null && spec.get("totalGb") instanceof Number gb ? (Integer) (gb.intValue() * ram.quantity()) : null;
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

	/** 이유는 저장한 것을, 부품 이름과 가격은 지금 견적의 것을 쓴다 (API 초안 3-3). 업그레이드가 아니면 null */
	private UpgradeView upgradeOf(Build build, List<BuildItem> items, Map<Long, ListedPart> found) {
		Upgrade upgrade = build.getUpgrade();
		if (upgrade == null) {
			return null;
		}
		return new UpgradeView(items.stream().filter(BuildItem::owned).map(BuildItem::kind).distinct().toList(),
				upgrade.replace()
					.stream()
					.flatMap(part -> first(part.kind(), items).filter(item -> item.priceFrom(found.get(item.partId())) != null)
						.map(item -> toReplaced(build, part, item, found))
						.stream())
					.toList(),
				items.stream().filter(BuildItem::unknown).map(BuildItem::kind).toList(),
				upgrade.uncertain().stream().map(UpgradeView.Uncertain::of).toList());
	}

	/** 추천한 부품을 사용자가 바꿨으면 대체안은 옛것이라 비운다 */
	private UpgradeView.Replaced toReplaced(Build build, Upgrade.Replaced part, BuildItem item, Map<Long, ListedPart> found) {
		ListedPart now = found.get(item.partId());
		int paid = item.priceFrom(now).amount();
		List<Upgrade.Alternative> alternatives = item.partId() == part.partId() ? part.alternatives() : List.of();
		Map<Long, ListedPart> others = parts.findParts(alternatives.stream().map(Upgrade.Alternative::partId).toList());
		return new UpgradeView.Replaced(part.kind(), part.ownedName(), part.reason(), part.message(), now.partId(), now.name(), paid,
				alternatives.stream()
					.filter(other -> isOnSale(others.get(other.partId())))
					.map(other -> {
						ListedPart listed = others.get(other.partId());
						int amount = listed.price().amount();
						return new UpgradeView.Alternative(listed.partId(), listed.name(), amount, amount - paid,
								checks.verdictReplacing(build, found, item, listed), other.message());
					})
					.toList());
	}

	private static boolean isOnSale(ListedPart part) {
		return part != null && part.sellable() && part.price() != null && !part.price().soldOut();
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
		return new OtherBrand(brand, other.getCode(), other.totalFrom(found), performance == null ? null : performance.level(),
				other.isChanged());
	}

	/** 그래픽카드를 비웠거나 목록에 없는 것이면 null */
	private static String brandOf(List<BuildItem> items, Map<Long, ListedPart> found) {
		return first(Kind.GPU, items).map(item -> found.get(item.partId())).map(gpu -> (String) gpu.spec().get("brand")).orElse(null);
	}

	private Map<String, Object> toItem(Build build, BuildItem item, Map<Long, ListedPart> found, String verdict) {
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
		ItemPrice price = item.priceFrom(part);
		body.put("price", price);
		if (price != null && price.soldOut()) {
			body.put("substitute", substituteOf(build, item, found, verdict));
		}
		return body;
	}

	/** 같은 종류에서 견적 판정이 나빠지지 않는 가장 싼 부품. 그래픽카드는 같은 칩셋에서만 찾는다 (05 P22). 없으면 null */
	private Substitute substituteOf(Build build, BuildItem item, Map<Long, ListedPart> found, String verdict) {
		ListedPart part = found.get(item.partId());
		int paid = item.priceFrom(part).amount();
		return parts.findOnSale(item.kind())
			.stream()
			.filter(other -> item.kind() != Kind.GPU || Objects.equals(other.spec().get("chipset"), part.spec().get("chipset")))
			.sorted(Comparator.comparing(other -> other.price().amount()))
			.map(other -> {
				int amount = item.replacedBy(other).priceFrom(other).amount();
				return new Substitute(other.partId(), other.name(), amount, amount - paid, checks.verdictReplacing(build, found, item, other));
			})
			.filter(other -> VERDICTS.indexOf(other.verdictAfter()) <= Math.max(0, VERDICTS.indexOf(verdict)))
			.findFirst()
			.orElse(null);
	}

	private Purchase purchaseOf(Build build, Optional<LastCheck> last, List<CheckView.Issue> issues) {
		String reason = build.purchaseClosedReason(last);
		// 부품을 몰라 확인하지 못한 항목은 구매 직전에 한 번 더 보여 준다 (05 P9)
		List<String> unchecked = issues.stream()
			.filter(issue -> issue.check().equals("DATA_MISSING"))
			.map(CheckView.Issue::message)
			.distinct()
			.toList();
		return new Purchase(reason == null, reason, build.missingKinds(), unchecked);
	}

}
