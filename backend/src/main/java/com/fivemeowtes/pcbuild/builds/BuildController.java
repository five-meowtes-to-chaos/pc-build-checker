package com.fivemeowtes.pcbuild.builds;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fivemeowtes.pcbuild.parts.Kind;

@RestController
@RequestMapping("/api/builds")
class BuildController {

	private final BuildService service;

	BuildController(BuildService service) {
		this.service = service;
	}

	/** 직접 고르기용 빈 견적 */
	@PostMapping
	BuildResponse create() {
		return service.create();
	}

	@GetMapping("/{code}")
	BuildResponse get(@PathVariable String code) {
		return service.get(code);
	}

	/** 한 종류의 부품을 통째로 바꾼다. 빈 목록이면 비운다 */
	@PutMapping("/{code}/items/{kind}")
	BuildResponse replaceItems(@PathVariable String code, @PathVariable Kind kind, @RequestBody ItemsRequest request) {
		return service.replaceItems(code, kind, request);
	}

}
