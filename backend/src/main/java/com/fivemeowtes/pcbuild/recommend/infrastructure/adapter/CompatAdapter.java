package com.fivemeowtes.pcbuild.recommend.infrastructure.adapter;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.check.application.usecase.CheckTarget;
import com.fivemeowtes.pcbuild.check.application.usecase.CheckUseCase;
import com.fivemeowtes.pcbuild.recommend.application.port.CompatPort;
import com.fivemeowtes.pcbuild.recommend.domain.model.Compatibility;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;

/** 추천할 부품을 간섭 확인(check)에 넘긴다. */
@Component
public class CompatAdapter implements CompatPort {

	private final CheckUseCase check;

	public CompatAdapter(CheckUseCase check) {
		this.check = check;
	}

	@Override
	public Compatibility prepare(List<Item> shop) {
		Map<Long, CheckTarget.Part> parts = shop.stream().collect(Collectors.toMap(Item::partId, CompatAdapter::toPart));
		return (picked, isRamLowered) -> check
			.findIssues(new CheckTarget("GAME", picked.stream().map(item -> parts.get(item.partId())).toList()))
			.stream()
			.allMatch(issue -> isRamLowered && issue.check().equals("BALANCE_RAM"));
	}

	/** 모르는 값은 비워서 넘긴다. 그러면 주의가 되어 추천에 쓰지 않는다. */
	private static CheckTarget.Part toPart(Item item) {
		return new CheckTarget.Part(item.partId(), item.name(), item.kind(), false, item.price(), 1, item.spec(), false);
	}

}
