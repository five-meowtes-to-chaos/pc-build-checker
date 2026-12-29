package com.fivemeowtes.pcbuild.builds.application.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.builds.application.port.CheckPort;
import com.fivemeowtes.pcbuild.builds.application.port.PartPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Purchase;
import com.fivemeowtes.pcbuild.builds.application.usecase.CheckView;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.builds.domain.repository.ExplanationRepository;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 견적에 부품 이름, 가격, 구매 조건을 붙여 보여 줄 모양으로 만든다. */
@Component
class BuildViewAssembler {

	private final BuildRepository builds;

	private final PartPort parts;

	private final CheckPort checks;

	private final ExplanationRepository explanations;

	BuildViewAssembler(BuildRepository builds, PartPort parts, CheckPort checks, ExplanationRepository explanations) {
		this.builds = builds;
		this.parts = parts;
		this.checks = checks;
		this.explanations = explanations;
	}

	BuildView toView(Build build) {
		List<BuildItem> items = build.getItems();
		Map<Long, ListedPart> found = parts.findParts(build.partIds());
		String siblingCode = build.getSiblingBuildId() == null ? null
				: builds.findById(build.getSiblingBuildId()).map(Build::getCode).orElse(null);
		CheckPort.Judged judged = checks.judge(build, found);
		return new BuildView(build.getCode(), build.getName(), build.getRevision(), build.isReadOnly(),
				build.getVariant(), siblingCode, null, build.getConditions(), build.getBudget(), build.totalFrom(found),
				items.stream().map(item -> toItem(item, found)).toList(), judged.verdict(), judged.issues(), null, null, explanationOf(build),
				purchaseOf(build, judged.issues()), null);
	}

	/** 지금 번호의 설명이 이미 있으면 같이 준다. 없으면 화면이 6번을 따로 부른다 (API 초안 3-6) */
	private Object explanationOf(Build build) {
		return build.getId() == null ? null
				: explanations.find(build.getId(), build.getRevision()).map(ExplanationService::toView).orElse(null);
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

	private Purchase purchaseOf(Build build, List<CheckView.Issue> issues) {
		String reason = build.purchaseClosedReason(checks.findLast(build.getId()));
		// 부품을 몰라 확인하지 못한 항목은 구매 직전에 한 번 더 보여 준다 (05 P9)
		List<String> unchecked = issues.stream()
			.filter(issue -> issue.check().equals("DATA_MISSING"))
			.map(CheckView.Issue::message)
			.distinct()
			.toList();
		return new Purchase(reason == null, reason, build.missingKinds(), unchecked);
	}

}
