package com.fivemeowtes.pcbuild.builds.infrastructure.adapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.ItemPrice;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.check.Kind;
import com.fivemeowtes.pcbuild.check.Part;
import com.fivemeowtes.pcbuild.check.PcBuild;
import com.fivemeowtes.pcbuild.check.Purpose;
import com.fivemeowtes.pcbuild.check.Spec;

/** 견적의 부품을 판정 규칙이 보는 모양으로 바꾼다. */
final class RuleParts {

	private RuleParts() {
	}

	static PcBuild toPcBuild(Build build, Map<Long, ListedPart> found) {
		return toPcBuild(build, build.getItems(), found);
	}

	/** 용도는 그대로 두고 부품만 이것으로 바꿔 본 견적 */
	static PcBuild toPcBuild(Build build, List<BuildItem> items, Map<Long, ListedPart> found) {
		List<Part> all = new ArrayList<>();
		for (BuildItem item : items) {
			ListedPart part = found.get(item.partId());
			Kind kind = Kind.valueOf(item.kind().name());
			// 저장장치는 같은 것 두 개면 두 번 넣고, 램은 용량을 더한 한 세트로 본다
			int copies = kind == Kind.STORAGE ? item.quantity() : 1;
			ItemPrice price = item.priceFrom(part);
			Spec spec = item.unknown() ? null
					: toSpec(kind, part == null ? item.customSpec() : part.spec(), item.quantity(),
							item.assumed() || part != null && isOldGpu(part));
			all.addAll(Collections.nCopies(copies, new Part(item.partId(), part == null ? item.customName() : part.name(),
					kind, item.owned(), price == null ? 0 : price.amount() / copies, spec)));
		}
		Object purpose = build.getConditions() == null ? null : build.getConditions().get("purpose");
		return PcBuild.of(purpose == null ? null : Purpose.valueOf((String) purpose), all);
	}

	/** 목록에서 하나 고른 부품 */
	static Part listed(ListedPart part) {
		Kind kind = Kind.valueOf(part.kind().name());
		return new Part(part.partId(), part.name(), kind, !part.sellable(), part.price() == null ? 0 : part.price().amount(),
				toSpec(kind, part.spec(), 1, isOldGpu(part)));
	}

	static com.fivemeowtes.pcbuild.common.domain.Kind toCommon(Kind kind) {
		return com.fivemeowtes.pcbuild.common.domain.Kind.valueOf(kind.name());
	}

	/** 구형 그래픽카드(칩셋 등급이 없음)의 길이는 그 칩셋에서 가장 긴 제품의 값이라, 제품을 모르는 것과 같게 본다 */
	private static boolean isOldGpu(ListedPart part) {
		return part.kind() == com.fivemeowtes.pcbuild.common.domain.Kind.GPU && part.spec().get("tier") == null;
	}

	private static Spec toSpec(Kind kind, Map<String, Object> spec, int quantity, boolean assumed) {
		return switch (kind) {
			case CPU -> new Spec.Cpu(text(spec, "socket"), text(spec, "ramTypes"), integer(spec, "maxPowerW"), text(spec, "tier"));
			// m2Slots는 DB에 칸이 생기면 채워진다. 그 전에는 "SSD 하나 더"를 권하지 않는다
			case BOARD -> new Spec.Board(text(spec, "socket"), text(spec, "chipset"), text(spec, "formFactor"),
					text(spec, "ramType"), integer(spec, "m2Slots"), integer(spec, "x16SlotPos"), mm(spec, "cpuToX16Mm"));
			case RAM -> {
				Integer totalGb = integer(spec, "totalGb");
				yield new Spec.Ram(text(spec, "ramType"), totalGb == null ? null : totalGb * quantity, mm(spec, "heightMm"));
			}
			case STORAGE -> new Spec.Storage(integer(spec, "capacityGb"));
			case PSU -> new Spec.Psu(integer(spec, "watt"), text(spec, "efficiency"), mm(spec, "lengthMm"));
			case COOLER -> new Spec.Cooler(integer(spec, "tdpW"), text(spec, "coolerType"), mm(spec, "widthMm"),
					mm(spec, "heightMm"), integer(spec, "radFans"));
			case CASE -> new Spec.Case(text(spec, "maxBoard"), text(spec, "frontType"), (Boolean) spec.get("hasIntakeFan"),
					mm(spec, "gpuMaxMm"), mm(spec, "coolerMaxMm"), mm(spec, "psuMaxMm"), integer(spec, "slotCount"),
					integer(spec, "radTopFans"));
			case GPU -> new Spec.Gpu(text(spec, "chipset"), text(spec, "tier"), integer(spec, "powerW"),
					integer(spec, "recommendedPsuW"), mm(spec, "lengthMm"), mm(spec, "thickMm"), mm(spec, "heightMm"), assumed);
		};
	}

	/** 직접 넣은 규격은 종류를 검사하지 않고 저장돼서, 글자 자리에 숫자가 오면 모르는 값으로 본다 */
	private static String text(Map<String, Object> spec, String key) {
		return spec.get(key) instanceof String text ? text : null;
	}

	private static Integer integer(Map<String, Object> spec, String key) {
		return spec.get(key) instanceof Number number ? (Integer) number.intValue() : null;
	}

	private static Double mm(Map<String, Object> spec, String key) {
		return spec.get(key) instanceof Number number ? (Double) number.doubleValue() : null;
	}

}
