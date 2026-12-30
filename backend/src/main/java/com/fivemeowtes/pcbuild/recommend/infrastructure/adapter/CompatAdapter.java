package com.fivemeowtes.pcbuild.recommend.infrastructure.adapter;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.check.application.usecase.CheckTarget;
import com.fivemeowtes.pcbuild.check.application.usecase.CheckUseCase;
import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.application.port.CompatPort;
import com.fivemeowtes.pcbuild.recommend.domain.model.Compatibility;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;
import com.fivemeowtes.pcbuild.recommend.domain.model.OwnedItem;
import com.fivemeowtes.pcbuild.recommend.domain.model.Purpose;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeCheck;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeCheck.Clash;

/** 추천할 부품을 간섭 확인(check)에 넘긴다. */
@Component
public class CompatAdapter implements CompatPort {

	private final CheckUseCase check;

	public CompatAdapter(CheckUseCase check) {
		this.check = check;
	}

	@Override
	public Compatibility prepare(Purpose purpose, List<Item> shop) {
		Map<Long, CheckTarget.Part> parts = shop.stream().collect(Collectors.toMap(Item::partId, CompatAdapter::toPart));
		return (picked, isRamLowered) -> check
			.findIssues(new CheckTarget(purpose.name(), picked.stream().map(item -> parts.get(item.partId())).toList()))
			.stream()
			.allMatch(issue -> isRamLowered && issue.check().equals("BALANCE_RAM"));
	}

	@Override
	public UpgradeCheck prepareUpgrade(List<Item> shop, List<OwnedItem> owned) {
		Map<Long, CheckTarget.Part> parts = shop.stream().collect(Collectors.toMap(Item::partId, CompatAdapter::toPart));
		Map<Kind, List<CheckTarget.Part>> mine = owned.stream()
			.collect(Collectors.groupingBy(OwnedItem::kind, Collectors.mapping(CompatAdapter::toPart, Collectors.toList())));
		return (bought, kept) -> check
			.findIssues(new CheckTarget("GAME", Stream.concat(bought.stream().map(item -> parts.get(item.partId())),
					kept.stream().flatMap(kind -> mine.getOrDefault(kind, List.of()).stream()))
				.toList()))
			.stream()
			.map(issue -> new Clash(issue.check(), issue.verdict().equals("FAIL"), issue.message()))
			.toList();
	}

	/** 모르는 값은 비워서 넘긴다. 그러면 주의가 되어 추천에 쓰지 않는다. */
	private static CheckTarget.Part toPart(Item item) {
		return new CheckTarget.Part(item.partId(), item.name(), item.kind(), false, item.price(), 1, item.spec(), false);
	}

	/** 아무 규격도 모르는 부품은 규격 없이 넘긴다. */
	private static CheckTarget.Part toPart(OwnedItem owned) {
		return new CheckTarget.Part(owned.partId(), owned.name(), owned.kind(), true, 0, owned.quantity(),
				owned.unknown() && owned.spec().isEmpty() ? null : owned.spec(), owned.assumed() || owned.spec().get("tier") == null);
	}

}
