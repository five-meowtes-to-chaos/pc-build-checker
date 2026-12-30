package com.fivemeowtes.pcbuild.builds.presentation;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fivemeowtes.pcbuild.builds.application.usecase.BuildCommandUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildQueryUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.application.usecase.CheckView;
import com.fivemeowtes.pcbuild.builds.application.usecase.ExplanationUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.ExplanationView;
import com.fivemeowtes.pcbuild.builds.application.usecase.OtherUse;
import com.fivemeowtes.pcbuild.builds.application.usecase.PurchaseUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.PurchaseView;
import com.fivemeowtes.pcbuild.builds.presentation.request.ItemsRequest;
import com.fivemeowtes.pcbuild.builds.presentation.request.PurchaseRequest;
import com.fivemeowtes.pcbuild.common.domain.Kind;

@RestController
@RequestMapping("/api/builds")
class BuildController {

	private final BuildCommandUseCase commands;

	private final BuildQueryUseCase queries;

	private final PurchaseUseCase purchases;

	private final ExplanationUseCase explanations;

	BuildController(BuildCommandUseCase commands, BuildQueryUseCase queries, PurchaseUseCase purchases,
			ExplanationUseCase explanations) {
		this.commands = commands;
		this.queries = queries;
		this.purchases = purchases;
		this.explanations = explanations;
	}

	/** 직접 고르기용 빈 견적 */
	@PostMapping
	BuildView create() {
		return commands.create();
	}

	@GetMapping("/{code}")
	BuildView get(@PathVariable String code) {
		return queries.findBuild(code);
	}

	/** 직접 고르기의 3D가 쓰는 크기. 간섭 확인과 달리 기록을 남기지 않는다 */
	@GetMapping("/{code}/dimensions")
	Map<Kind, Map<String, Object>> dimensions(@PathVariable String code) {
		return queries.findDimensions(code);
	}

	/** 다른 용도 확인 (API 초안 3-7) */
	@GetMapping("/{code}/performance")
	BuildView.Performance performance(@PathVariable String code, OtherUse use) {
		return queries.findOtherUse(code, use);
	}

	/** 읽기 전용 공유 주소 만들기 (API 초안 3-10) */
	@PostMapping("/{code}/share")
	Map<String, String> share(@PathVariable String code) {
		return Map.of("code", commands.share(code));
	}

	/** "이 견적으로 시작하기" (API 초안 3-10) */
	@PostMapping("/{code}/copy")
	BuildView copy(@PathVariable String code) {
		return commands.copy(code);
	}

	/** 간섭 확인 (API 초안 3-5) */
	@PostMapping("/{code}/check")
	CheckView check(@PathVariable String code) {
		return commands.check(code);
	}

	/** AI 설명 (API 초안 3-6). 몇 초 걸려서 견적 읽기와 따로 부른다 */
	@PostMapping("/{code}/explanation")
	ExplanationView explain(@PathVariable String code) {
		return explanations.explain(code);
	}

	/** 구매 두 갈래 시연 (API 초안 3-10) */
	@PostMapping("/{code}/purchases")
	PurchaseView purchase(@PathVariable String code, @RequestBody PurchaseRequest request) {
		return purchases.purchase(code, request.route());
	}

	/** 한 종류의 부품을 통째로 바꾼다. 빈 목록이면 비운다 */
	@PutMapping("/{code}/items/{kind}")
	BuildView replaceItems(@PathVariable String code, @PathVariable Kind kind, @RequestBody ItemsRequest request) {
		return commands.replaceItems(request.toCommand(code, kind));
	}

}
