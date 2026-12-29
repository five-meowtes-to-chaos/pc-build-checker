package com.fivemeowtes.pcbuild.recommend.infrastructure.adapter;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.builds.application.usecase.BuildCommandUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.RecommendedBuilds;
import com.fivemeowtes.pcbuild.builds.application.usecase.RecommendedBuilds.Choice;
import com.fivemeowtes.pcbuild.recommend.application.port.BuildPort;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;
import com.fivemeowtes.pcbuild.recommend.domain.model.OwnedItem;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;
import com.fivemeowtes.pcbuild.recommend.domain.model.Upgrade;

/** 추천한 부품을 견적 컨텍스트에 넘겨 저장한다. */
@Component
class BuildAdapter implements BuildPort {

	private final BuildCommandUseCase builds;

	BuildAdapter(BuildCommandUseCase builds) {
		this.builds = builds;
	}

	@Override
	public List<String> save(List<Side> sides, Map<String, Object> conditions, Integer budget) {
		return builds.createRecommended(new RecommendedBuilds(conditions, budget, sides.stream().map(BuildAdapter::toChoices).toList()));
	}

	private static List<Choice> toChoices(Side side) {
		return side.options()
			.stream()
			.map(option -> new Choice(option.variant().name(), option.items().stream().map(Item::partId).toList(),
					toUpgrade(option.upgrade())))
			.toList();
	}

	private static RecommendedBuilds.Upgrade toUpgrade(Upgrade upgrade) {
		return upgrade == null ? null : new RecommendedBuilds.Upgrade(upgrade.kept().stream().map(BuildAdapter::toKept).toList(),
				upgrade.replaced().stream().map(BuildAdapter::toReplaced).toList(), upgrade.uncertain());
	}

	private static RecommendedBuilds.Kept toKept(OwnedItem item) {
		boolean isCustom = item.partId() == null && !item.unknown();
		return new RecommendedBuilds.Kept(item.kind(), item.partId(), item.quantity(), item.assumed(), item.unknown(),
				isCustom ? item.name() : null, isCustom ? item.spec() : null);
	}

	private static RecommendedBuilds.Replaced toReplaced(Upgrade.Replaced part) {
		return new RecommendedBuilds.Replaced(part.kind(), part.ownedName(), part.reason().name(), part.message(),
				part.item().partId(),
				part.alternatives().stream().map(other -> new RecommendedBuilds.Alternative(other.item().partId(), other.message())).toList());
	}

}
