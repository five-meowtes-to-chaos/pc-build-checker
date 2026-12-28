package com.fivemeowtes.pcbuild.parts;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PartController {

	record PartsResponse(List<PartBody> parts) {
	}

	/** @param verdictInBuild 이 견적에 넣었을 때의 판정. 판정 규칙(#30, #31)을 잇기 전에는 null */
	record PartBody(long partId, Kind kind, String name, Price price, Map<String, Object> spec, String verdictInBuild) {
	}

	private final PartRepository parts;

	PartController(PartRepository parts) {
		this.parts = parts;
	}

	/**
	 * 부품 목록 (API 초안 3-8). 늘 싼 것부터 준다. 화면이 보내는 sort=price와 build는 받아도 쓰지 않는다.
	 * build는 판정 규칙을 이을 때 쓴다.
	 */
	@GetMapping("/api/parts")
	PartsResponse list(@RequestParam Kind kind, @RequestParam(required = false) String chipset,
			@RequestParam(defaultValue = "false") boolean owned) {
		return new PartsResponse(parts.findAll(kind, chipset, owned)
			.stream()
			.map(part -> new PartBody(part.id(), part.kind(), part.name(), part.price(), part.spec(), null))
			.toList());
	}

}
