package com.fivemeowtes.pcbuild.builds.domain.model;

import static com.fivemeowtes.pcbuild.common.domain.DomainException.badInput;

import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 견적에 담긴 부품. 목록의 부품(partId), 직접 넣은 부품(customName), 모르는 부품(unknown) 중 하나다.
 *
 * @param id          아직 저장하지 않았으면 null
 * @param sharedPrice 공유한 날 금액. 공유용 사본이 아니거나 가진 부품이면 null
 */
public record BuildItem(Long id, Kind kind, Long partId, int quantity, boolean owned, boolean assumed, boolean unknown,
		String customName, Map<String, Object> customSpec, Integer sharedPrice) {

	/** @param part 목록에서 찾은 부품. 없으면 null */
	public static BuildItem listed(Kind kind, ListedPart part, Integer quantity, boolean owned, boolean assumed) {
		if (part == null || part.kind() != kind) {
			throw badInput("이 종류에 없는 부품이에요");
		}
		if (!owned && (!part.sellable() || part.price() == null)) {
			throw badInput("지금 살 수 없는 부품이에요");
		}
		// 제품을 몰라 가장 긴 것으로 넣는 것은 가진 그래픽카드뿐이다 (05 P10)
		if (assumed && (kind != Kind.GPU || !owned)) {
			throw badInput("assumed는 가진 그래픽카드에만 쓸 수 있어요");
		}
		return new BuildItem(null, kind, part.partId(), ItemRules.quantity(kind, quantity), owned, assumed, false, null, null, null);
	}

	public static BuildItem custom(Kind kind, String name, Map<String, Object> customSpec, Integer quantity, boolean owned) {
		checkOwned(owned);
		if (name.isBlank() || name.length() > 200) {
			throw badInput("부품 이름을 200자 안으로 넣어 주세요");
		}
		Map<String, Object> spec = customSpec == null ? Map.of() : customSpec;
		ItemRules.checkSpec(kind, spec);
		return new BuildItem(null, kind, null, ItemRules.quantity(kind, quantity), true, false, false, name.strip(), spec, null);
	}

	public static BuildItem unknown(Kind kind, boolean owned) {
		checkOwned(owned);
		return new BuildItem(null, kind, null, 1, true, false, true, null, null, null);
	}

	/** 목록에 없거나 모르는 부품은 가격이 없어서, 새로 사는 것으로 넣으면 총액이 틀린다. */
	private static void checkOwned(boolean owned) {
		if (!owned) {
			throw badInput("목록에 없거나 모르는 부품은 가진 부품으로만 넣을 수 있어요");
		}
	}

	/** 다른 견적에 새로 담을 같은 부품 */
	BuildItem copy(Integer sharedPrice) {
		return new BuildItem(null, kind, partId, quantity, owned, assumed, unknown, customName, customSpec, sharedPrice);
	}

	/** 이 자리에 개수는 그대로 두고 대신 살 부품 */
	public BuildItem replacedBy(ListedPart part) {
		return new BuildItem(null, kind, part.partId(), quantity, false, false, false, null, null, null);
	}

	/** 개수를 곱한 가격. 가진 부품은 총액에서 빼므로 null */
	public ItemPrice priceFrom(ListedPart part) {
		return owned || part == null || part.price() == null ? null : part.price().times(quantity);
	}

}
