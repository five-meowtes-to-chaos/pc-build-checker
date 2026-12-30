package com.fivemeowtes.pcbuild.recommend.infrastructure.adapter;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.check.BuildRules;
import com.fivemeowtes.pcbuild.check.CheckName;
import com.fivemeowtes.pcbuild.check.Part;
import com.fivemeowtes.pcbuild.check.PcBuild;
import com.fivemeowtes.pcbuild.check.Purpose;
import com.fivemeowtes.pcbuild.check.Spec;
import com.fivemeowtes.pcbuild.check.Verdict;
import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.application.port.CompatPort;
import com.fivemeowtes.pcbuild.recommend.domain.model.Compatibility;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;
import com.fivemeowtes.pcbuild.recommend.domain.model.OwnedItem;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeCheck;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeCheck.Clash;

/** 간섭 확인에 아직 공개 UseCase가 없어 규칙을 바로 부른다. check를 계층으로 옮기면 이 파일만 바꾼다. */
@Component
public class CompatAdapter implements CompatPort {

	@Override
	public Compatibility prepare(com.fivemeowtes.pcbuild.recommend.domain.model.Purpose purpose, List<Item> shop) {
		Purpose checked = Purpose.valueOf(purpose.name());
		Map<Long, Part> parts = shop.stream().collect(Collectors.toMap(Item::partId, CompatAdapter::toPart));
		return (picked, isRamLowered) -> BuildRules
			.check(PcBuild.of(checked, picked.stream().map(item -> parts.get(item.partId())).toList()))
			.stream()
			.allMatch(result -> result.verdict() == Verdict.PASS || isRamLowered && result.check() == CheckName.BALANCE_RAM);
	}

	@Override
	public UpgradeCheck prepareUpgrade(List<Item> shop, List<OwnedItem> owned) {
		Map<Long, Part> parts = shop.stream().collect(Collectors.toMap(Item::partId, CompatAdapter::toPart));
		Map<Kind, List<Part>> mine = owned.stream()
			.collect(Collectors.groupingBy(OwnedItem::kind, Collectors.flatMapping(CompatAdapter::toParts, Collectors.toList())));
		return (bought, kept) -> BuildRules
			.check(PcBuild.of(Purpose.GAME, Stream.concat(bought.stream().map(item -> parts.get(item.partId())),
					kept.stream().flatMap(kind -> mine.getOrDefault(kind, List.of()).stream()))
				.toList()))
			.stream()
			.filter(result -> result.verdict() != Verdict.PASS)
			.map(result -> new Clash(result.check().name(), result.verdict() == Verdict.FAIL, result.message()))
			.toList();
	}

	/** 저장장치는 개수만큼 넣고, 램은 용량을 더한 한 세트로 본다. 아무 규격도 모르는 부품은 규격 없이 넘긴다. */
	private static Stream<Part> toParts(OwnedItem owned) {
		Map<String, Object> values = new HashMap<>(owned.spec());
		if (owned.kind() == Kind.RAM && values.get("totalGb") instanceof Number gb) values.put("totalGb", gb.intValue() * owned.quantity());
		Item item = new Item(0, owned.kind(), owned.name(), 0, values);
		Spec spec = owned.unknown() && owned.spec().isEmpty() ? null : toSpec(item, owned.assumed() || item.text("tier") == null);
		Part part = new Part(owned.partId(), owned.name(), com.fivemeowtes.pcbuild.check.Kind.valueOf(owned.kind().name()), true, 0, spec);
		return Collections.nCopies(owned.kind() == Kind.STORAGE ? owned.quantity() : 1, part).stream();
	}

	private static Part toPart(Item item) {
		Spec spec = toSpec(item, false);
		return new Part(item.partId(), item.name(), spec.kind(), false, item.price(), spec);
	}

	/**
	 * 모르는 값은 null로 넘긴다. 그러면 주의가 되어 추천에 쓰지 않는다.
	 *
	 * @param assumed 그래픽카드 제품을 모르나
	 */
	private static Spec toSpec(Item item, boolean assumed) {
		return switch (item.kind()) {
			case CPU -> new Spec.Cpu(item.text("socket"), item.text("ramTypes"), item.number("maxPowerW"), item.text("tier"));
			case BOARD -> new Spec.Board(item.text("socket"), item.text("chipset"), item.text("formFactor"),
					item.text("ramType"), item.number("m2Slots"), item.number("x16SlotPos"), mm(item, "cpuToX16Mm"));
			case RAM -> new Spec.Ram(item.text("ramType"), item.number("totalGb"), mm(item, "heightMm"));
			case STORAGE -> new Spec.Storage(item.number("capacityGb"));
			case PSU -> new Spec.Psu(item.number("watt"), item.text("efficiency"), mm(item, "lengthMm"));
			case COOLER -> new Spec.Cooler(item.number("tdpW"), item.text("coolerType"), mm(item, "widthMm"),
					mm(item, "heightMm"), item.number("radFans"));
			case CASE -> new Spec.Case(item.text("maxBoard"), item.text("frontType"), item.spec().get("hasIntakeFan") instanceof Boolean has ? has : null,
					mm(item, "gpuMaxMm"), mm(item, "coolerMaxMm"), mm(item, "psuMaxMm"), item.number("slotCount"),
					item.number("radTopFans"));
			case GPU -> new Spec.Gpu(item.text("chipset"), item.text("tier"), item.number("powerW"),
					item.number("recommendedPsuW"), mm(item, "lengthMm"), mm(item, "thickMm"), mm(item, "heightMm"), assumed);
		};
	}

	private static Double mm(Item item, String key) {
		return item.spec().get(key) instanceof Number number ? (Double) number.doubleValue() : null;
	}

}
