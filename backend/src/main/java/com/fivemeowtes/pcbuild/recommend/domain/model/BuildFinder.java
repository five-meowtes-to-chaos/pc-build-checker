package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 그래픽카드 칩셋과 CPU를 정하면 나머지를 채워, 모든 검사를 통과하는 가장 싼 견적을 찾는다. */
final class BuildFinder {

	static final List<Kind> ORDER = List.of(Kind.CPU, Kind.RAM, Kind.STORAGE, Kind.BOARD, Kind.COOLER, Kind.PSU,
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
			if (kind == Kind.STORAGE) memory.ssds().forEach(gb -> search.choices.add(ssds(gb)));
			else search.choices.add(shop.stream()
				.filter(item -> item.kind() == kind && isWanted(item, chipset, cpuModel, memory))
				.toList());
		}
		if (search.choices.stream().anyMatch(List::isEmpty)) return null;
		search.pick(new ArrayList<>(), 0);
		return search.best;
	}

	private List<Item> ssds(int gb) {
		return shop.stream().filter(item -> item.kind() == Kind.STORAGE && item.has("capacityGb", gb)).toList();
	}

	static int total(List<Item> items) {
		return items.stream().mapToInt(Item::price).sum();
	}

	static boolean isWanted(Item item, String chipset, String cpuModel, Memory memory) {
		return switch (item.kind()) {
			case CPU -> isModel(item.name(), cpuModel);
			case GPU -> chipset.equals(item.text("chipset"));
			case RAM -> item.has("totalGb", memory.gb()) && item.has("speedMhz", memory.speedMhz());
			case BOARD -> hasRoom(item, memory.ssds().size());
			default -> true;
		};
	}

	/** SSD 하나는 어느 보드에나 들어간다. 두 개부터는 슬롯 수를 아는 보드만 쓴다 */
	private static boolean hasRoom(Item board, int ssds) {
		return ssds == 1 || board.number("m2Slots") != null && board.number("m2Slots") >= ssds;
	}

	/** "250K Plus"처럼 띄어 쓴 이름도 있어 낱말 단위로 찾는다 */
	static boolean isModel(String cpuName, String model) {
		return (" " + cpuName + " ").contains(" " + model + " ");
	}

	/** 16핀 그래픽카드에는 12V-2x6 케이블이 든 파워를 쓴다 */
	static boolean hasPowerCable(List<Item> items) {
		return !has16Pin(items, Kind.GPU) || items.stream().noneMatch(item -> item.kind() == Kind.PSU)
				|| has16Pin(items, Kind.PSU);
	}

	private static boolean has16Pin(List<Item> items, Kind kind) {
		return items.stream().anyMatch(item -> item.kind() == kind && item.has16Pin());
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

	}

}
