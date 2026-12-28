package com.fivemeowtes.pcbuild.builds.domain.model;

import static com.fivemeowtes.pcbuild.common.domain.DomainException.badInput;

import java.util.Map;
import java.util.Set;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 견적에 담는 부품이 지켜야 할 개수와 치수. */
public final class ItemRules {

	private static final int MAX_STORAGES = 4;

	private static final int MAX_QUANTITY = 4;

	/** 직접 넣은 케이스의 범위. cm로 잘못 넣는 것을 막는다 (05 P23). */
	private static final Map<String, double[]> CASE_RANGES = Map.of("gpuMaxMm", new double[] { 100, 600 },
			"coolerMaxMm", new double[] { 30, 300 }, "psuMaxMm", new double[] { 100, 400 });

	private static final Set<String> BOARD_SIZES = Set.of("ATX", "M-ATX", "M-ITX");

	private ItemRules() {
	}

	/** 저장장치만 여러 개 고를 수 있다. */
	public static void checkCount(Kind kind, int count) {
		if (count > (kind == Kind.STORAGE ? MAX_STORAGES : 1)) {
			throw badInput(kind == Kind.STORAGE ? "저장장치는 " + MAX_STORAGES + "개까지 고를 수 있어요" : "이 부품은 하나만 고를 수 있어요");
		}
	}

	/** @param given 비우면 1개 */
	static int quantity(Kind kind, Integer given) {
		int quantity = given == null ? 1 : given;
		int max = kind == Kind.STORAGE || kind == Kind.RAM ? MAX_QUANTITY : 1;
		if (quantity < 1 || quantity > max) {
			throw badInput("개수는 1부터 " + max + "까지 넣을 수 있어요");
		}
		return quantity;
	}

	static void checkSpec(Kind kind, Map<String, Object> spec) {
		if (!SPEC_KEYS.get(kind).containsAll(spec.keySet())) {
			throw badInput("이 종류에 없는 규격이 들어 있어요");
		}
		for (Object value : spec.values()) {
			boolean ok = value == null || value instanceof String text && text.length() <= 40
					|| value instanceof Number number && number.doubleValue() >= 0 && number.doubleValue() <= 10_000;
			if (!ok) {
				throw badInput("규격 값을 확인해 주세요");
			}
		}
		if (kind == Kind.CASE) {
			checkCase(spec);
		}
	}

	private static void checkCase(Map<String, Object> spec) {
		if (!(spec.get("maxBoard") instanceof String board) || !BOARD_SIZES.contains(board)) {
			throw badInput("들어가는 가장 큰 보드를 골라 주세요");
		}
		CASE_RANGES.forEach((key, range) -> {
			if (!(spec.get(key) instanceof Number number)) {
				throw badInput("숫자를 넣어 주세요");
			}
			if (number.doubleValue() < range[0] || number.doubleValue() > range[1]) {
				throw badInput("mm로 넣어 주세요 (%.0f~%.0f)".formatted(range[0], range[1]));
			}
		});
		Object fans = spec.get("radTopFans");
		if (fans != null && !Set.of(0, 2, 3).contains(fans)) {
			throw badInput("윗면 라디에이터 크기를 골라 주세요");
		}
	}

	/** 직접 넣을 수 있는 규격. 이름은 DB 칸 이름의 낙타 표기 (API 초안 3-4). */
	private static final Map<Kind, Set<String>> SPEC_KEYS = Map.of(
			Kind.CPU, Set.of("socket", "ramTypes", "maxPowerW"),
			Kind.BOARD, Set.of("socket", "chipset", "formFactor", "ramType", "ramSlots"),
			Kind.RAM, Set.of("ramType", "totalGb", "sticks", "speedMhz", "heightMm"),
			Kind.STORAGE, Set.of("capacityGb"),
			Kind.PSU, Set.of("watt", "efficiency", "lengthMm", "has16pin"),
			Kind.COOLER, Set.of("coolerType", "tdpW", "widthMm", "depthMm", "heightMm", "radFans"),
			Kind.CASE, Set.of("maxBoard", "gpuMaxMm", "coolerMaxMm", "psuMaxMm", "radTopFans"),
			Kind.GPU, Set.of("lengthMm", "thickMm", "heightMm", "recommendedPsuW", "powerPort"));

}
