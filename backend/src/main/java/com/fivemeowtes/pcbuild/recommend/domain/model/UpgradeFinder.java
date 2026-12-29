package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeCheck.Clash;

/**
 * 성능 때문에 바꿀 그래픽카드와 CPU를 정하면, 쓰던 부품을 되도록 그대로 두고 맞는 부품을 찾는다.
 * 불가가 날 때만 다른 부품까지 바꾸고, 바꾸는 수가 같으면 주의가 적은 것, 그다음 싼 것을 쓴다.
 */
final class UpgradeFinder {

	/** 불가가 나면 같이 바꿀 수 있는 종류. 저장장치는 늘 그대로 쓴다 */
	private static final List<Kind> EXTRAS = List.of(Kind.BOARD, Kind.RAM, Kind.COOLER, Kind.PSU, Kind.CASE);

	private final List<Item> shop;

	private final UpgradeCheck compatibility;

	/** @param warnings 주의 개수 */
	record Found(List<Item> bought, Set<Kind> kept, int warnings, int total) {

		boolean buys(Kind kind) {
			return bought.stream().anyMatch(item -> item.kind() == kind);
		}

	}

	UpgradeFinder(List<Item> shop, UpgradeCheck compatibility) {
		this.shop = shop.stream().sorted(Comparator.comparing(Item::price)).toList();
		this.compatibility = compatibility;
	}

	/**
	 * @param chipset  그래픽카드를 그대로 쓰면 null
	 * @param cpuModel CPU를 그대로 쓰면 null
	 * @param memory   램을 바꾸게 되면 살 용량
	 * @return 만들 수 없으면 null
	 */
	Found find(String chipset, String cpuModel, Memory memory) {
		for (int count = 0; count <= EXTRAS.size(); count++) {
			Search search = new Search();
			for (int picks = 0; picks < 1 << EXTRAS.size(); picks++) {
				if (Integer.bitCount(picks) == count) search.start(chipset, cpuModel, memory, extras(picks));
			}
			if (search.best != null) return search.best;
		}
		return null;
	}

	private static Set<Kind> extras(int picks) {
		Set<Kind> extras = EnumSet.noneOf(Kind.class);
		for (int i = 0; i < EXTRAS.size(); i++) {
			if ((picks >> i & 1) == 1) extras.add(EXTRAS.get(i));
		}
		return extras;
	}

	private final class Search {

		private final List<List<Item>> choices = new ArrayList<>();

		private Set<Kind> kept;

		private Found best;

		private void start(String chipset, String cpuModel, Memory memory, Set<Kind> changed) {
			if (chipset != null) changed.add(Kind.GPU);
			if (cpuModel != null) changed.add(Kind.CPU);
			kept = EnumSet.complementOf(EnumSet.copyOf(changed));
			choices.clear();
			for (Kind kind : BuildFinder.ORDER) {
				if (!changed.contains(kind)) continue;
				choices.add(shop.stream()
					.filter(item -> item.kind() == kind && BuildFinder.isWanted(item, chipset, cpuModel, memory))
					.toList());
			}
			if (choices.stream().noneMatch(List::isEmpty)) pick(List.of(), 0);
		}

		/** 하나씩 더해 가며, 불가가 나거나 지금까지 찾은 것보다 나빠지면 그만둔다 */
		private void pick(List<Item> bought, int total) {
			int rest = choices.stream().skip(bought.size() + 1).mapToInt(items -> items.getFirst().price()).sum();
			for (Item item : choices.get(bought.size())) {
				int next = total + item.price();
				List<Item> more = new ArrayList<>(bought);
				more.add(item);
				if (!BuildFinder.hasPowerCable(more)) continue;
				List<Clash> clashes = compatibility.check(more, kept);
				if (clashes.stream().anyMatch(Clash::blocks) || !isBetter(clashes.size(), next + rest)) continue;
				if (more.size() < choices.size()) pick(more, next);
				else best = new Found(more, kept, clashes.size(), next);
			}
		}

		private boolean isBetter(int warnings, int total) {
			return best == null || warnings < best.warnings() || warnings == best.warnings() && total < best.total();
		}

	}

}
