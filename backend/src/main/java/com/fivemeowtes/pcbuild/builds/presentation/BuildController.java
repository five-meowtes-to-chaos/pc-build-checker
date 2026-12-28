package com.fivemeowtes.pcbuild.builds.presentation;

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
import com.fivemeowtes.pcbuild.builds.presentation.request.ItemsRequest;
import com.fivemeowtes.pcbuild.common.domain.Kind;

@RestController
@RequestMapping("/api/builds")
class BuildController {

	private final BuildCommandUseCase commands;

	private final BuildQueryUseCase queries;

	BuildController(BuildCommandUseCase commands, BuildQueryUseCase queries) {
		this.commands = commands;
		this.queries = queries;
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

	/** 간섭 확인 (API 초안 3-5) */
	@PostMapping("/{code}/check")
	CheckView check(@PathVariable String code) {
		return commands.check(code);
	}

	/** 한 종류의 부품을 통째로 바꾼다. 빈 목록이면 비운다 */
	@PutMapping("/{code}/items/{kind}")
	BuildView replaceItems(@PathVariable String code, @PathVariable Kind kind, @RequestBody ItemsRequest request) {
		return commands.replaceItems(request.toCommand(code, kind));
	}

}
