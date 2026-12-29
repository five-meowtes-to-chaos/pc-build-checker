package com.fivemeowtes.pcbuild.recommend.infrastructure.adapter;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.check.BuildRules;
import com.fivemeowtes.pcbuild.check.CheckName;
import com.fivemeowtes.pcbuild.check.Part;
import com.fivemeowtes.pcbuild.check.PcBuild;
import com.fivemeowtes.pcbuild.check.Purpose;
import com.fivemeowtes.pcbuild.check.Spec;
import com.fivemeowtes.pcbuild.check.Verdict;
import com.fivemeowtes.pcbuild.recommend.application.port.CompatPort;
import com.fivemeowtes.pcbuild.recommend.domain.model.Compatibility;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;

/** 간섭 확인에 아직 공개 UseCase가 없어 규칙을 바로 부른다. check를 계층으로 옮기면 이 파일만 바꾼다. */
@Component
public class CompatAdapter implements CompatPort {

	@Override
	public Compatibility prepare(List<Item> shop) {
		Map<Long, Part> parts = shop.stream().collect(Collectors.toMap(Item::partId, CompatAdapter::toPart));
		return (picked, isRamLowered) -> BuildRules
			.check(PcBuild.of(Purpose.GAME, picked.stream().map(item -> parts.get(item.partId())).toList()))
			.stream()
			.allMatch(result -> result.verdict() == Verdict.PASS || isRamLowered && result.check() == CheckName.BALANCE_RAM);
	}

	/** 모르는 값은 null로 넘긴다. 그러면 주의가 되어 추천에 쓰지 않는다. */
	private static Part toPart(Item item) {
		Spec spec = switch (item.kind()) {
			case CPU -> new Spec.Cpu(item.text("socket"), item.text("ramTypes"), item.number("maxPowerW"), item.text("tier"));
			case BOARD -> new Spec.Board(item.text("socket"), item.text("chipset"), item.text("formFactor"),
					item.text("ramType"), item.number("m2Slots"), item.number("x16SlotPos"), mm(item, "cpuToX16Mm"));
			case RAM -> new Spec.Ram(item.text("ramType"), item.number("totalGb"), mm(item, "heightMm"));
			case STORAGE -> new Spec.Storage(item.number("capacityGb"));
			case PSU -> new Spec.Psu(item.number("watt"), item.text("efficiency"), mm(item, "lengthMm"));
			case COOLER -> new Spec.Cooler(item.number("tdpW"), item.text("coolerType"), mm(item, "widthMm"),
					mm(item, "heightMm"), item.number("radFans"));
			case CASE -> new Spec.Case(item.text("maxBoard"), item.text("frontType"), (Boolean) item.spec().get("hasIntakeFan"),
					mm(item, "gpuMaxMm"), mm(item, "coolerMaxMm"), mm(item, "psuMaxMm"), item.number("slotCount"),
					item.number("radTopFans"));
			case GPU -> new Spec.Gpu(item.text("chipset"), item.text("tier"), item.number("powerW"),
					item.number("recommendedPsuW"), mm(item, "lengthMm"), mm(item, "thickMm"), mm(item, "heightMm"), false);
		};
		return new Part(item.partId(), item.name(), spec.kind(), false, item.price(), spec);
	}

	private static Double mm(Item item, String key) {
		return item.spec().get(key) == null ? null : ((Number) item.spec().get(key)).doubleValue();
	}

}
