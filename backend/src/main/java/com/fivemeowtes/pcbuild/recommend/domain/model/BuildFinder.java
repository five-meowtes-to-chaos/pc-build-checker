package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 그래픽카드 칩셋과 CPU를 정하면 나머지를 채워, 모든 검사를 통과하는 가장 싼 견적을 찾는다. */
final class BuildFinder {

	private static final List<Kind> ORDER = List.of(Kind.CPU, Kind.RAM, Kind.STORAGE, Kind.BOARD, Kind.COOLER, Kind.PSU,
			Kind.GPU, Kind.CASE);

	private final List<Item> shop;

	private final Compatibility compatibility;

	BuildFinder(List<Item> shop, Compatibility compatibility) {
		this.shop = shop.stream().sorted(Comparator.comparing(Item::price)).toList();
		this.compatibility = compatibility;
	}

	/** 만들 수 없으면 null */
	List<Item> cheapest(String chipset, String cpuModel, Memory memory) {
		Search search = new Search(memory.isLowered());
		for (Kind kind : ORDER) {
			search.choices.add(shop.stream()
				.filter(item -> item.kind() == kind && isWanted(item, chipset, cpuModel, memory))
				.toList());
		}
		if (search.choices.stream().anyMatch(List::isEmpty)) return null;
		search.pick(new ArrayList<>(), 0);
		return search.best;
	}

	static int total(List<Item> items) {
		return items.stream().mapToInt(Item::price).sum();
	}

	private static boolean isWanted(Item item, String chipset, String cpuModel, Memory memory) {
		return switch (item.kind()) {
			case CPU -> isModel(item.name(), cpuModel);
			case GPU -> chipset.equals(item.text("chipset"));
			case RAM -> item.has("totalGb", memory.gb()) && item.has("speedMhz", memory.speedMhz());
			case STORAGE -> item.has("capacityGb", memory.storageGb());
			default -> true;
		};
	}

	/** "250K Plus"처럼 띄어 쓴 이름도 있어 낱말 단위로 찾는다 */
	static boolean isModel(String cpuName, String model) {
		return (" " + cpuName + " ").contains(" " + model + " ");
	}

	private final class Search {

		private final boolean isRamLowered;

		private final List<List<Item>> choices = new ArrayList<>();

		private List<Item> best;

		private int bestTotal = Integer.MAX_VALUE;

		private Search(boolean isRamLowered) {
			this.isRamLowered = isRamLowered;
		}

		/** 하나씩 더해 가며, 검사에 걸리거나 지금까지 찾은 것보다 비싸지면 그만둔다 */
		private void pick(List<Item> picked, int total) {
			if (picked.size() == choices.size()) {
				best = picked;
				bestTotal = total;
				return;
			}
			int rest = choices.stream().skip(picked.size() + 1).mapToInt(items -> items.getFirst().price()).sum();
			for (Item item : choices.get(picked.size())) {
				int next = total + item.price();
				if (next + rest >= bestTotal) return;
				List<Item> more = new ArrayList<>(picked);
				more.add(item);
				if (hasPowerCable(more) && compatibility.passes(more, isRamLowered)) pick(more, next);
			}
		}

		/** 16핀 그래픽카드에는 12V-2x6 케이블이 든 파워를 쓴다 */
		private boolean hasPowerCable(List<Item> items) {
			return !has16Pin(items, Kind.GPU) || items.stream().noneMatch(item -> item.kind() == Kind.PSU)
					|| has16Pin(items, Kind.PSU);
		}

		private boolean has16Pin(List<Item> items, Kind kind) {
			return items.stream().anyMatch(item -> item.kind() == kind && item.has16Pin());
		}

	}

}
