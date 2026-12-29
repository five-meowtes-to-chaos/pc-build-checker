package com.fivemeowtes.pcbuild.parts.presentation;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fivemeowtes.pcbuild.builds.application.usecase.BuildQueryUseCase;
import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartQueryUseCase;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartView;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartView.PriceView;
import com.fivemeowtes.pcbuild.parts.application.usecase.PricesView;

@RestController
class PartController {

	record PartsResponse(List<PartBody> parts) {
	}

	/** @param verdictInBuild 이 견적에 넣었을 때의 판정. build를 넣지 않았거나 맞춰 볼 부품이 없으면 null */
	record PartBody(long partId, Kind kind, String name, PriceView price, Map<String, Object> spec, String verdictInBuild) {
	}

	private final PartQueryUseCase parts;

	private final BuildQueryUseCase builds;

	PartController(PartQueryUseCase parts, BuildQueryUseCase builds) {
		this.parts = parts;
		this.builds = builds;
	}

	/**
	 * 부품 목록 (API 초안 3-8). 늘 싼 것부터 준다. 화면이 보내는 sort=price는 받아도 쓰지 않는다.
	 *
	 * @param build 넣으면 그 견적에 넣었을 때의 판정도 준다
	 */
	@GetMapping("/api/parts")
	PartsResponse list(@RequestParam Kind kind, @RequestParam(required = false) String chipset,
			@RequestParam(defaultValue = "false") boolean owned, @RequestParam(required = false) String build) {
		List<PartView> found = parts.findParts(kind, chipset, owned);
		Map<Long, String> verdicts = build == null ? Map.of()
				: builds.findVerdictsWith(build, found.stream().map(PartView::partId).toList());
		return new PartsResponse(found.stream()
			.map(part -> new PartBody(part.partId(), part.kind(), part.name(), part.price(), part.spec(),
					verdicts.get(part.partId())))
			.toList());
	}

	/** 가격 흐름 (API 초안 3-8). 받은 가격이 없으면 points가 비어 있다. */
	@GetMapping("/api/parts/{partId}/prices")
	PricesView prices(@PathVariable long partId, @RequestParam(defaultValue = "365") int days) {
		return parts.findPrices(partId, days);
	}

}
