package com.fivemeowtes.pcbuild.builds;

import static com.fivemeowtes.pcbuild.common.ApiException.badInput;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.parts.Kind;
import com.fivemeowtes.pcbuild.parts.Part;
import com.fivemeowtes.pcbuild.parts.PartRepository;

/** 받은 부품이 맞는지 보고 견적에 담을 모양으로 바꾼다. */
@Component
class ItemReader {

	private static final int MAX_ITEMS = 4;

	private static final int MAX_QUANTITY = 4;

	/** 직접 넣은 케이스의 범위. cm로 잘못 넣는 것을 막는다 (05 P23). */
	private static final Map<String, double[]> CASE_RANGES = Map.of("gpuMaxMm", new double[] { 100, 600 },
			"coolerMaxMm", new double[] { 30, 300 }, "psuMaxMm", new double[] { 100, 400 });

	private static final Set<String> BOARD_SIZES = Set.of("ATX", "M-ATX", "M-ITX");

	private final PartRepository parts;

	ItemReader(PartRepository parts) {
		this.parts = parts;
	}

	List<BuildItem> read(Kind kind, ItemsRequest request) {
		if (request.items() == null || request.items().stream().anyMatch(Objects::isNull)) {
			throw badInput("items에 부품 목록을 넣어 주세요");
		}
		if (request.items().size() > (kind == Kind.STORAGE ? MAX_ITEMS : 1)) {
			throw badInput(kind == Kind.STORAGE ? "저장장치는 " + MAX_ITEMS + "개까지 고를 수 있어요" : "이 부품은 하나만 고를 수 있어요");
		}
		Map<Long, Part> found = parts
			.findByIds(request.items().stream().map(ItemsRequest.Item::partId).filter(Objects::nonNull).toList())
			.stream()
			.collect(Collectors.toMap(Part::id, Function.identity()));
		return request.items().stream().map(item -> toItem(kind, item, found)).toList();
	}

	private static BuildItem toItem(Kind kind, ItemsRequest.Item item, Map<Long, Part> found) {
		boolean unknown = Boolean.TRUE.equals(item.unknown());
		boolean owned = Boolean.TRUE.equals(item.owned());
		if ((item.partId() != null ? 1 : 0) + (item.customName() != null ? 1 : 0) + (unknown ? 1 : 0) != 1) {
			throw badInput("partId, customName, unknown 중 하나만 넣어 주세요");
		}
		if (item.partId() != null) {
			return listed(kind, item, found.get(item.partId()), owned);
		}
		// 목록에 없거나 모르는 부품은 가격이 없어서, 새로 사는 것으로 넣으면 총액이 틀린다
		if (!owned) {
			throw badInput("목록에 없거나 모르는 부품은 가진 부품으로만 넣을 수 있어요");
		}
		if (unknown) {
			return BuildItem.unknown(kind);
		}
		if (item.customName().isBlank() || item.customName().length() > 200) {
			throw badInput("부품 이름을 200자 안으로 넣어 주세요");
		}
		Map<String, Object> spec = item.customSpec() == null ? Map.of() : item.customSpec();
		checkSpec(kind, spec);
		return BuildItem.custom(kind, item.customName().strip(), spec, quantity(kind, item));
	}

	private static BuildItem listed(Kind kind, ItemsRequest.Item item, Part part, boolean owned) {
		if (part == null || part.kind() != kind) {
			throw badInput("이 종류에 없는 부품이에요");
		}
		if (!owned && (!part.sellable() || part.price() == null)) {
			throw badInput("지금 살 수 없는 부품이에요");
		}
		// 제품을 몰라 가장 긴 것으로 넣는 것은 가진 그래픽카드뿐이다 (05 P10)
		boolean assumed = Boolean.TRUE.equals(item.assumed());
		if (assumed && (kind != Kind.GPU || !owned)) {
			throw badInput("assumed는 가진 그래픽카드에만 쓸 수 있어요");
		}
		return BuildItem.listed(kind, part.id(), quantity(kind, item), owned, assumed);
	}

	private static int quantity(Kind kind, ItemsRequest.Item item) {
		int quantity = item.quantity() == null ? 1 : item.quantity();
		int max = kind == Kind.STORAGE || kind == Kind.RAM ? MAX_QUANTITY : 1;
		if (quantity < 1 || quantity > max) {
			throw badInput("개수는 1부터 " + max + "까지 넣을 수 있어요");
		}
		return quantity;
	}

	private static void checkSpec(Kind kind, Map<String, Object> spec) {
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
