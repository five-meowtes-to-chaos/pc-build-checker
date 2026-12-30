package com.fivemeowtes.pcbuild.check.application.service;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.check.application.usecase.CheckTarget;
import com.fivemeowtes.pcbuild.check.domain.model.Part;
import com.fivemeowtes.pcbuild.check.domain.model.PcBuild;
import com.fivemeowtes.pcbuild.check.domain.model.Purpose;
import com.fivemeowtes.pcbuild.check.domain.model.Spec;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 넘겨받은 부품을 판정 규칙이 보는 모양으로 바꾼다. */
final class PcBuildAssembler {

	private PcBuildAssembler() {
	}

	static PcBuild toPcBuild(CheckTarget target) {
		return PcBuild.of(target.purpose() == null ? null : Purpose.valueOf(target.purpose()),
				target.parts().stream().flatMap(part -> toParts(part).stream()).toList());
	}

	/** 저장장치는 같은 것 두 개면 두 번 넣고, 램은 용량을 더한 한 세트로 본다 */
	static List<Part> toParts(CheckTarget.Part part) {
		int copies = part.kind() == Kind.STORAGE ? part.quantity() : 1;
		Spec spec = part.spec() == null ? null : toSpec(part.kind(), part.spec(), part.quantity(), part.assumed());
		return Collections.nCopies(copies,
				new Part(part.partId(), part.name(), part.kind(), part.owned(), part.price() / copies, spec));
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
			case CASE -> new Spec.Case(text(spec, "maxBoard"), text(spec, "frontType"),
					spec.get("hasIntakeFan") instanceof Boolean has ? has : null, mm(spec, "gpuMaxMm"),
					mm(spec, "coolerMaxMm"), mm(spec, "psuMaxMm"), integer(spec, "slotCount"), integer(spec, "radTopFans"));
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
