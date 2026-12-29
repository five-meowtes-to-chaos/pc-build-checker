package com.fivemeowtes.pcbuild.recommend.infrastructure.adapter;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.builds.application.usecase.BuildCommandUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.RecommendedBuilds;
import com.fivemeowtes.pcbuild.builds.application.usecase.RecommendedBuilds.Choice;
import com.fivemeowtes.pcbuild.recommend.application.port.BuildPort;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;

/** 추천한 부품을 견적 컨텍스트에 넘겨 저장한다. */
@Component
class BuildAdapter implements BuildPort {

	private final BuildCommandUseCase builds;

	BuildAdapter(BuildCommandUseCase builds) {
		this.builds = builds;
	}

	@Override
	public List<String> save(List<Side> sides, Map<String, Object> conditions, int budget) {
		return builds.createRecommended(new RecommendedBuilds(conditions, budget, sides.stream().map(BuildAdapter::toChoices).toList()));
	}

	private static List<Choice> toChoices(Side side) {
		return side.options()
			.stream()
			.map(option -> new Choice(option.variant().name(), option.items().stream().map(Item::partId).toList()))
			.toList();
	}

}
