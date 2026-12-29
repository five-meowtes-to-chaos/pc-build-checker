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
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Purchase;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Shared;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Substitute;
import com.fivemeowtes.pcbuild.builds.application.usecase.CheckView;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.ItemPrice;
import com.fivemeowtes.pcbuild.builds.domain.model.LastCheck;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 견적에 부품 이름, 가격, 구매 조건을 붙여 보여 줄 모양으로 만든다. */
@Component
class BuildViewAssembler {

	/** 가벼운 것부터. 순서로 어느 쪽이 더 나쁜지 비교한다 */
	private static final List<String> VERDICTS = List.of("PASS", "WARN", "FAIL");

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
		Map<Long, ListedPart> found = parts.findParts(build.partIds());
		String siblingCode = build.getSiblingBuildId() == null ? null
				: builds.findById(build.getSiblingBuildId()).map(Build::getCode).orElse(null);
		CheckPort.Judged judged = checks.judge(build, found);
		Optional<LastCheck> last = checks.findLast(build.getId());
		return new BuildView(build.getCode(), build.getName(), build.getRevision(), build.isReadOnly(),
				build.getVariant(), siblingCode, null, build.getConditions(), build.getBudget(), build.totalFrom(found),
				items.stream().map(item -> toItem(build, item, found, judged.verdict())).toList(), judged.verdict(), judged.issues(), null, null, null,
				purchaseOf(build, last, judged.issues()), sharedOf(build, last));
	}

	private static Shared sharedOf(Build build, Optional<LastCheck> last) {
		return build.isReadOnly() ? new Shared(build.getSharedAt().toLocalDate(), build.sharedTotal(), build.isChecked(last)) : null;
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
