package com.fivemeowtes.pcbuild.recommend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.util.ReflectionUtils;

import com.fivemeowtes.pcbuild.check.application.service.CheckService;
import com.fivemeowtes.pcbuild.check.domain.model.Spec;
import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;
import com.fivemeowtes.pcbuild.recommend.infrastructure.adapter.CompatAdapter;

/** 가격과 프레임은 계산하기 쉽게 지어낸 값이다. */
class GameRecommenderTests {

	static final GameGoal FHD_60 = goal(Resolution.FHD, 60);

	static final GameGoal FHD_144 = goal(Resolution.FHD, 144);

	static final GameGoal UHD_60 = goal(Resolution.UHD, 60);

	/** 어느 것끼리도 걸리지 않는 치수. 종류마다 제 칸만 읽는다 */
	static final Map<String, Object> SIZES = Map.ofEntries(Map.entry("lengthMm", 170), Map.entry("heightMm", 32),
			Map.entry("thickMm", 40), Map.entry("widthMm", 120), Map.entry("coolerType", "AIR"), Map.entry("gpuMaxMm", 180),
			Map.entry("coolerMaxMm", 170), Map.entry("psuMaxMm", 180), Map.entry("slotCount", 7), Map.entry("x16SlotPos", 2),
			Map.entry("cpuToX16Mm", 90));

	static GameGoal goal(Resolution resolution, int target) {
		return new GameGoal(GameGroup.AAA, resolution, target, false);
	}

	static Item item(String name, int price, Spec spec) {
		return item(name, price, spec, null, false);
	}

	static Item item(String name, int price, Spec spec, Integer speed, boolean power16Pin) {
		Map<String, Object> values = new HashMap<>(SIZES);
		values.put("speedMhz", speed);
		values.put("has16pin", power16Pin);
		values.put("powerPort", power16Pin ? "16핀" : "8핀");
		for (RecordComponent component : spec.getClass().getRecordComponents()) {
			Object value = ReflectionUtils.invokeMethod(component.getAccessor(), spec);
			if (value != null) values.put(component.getName(), value);
		}
		return new Item(name.hashCode(), spec.kind(), name, price, values);
	}

	static Item with(Item item, String key, Object value) {
		Map<String, Object> values = new HashMap<>(item.spec());
		values.put(key, value);
		return new Item(item.partId(), item.kind(), item.name(), item.price(), values);
	}

	static Item ram(int gb, int speed, int price) {
		return item(gb + "GB " + speed, price, new Spec.Ram("DDR5", gb), speed, false);
	}

	static Item gpu(String chipset, String tier, int watt, boolean power16Pin, int price) {
		return item(chipset + " 제품", price, new Spec.Gpu(chipset, tier, watt, 500), null, power16Pin);
	}

	static List<Item> shop() {
		return new ArrayList<>(List.of(item("라이젠5 7500F 멀티팩", 15, new Spec.Cpu("AM5", "DDR5", 88, "입문")),
				item("울트라5 225F 정품", 17, new Spec.Cpu("LGA1851", "DDR5", 121, "입문")),
				item("라이젠5 9600X 멀티팩", 25, new Spec.Cpu("AM5", "DDR5", 88, "보급")),
				item("울트라5 250K Plus 정품", 30, new Spec.Cpu("LGA1851", "DDR5", 159, "보급")),
				item("라이젠7 7800X3D 멀티팩", 32, new Spec.Cpu("AM5", "DDR5", 162, "중상급")),
				item("울트라7 270K Plus 정품", 35, new Spec.Cpu("LGA1851", "DDR5", 250, "중상급")),
				item("A620", 8, new Spec.Board("AM5", "A620", "M-ATX", "DDR5", 1)),
				item("B650", 10, new Spec.Board("AM5", "B650", "M-ATX", "DDR5", 1)),
				item("H810", 7, new Spec.Board("LGA1851", "H810", "M-ATX", "DDR5", 1)),
				item("B860", 12, new Spec.Board("LGA1851", "B860", "M-ATX", "DDR5", 2)), ram(16, 5600, 30),
				ram(32, 5600, 60), ram(32, 6000, 70), ram(64, 6000, 140), item("1TB", 20, new Spec.Storage(1000)),
				item("2TB", 35, new Spec.Storage(2000)), item("550W", 5, new Spec.Psu(550, "BRONZE")),
				item("750W 옛 케이블", 7, new Spec.Psu(750, "GOLD")),
				item("750W", 9, new Spec.Psu(750, "GOLD"), null, true),
				item("1000W", 15, new Spec.Psu(1000, "GOLD"), null, true), item("150W 쿨러", 2, new Spec.Cooler(150)),
				item("300W 쿨러", 5, new Spec.Cooler(300)), item("막힌 케이스", 2, new Spec.Case("ATX", "SOLID", false)),
				item("메시 케이스", 4, new Spec.Case("ATX", "MESH", true)), gpu("RTX 5050", "입문", 130, false, 40),
				gpu("RTX 5060", "보급", 145, false, 60), gpu("RTX 5060 Ti 16GB", "중급", 180, false, 90),
				gpu("RTX 5070", "중상급", 250, true, 130), gpu("RTX 5080", "최상급", 360, true, 300),
				gpu("RX 7600", "입문", 165, false, 38), gpu("RX 9060 XT 16GB", "중급", 160, false, 85),
				gpu("RX 9070", "중상급", 220, false, 140)));
	}

	static Frame frame(double fps) {
		return new Frame(fps, false, "울트라", null);
	}

	static FrameTable frames() {
		FrameTable frames = new FrameTable();
		List<Object> gpus = List.of("RTX 5050", 50, "RTX 5060", 70, "RTX 5060 Ti 16GB", 90, "RTX 5070", 150, "RTX 5080",
				200, "RX 7600", 45, "RX 9060 XT 16GB", 80, "RX 9070", 155);
		for (int i = 0; i < gpus.size(); i += 2) {
			frames.gpu((String) gpus.get(i), GameGroup.AAA, false, Resolution.FHD, frame((Integer) gpus.get(i + 1)));
		}
		frames.gpu("RTX 5080", GameGroup.AAA, false, Resolution.UHD, frame(80));
		List<Object> cpus = List.of("7500F", 120, "225F", 110, "9600X", 130, "250K Plus", 125, "7800X3D", 160,
				"270K Plus", 155);
		for (int i = 0; i < cpus.size(); i += 2) {
			frames.cpu((String) cpus.get(i), GameGroup.AAA, false, frame((Integer) cpus.get(i + 1)));
		}
		return frames;
	}

	static Recommendation recommend(GameGoal goal, int budget) {
		return recommend(shop(), goal, budget);
	}

	static Recommendation recommend(List<Item> shop, GameGoal goal, int budget) {
		return new GameRecommender(shop, frames(), new CompatAdapter(new CheckService()).prepare(Purpose.GAME, shop)).recommend(goal, budget);
	}

	static List<Option> options(Recommendation result, Brand brand) {
		return result.sides().stream().filter(side -> side.brand() == brand).findFirst().orElseThrow().options();
	}

	static String[] names(Option option) {
		return Arrays.stream(Kind.values())
			.flatMap(kind -> option.items().stream().filter(item -> item.kind() == kind))
			.map(Item::name)
			.toArray(String[]::new);
	}

	@Test
	void 예산이_넉넉하면_급_표_견적_하나를_준다() {
		List<Option> options = options(recommend(FHD_60, 200), Brand.NVIDIA);
		assertThat(options).hasSize(1);
		Option option = options.getFirst();
		assertThat(option.variant()).isEqualTo(Variant.ENOUGH);
		assertThat(names(option)).containsExactly("라이젠5 7500F 멀티팩", "A620", "32GB 5600", "1TB", "550W", "150W 쿨러",
				"막힌 케이스", "RTX 5060 제품");
		assertThat(option.total()).isEqualTo(172);
		assertThat(option.diffFromBudget()).isEqualTo(-28);
		assertThat(option.performance().level()).isEqualTo(Level.GOOD);
		assertThat(option.performance().value()).isEqualTo(70);
	}

	@Test
	void 총액과_예산이_같아도_넉넉한_것이다() {
		assertThat(options(recommend(FHD_60, 172), Brand.NVIDIA).getFirst().variant()).isEqualTo(Variant.ENOUGH);
	}

	@Test
	void 중상급부터는_골드_파워와_16핀과_바람이_통하는_케이스를_쓴다() {
		assertThat(names(options(recommend(FHD_144, 500), Brand.NVIDIA).getFirst())).containsExactly("라이젠7 7800X3D 멀티팩",
				"B650", "32GB 6000", "1TB", "750W", "300W 쿨러", "메시 케이스", "RTX 5070 제품");
	}

	@Test
	void CPU는_견적이_더_싼_쪽을_쓴다() {
		List<Item> shop = shop();
		shop.add(item("싼 H810", 1, new Spec.Board("LGA1851", "H810", "M-ATX", "DDR5", 1)));
		assertThat(names(options(recommend(shop, FHD_60, 200), Brand.NVIDIA).getFirst()))
			.contains("울트라5 225F 정품", "싼 H810");
	}

	@Test
	void 기본_보드가_없으면_더_높은_칩셋을_쓴다() {
		List<Item> shop = shop();
		shop.removeIf(item -> item.name().equals("A620") || item.name().equals("H810"));
		assertThat(names(options(recommend(shop, FHD_60, 200), Brand.NVIDIA).getFirst())).contains("B650");
	}

	@Test
	void 판정이_같으면_싼_브랜드가_앞이다() {
		assertThat(recommend(FHD_60, 300).sides()).extracting(Side::brand).containsExactly(Brand.NVIDIA, Brand.AMD);
	}

	@Test
	void 판정이_더_좋은_브랜드가_앞이다() {
		FrameTable frames = frames().gpu("RTX 5060", GameGroup.AAA, false, Resolution.FHD, frame(55));
		assertThat(new GameRecommender(shop(), frames, new CompatAdapter(new CheckService()).prepare(Purpose.GAME, shop())).recommend(FHD_60, 300).sides())
			.extracting(Side::brand)
			.containsExactly(Brand.AMD, Brand.NVIDIA);
	}

	@Test
	void 급_표에_AMD가_없으면_엔비디아만_준다() {
		assertThat(recommend(UHD_60, 1000).sides()).extracting(Side::brand).containsExactly(Brand.NVIDIA);
	}

	@Test
	void 보급은_예산이_모자라면_램을_먼저_낮춘다() {
		FrameTable frames = frames().gpu("RTX 5060", GameGroup.AAA, false, Resolution.FHD, frame(55));
		List<Option> options = options(new GameRecommender(shop(), frames, new CompatAdapter(new CheckService()).prepare(Purpose.GAME, shop())).recommend(FHD_60, 160),
				Brand.NVIDIA);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.IN_BUDGET, Variant.MEET_GOAL);
		assertThat(names(options.getFirst())).contains("RTX 5060 제품", "16GB 5600");
		assertThat(options.getFirst().total()).isEqualTo(142);
		assertThat(options.getLast().total()).isEqualTo(172);
		assertThat(options.getLast().diffFromBudget()).isEqualTo(12);
	}

	@Test
	void 예산_안_견적이_이미_쾌적이면_하나만_준다() {
		List<Option> options = options(recommend(FHD_60, 160), Brand.NVIDIA);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.ENOUGH);
		assertThat(names(options.getFirst())).contains("RTX 5060 제품", "16GB 5600");
	}

	@Test
	void 급_표보다_낮은_부품으로도_쾌적이면_하나만_준다() {
		FrameTable frames = frames().gpu("RTX 5050", GameGroup.AAA, false, Resolution.FHD, frame(60));
		List<Option> options = options(new GameRecommender(shop(), frames, new CompatAdapter(new CheckService()).prepare(Purpose.GAME, shop())).recommend(FHD_60, 125),
				Brand.NVIDIA);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.ENOUGH);
		assertThat(names(options.getFirst())).contains("RTX 5050 제품");
	}

	@Test
	void 최상급은_64GB가_기본이고_예산을_넘을_때만_32GB로_낮춘다() {
		Option enough = options(recommend(UHD_60, 600), Brand.NVIDIA).getFirst();
		assertThat(names(enough)).contains("64GB 6000", "2TB");
		List<Option> lowered = options(recommend(UHD_60, enough.total() - 1), Brand.NVIDIA);
		assertThat(lowered).extracting(Option::variant).containsExactly(Variant.ENOUGH);
		assertThat(names(lowered.getFirst())).contains("RTX 5080 제품", "32GB 6000");
	}

	@Test
	void 중급부터_상급까지는_램을_낮추지_않는다() {
		int total = options(recommend(FHD_144, 500), Brand.NVIDIA).getFirst().total();
		assertThat(options(recommend(FHD_144, total - 1), Brand.NVIDIA)).allSatisfy(
				option -> assertThat(names(option)).doesNotContain("16GB 5600"));
	}

	@Test
	void 램을_낮춰도_모자라면_예산_안에서_프레임이_가장_높은_견적을_준다() {
		Option best = options(recommend(FHD_60, 125), Brand.NVIDIA).getFirst();
		assertThat(best.variant()).isEqualTo(Variant.IN_BUDGET);
		assertThat(names(best)).contains("RTX 5050 제품", "라이젠5 7500F 멀티팩");
		assertThat(best.performance().level()).isEqualTo(Level.OK);
	}

	@Test
	void 프레임이_같으면_싼_CPU를_쓴다() {
		Option best = options(recommend(FHD_144, 220), Brand.NVIDIA).getFirst();
		assertThat(names(best)).contains("RTX 5060 Ti 16GB 제품", "라이젠5 7500F 멀티팩");
	}

	@Test
	void CPU가_한계라_프레임이_같으면_싼_그래픽카드를_쓴다() {
		FrameTable frames = frames().gpu("RTX 5060 Ti 16GB", GameGroup.AAA, false, Resolution.FHD, frame(140));
		for (String cpu : List.of("7500F", "225F", "9600X", "250K Plus", "7800X3D", "270K Plus")) {
			frames.cpu(cpu, GameGroup.AAA, false, frame(100));
		}
		Recommendation result = new GameRecommender(shop(), frames, new CompatAdapter(new CheckService()).prepare(Purpose.GAME, shop())).recommend(FHD_144, 260);
		assertThat(names(options(result, Brand.NVIDIA).getFirst())).contains("RTX 5060 Ti 16GB 제품");
	}

	@Test
	void 프레임이_같아도_보급은_그래픽카드보다_램을_먼저_낮춘다() {
		FrameTable frames = frames().gpu("RTX 5050", GameGroup.AAA, false, Resolution.FHD, frame(130))
			.gpu("RTX 5060", GameGroup.AAA, false, Resolution.FHD, frame(140));
		Recommendation result = new GameRecommender(shop(), frames, new CompatAdapter(new CheckService()).prepare(Purpose.GAME, shop())).recommend(FHD_60, 160);
		assertThat(names(options(result, Brand.NVIDIA).getFirst())).contains("RTX 5060 제품", "16GB 5600");
	}

	@Test
	void 최소_구성보다_예산이_적으면_최소_금액을_알린다() {
		Recommendation result = recommend(FHD_60, 119);
		assertThat(result.sides()).isEmpty();
		assertThat(result.minimumBudget()).isEqualTo(120);
		assertThat(recommend(FHD_60, 120).minimumBudget()).isNull();
	}

	@Test
	void 최소_금액은_그_조건에서_고를_수_있는_브랜드로만_계산한다() {
		Recommendation result = recommend(UHD_60, 121);
		assertThat(result.sides()).isEmpty();
		assertThat(result.minimumBudget()).isEqualTo(122);
		assertThat(recommend(UHD_60, 122).sides()).extracting(Side::brand).containsExactly(Brand.NVIDIA);
	}

	@Test
	void 입문_그래픽카드가_없거나_비싸도_실제로_만들_수_있는_최소_금액을_알린다() {
		List<Item> soldOut = shop();
		soldOut.removeIf(item -> List.of("RTX 5050 제품", "RX 7600 제품").contains(item.name()));
		assertThat(recommend(soldOut, FHD_60, 141).minimumBudget()).isEqualTo(142);
		assertThat(recommend(soldOut, FHD_60, 142).sides()).isNotEmpty();

		List<Item> expensive = shop();
		expensive.removeIf(item -> item.name().startsWith("RX") || item.name().equals("RTX 5050 제품"));
		expensive.add(gpu("RTX 5050", "입문", 130, false, 200));
		assertThat(recommend(expensive, FHD_60, 130).minimumBudget()).isEqualTo(142);
	}

	@Test
	void 한쪽_브랜드만_예산에_들어가면_그쪽만_준다() {
		assertThat(recommend(FHD_60, 121).sides()).extracting(Side::brand).containsExactly(Brand.AMD);
	}

	@Test
	void 처음_보여_주는_견적은_어떤_예산에서도_예산을_넘지_않는다() {
		for (GameGoal goal : List.of(FHD_60, FHD_144, UHD_60, GameGoal.light())) {
			for (int budget = 100; budget < 700; budget++) {
				List<Side> sides = recommend(goal, budget).sides();
				if (goal != UHD_60) assertThat(sides.isEmpty()).isEqualTo(budget < 120);
				for (Side side : sides) {
					assertThat(side.options().getFirst().total()).isLessThanOrEqualTo(budget);
				}
			}
		}
	}

	@Test
	void 그래픽카드와_케이스는_간섭을_통과하는_짝_중_합계가_가장_싼_것이다() {
		List<Item> shop = shop();
		shop.add(item("짧은 RTX 5060", 61, new Spec.Gpu("RTX 5060", "보급", 145, 500)));
		shop.replaceAll(item -> switch (item.name()) {
			case "RTX 5060 제품" -> with(item, "lengthMm", 178);
			case "메시 케이스" -> with(item, "gpuMaxMm", 400);
			default -> item;
		});
		Option option = options(recommend(shop, FHD_60, 200), Brand.NVIDIA).getFirst();
		assertThat(names(option)).contains("짧은 RTX 5060", "막힌 케이스");
		assertThat(option.total()).isEqualTo(173);
	}

	@Test
	void 판정에_필요한_값이_빈_제품은_쓰지_않는다() {
		List<Item> shop = shop();
		shop.add(item("전력을 모르는 카드", 1, new Spec.Gpu("RTX 5060", "보급", null, null)));
		shop.add(item("소켓을 모르는 보드", 1, new Spec.Board(null, "A620", "M-ATX", "DDR5", 1)));
		assertThat(options(recommend(shop, FHD_60, 200), Brand.NVIDIA).getFirst().total()).isEqualTo(172);
	}

	@Test
	void 가벼운_게임은_입문_등급으로_맞추고_프레임을_예측하지_않는다() {
		Option option = recommend(GameGoal.light(), 130).sides().getFirst().options().getFirst();
		assertThat(option.variant()).isEqualTo(Variant.ENOUGH);
		assertThat(names(option)).contains("RX 7600 제품", "라이젠5 7500F 멀티팩", "16GB 5600");
		assertThat(option.performance().level()).isNull();
		assertThat(option.performance().value()).isNull();
		assertThat(option.performance().notice()).isEqualTo("가벼운 게임은 입문 등급으로 맞춰요");
	}

	@Test
	void 프레임_값이_없는_카드보다_있는_카드를_먼저_고른다() {
		FrameTable frames = frames().gpu("RTX 5060 Ti 16GB", GameGroup.AAA, false, Resolution.UHD, frame(20));
		Option option = new GameRecommender(shop(), frames, new CompatAdapter(new CheckService()).prepare(Purpose.GAME, shop())).recommend(UHD_60, 280)
			.sides()
			.getFirst()
			.options()
			.getFirst();
		assertThat(names(option)).contains("RTX 5060 Ti 16GB 제품");
		assertThat(option.performance().level()).isEqualTo(Level.HARD);
	}

	@Test
	void 프레임_값이_있는_카드가_예산에_없으면_등급이_가장_높은_카드를_준다() {
		Option option = options(recommend(UHD_60, 220), Brand.NVIDIA).getFirst();
		assertThat(names(option)).contains("RTX 5060 Ti 16GB 제품");
		assertThat(option.variant()).isEqualTo(Variant.IN_BUDGET);
		assertThat(option.performance().level()).isNull();
		assertThat(option.performance().notice()).isEqualTo("이 조건에서 잰 자료가 없어 예상 프레임을 보여 드리지 못해요");
	}

}
