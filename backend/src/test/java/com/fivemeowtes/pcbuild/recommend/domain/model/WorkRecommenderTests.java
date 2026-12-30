package com.fivemeowtes.pcbuild.recommend.domain.model;

import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.gpu;
import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.item;
import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.names;
import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.options;
import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.with;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.check.application.service.CheckService;
import com.fivemeowtes.pcbuild.check.domain.model.Spec;
import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;
import com.fivemeowtes.pcbuild.recommend.infrastructure.adapter.CompatAdapter;

/** 가격은 계산하기 쉽게 지어낸 값이다. */
class WorkRecommenderTests {

	static final WorkGoal FHD_CUT = new VideoGoal(Resolution.FHD, VideoWork.CUT);

	static final WorkGoal UHD_CUT = new VideoGoal(Resolution.UHD, VideoWork.CUT);

	static final WorkGoal UHD_COLOR = new VideoGoal(Resolution.UHD, VideoWork.COLOR);

	static final WorkGoal CODING = new AiGoal(AiTask.CODING);

	static final WorkGoal ADVANCED = new AiGoal(AiTask.ADVANCED);

	static final Map<String, Integer> VRAM = Map.of("RTX 5050", 8, "RTX 5060", 8, "RTX 5060 Ti 16GB", 16, "RTX 5070", 12,
			"RTX 5080", 16, "RTX 5090", 32, "RX 7600", 8, "RX 9060 XT 16GB", 16, "RX 9070", 16);

	static List<Item> shop() {
		return Stream.concat(GameRecommenderTests.shop().stream(), Stream.of(gpu("RTX 5090", "최상급", 575, true, 600),
				item("1200W", 20, new Spec.Psu(1200, "GOLD"), null, true)))
			.map(item -> item.kind() == Kind.GPU ? with(item, "vramGb", VRAM.get(item.text("chipset"))) : item)
			// 디코더는 "인텔"이나 "코어"가 있는 실제 상품 이름으로 찾는다
			.map(item -> item.name().startsWith("울트라") ? new Item(item.partId(), item.kind(), "인텔 코어 " + item.name(), item.price(), item.spec())
					: item)
			.toList();
	}

	static Recommendation recommend(WorkGoal goal, int budget) {
		return recommend(shop(), goal, budget);
	}

	static Recommendation recommend(List<Item> shop, WorkGoal goal, int budget) {
		return new WorkRecommender(shop, new CompatAdapter(new CheckService()).prepare(goal.purpose(), shop)).recommend(goal, budget);
	}

	static Option enough(WorkGoal goal, Brand brand) {
		List<Option> options = options(recommend(goal, 2000), brand);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.ENOUGH);
		return options.getFirst();
	}

	@Test
	void FHD_컷_편집은_입문_부품에_저장장치만_1TB_더한다() {
		assertThat(names(enough(FHD_CUT, Brand.NVIDIA))).containsExactly("라이젠5 7500F 멀티팩", "A620", "16GB 5600", "2TB", "550W",
				"150W 쿨러", "막힌 케이스", "RTX 5050 제품");
		assertThat(enough(FHD_CUT, Brand.AMD).items()).extracting(Item::name).contains("RX 7600 제품");
	}

	@Test
	void 영상_4K_컷_편집은_그래픽카드가_입문이어도_램_32GB를_넣는다() {
		assertThat(names(enough(UHD_CUT, Brand.NVIDIA))).containsExactly("인텔 코어 울트라5 250K Plus 정품", "B860", "32GB 5600", "2TB", "550W",
				"300W 쿨러", "막힌 케이스", "RTX 5050 제품");
	}

	@Test
	void 영상_4K_색보정은_16GB_그래픽카드와_램_64GB를_넣는다() {
		assertThat(names(enough(UHD_COLOR, Brand.NVIDIA))).containsExactly("인텔 코어 울트라5 250K Plus 정품", "B860", "64GB 6000", "2TB", "550W",
				"300W 쿨러", "막힌 케이스", "RTX 5060 Ti 16GB 제품");
		assertThat(enough(UHD_COLOR, Brand.AMD).items()).extracting(Item::name).contains("RX 9060 XT 16GB 제품");
	}

	@Test
	void AI_코딩은_두_CPU_중_합계가_싼_쪽을_쓴다() {
		assertThat(names(enough(CODING, Brand.NVIDIA))).containsExactly("라이젠5 9600X 멀티팩", "B650", "32GB 6000", "2TB", "550W",
				"150W 쿨러", "막힌 케이스", "RTX 5060 Ti 16GB 제품");
	}

	@Test
	void 최상급은_SSD_두_개를_넣고_M2_슬롯이_두_개인_보드만_쓴다() {
		Option option = enough(ADVANCED, Brand.NVIDIA);
		assertThat(names(option)).containsExactly("인텔 코어 울트라5 250K Plus 정품", "B860", "64GB 6000", "2TB", "1TB", "1200W", "300W 쿨러",
				"메시 케이스", "RTX 5090 제품");
		assertThat(option.total()).isEqualTo(option.items().stream().mapToInt(Item::price).sum());
	}

	@Test
	void M2_슬롯_수를_모르는_보드에는_SSD_두_개를_넣지_않는다() {
		List<Item> shop = shop().stream().map(item -> item.kind() == Kind.BOARD ? with(item, "m2Slots", null) : item).toList();
		List<Option> options = options(recommend(shop, ADVANCED, 2000), Brand.NVIDIA);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.IN_BUDGET);
		assertThat(options.getFirst().items()).extracting(Item::name).contains("RTX 5060 Ti 16GB 제품");
	}

	@Test
	void AMD가_없는_작업은_엔비디아만_준다() {
		assertThat(recommend(ADVANCED, 2000).sides()).extracting(Side::brand).containsExactly(Brand.NVIDIA);
	}

	@Test
	void AMD가_더_싸도_엔비디아를_앞에_둔다() {
		assertThat(enough(FHD_CUT, Brand.AMD).total()).isLessThan(enough(FHD_CUT, Brand.NVIDIA).total());
		assertThat(recommend(FHD_CUT, 2000).sides()).extracting(Side::brand).containsExactly(Brand.NVIDIA, Brand.AMD);
	}

	@Test
	void 싼_CPU로_낮춰도_쾌적이면_견적을_하나만_준다() {
		List<Option> options = options(recommend(UHD_COLOR, 300), Brand.NVIDIA);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.ENOUGH);
		assertThat(options.getFirst().items()).extracting(Item::name).contains("라이젠5 7500F 멀티팩", "64GB 6000",
				"RTX 5060 Ti 16GB 제품");
	}

	@Test
	void 예산이_모자라면_예산_안_견적과_목표에_맞는_견적을_준다() {
		List<Option> options = options(recommend(UHD_COLOR, 290), Brand.NVIDIA);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.IN_BUDGET, Variant.MEET_GOAL);
		// 메모리가 같은 5060보다 싼 5050을, CPU는 표에 있는 것을 그대로 쓴다
		assertThat(options.getFirst().items()).extracting(Item::name).contains("인텔 코어 울트라5 250K Plus 정품", "64GB 6000", "RTX 5050 제품");
		assertThat(options.getFirst().diffFromBudget()).isNegative();
		assertThat(options.getLast().diffFromBudget()).isPositive();
	}

	@Test
	void 영상_편집은_램을_낮춰야_예상_성능이_오르면_낮춘다() {
		List<Option> options = options(recommend(UHD_COLOR, 250), Brand.AMD);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.IN_BUDGET, Variant.MEET_GOAL);
		assertThat(options.getFirst().items()).extracting(Item::name).contains("인텔 코어 울트라5 250K Plus 정품", "32GB 6000", "RX 9060 XT 16GB 제품");
		assertThat(options.getLast().items()).extracting(Item::name).contains("64GB 6000");
	}

	@Test
	void 램값이_내리면_같은_예산에서_램을_낮추지_않는다() {
		List<Item> shop = shop().stream()
			.map(item -> item.name().equals("64GB 6000") ? GameRecommenderTests.ram(64, 6000, 75) : item)
			.toList();
		List<Option> options = options(recommend(shop, UHD_COLOR, 250), Brand.AMD);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.ENOUGH);
		assertThat(options.getFirst().items()).extracting(Item::name).contains("64GB 6000", "RX 9060 XT 16GB 제품");
	}

	@Test
	void 램을_낮춰야만_예산에_들어오면_낮춘다() {
		List<Option> options = options(recommend(UHD_CUT, 150), Brand.NVIDIA);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.IN_BUDGET, Variant.MEET_GOAL);
		assertThat(options.getFirst().items()).extracting(Item::name).contains("16GB 5600", "RTX 5050 제품");
		assertThat(options.getLast().items()).extracting(Item::name).contains("32GB 5600");
	}

	@Test
	void 램은_한_단계까지만_낮춘다() {
		int minimum = recommend(UHD_COLOR, 100).minimumBudget();
		assertThat(options(recommend(UHD_COLOR, minimum), Brand.AMD).getFirst().items()).extracting(Item::name).contains("32GB 5600");
	}

	@Test
	void 예상_성능이_같으면_그래픽카드_메모리가_큰_쪽을_준다() {
		int full = enough(UHD_COLOR, Brand.AMD).total();
		Option best = options(recommend(UHD_COLOR, full - 1), Brand.AMD).getFirst();
		assertThat(best.items()).extracting(Item::name).contains("라이젠5 9600X 멀티팩", "RX 9060 XT 16GB 제품");
	}

	@Test
	void 고급_AI는_예산이_모자라면_시스템_램까지_써서_돌아가는_견적을_준다() {
		List<Option> options = options(recommend(ADVANCED, 300), Brand.NVIDIA);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.IN_BUDGET, Variant.MEET_GOAL);
		assertThat(options.getFirst().items()).extracting(Item::name).contains("RTX 5060 Ti 16GB 제품", "32GB 6000");
	}

	@Test
	void 가장_싼_구성보다_예산이_적으면_최소_금액을_준다() {
		Recommendation impossible = recommend(UHD_COLOR, 100);
		assertThat(impossible.sides()).isEmpty();
		int minimum = impossible.minimumBudget();
		assertThat(recommend(UHD_COLOR, minimum - 1).sides()).isEmpty();
		assertThat(recommend(UHD_COLOR, minimum).sides()).isNotEmpty();
	}

	@Test
	void 저장한_조건에서_같은_목표를_되살린다() {
		Stream.concat(
				Stream.of(Resolution.FHD, Resolution.UHD).flatMap(resolution -> Stream.of(VideoWork.values()).map(work -> new VideoGoal(resolution, work))),
				Stream.of(AiTask.values()).map(AiGoal::new))
			.forEach(goal -> {
				assertThat(WorkGoal.from(goal.toConditions())).isEqualTo(goal);
				assertThat(options(recommend(goal, 2000), Brand.NVIDIA)).as("%s", goal).hasSize(1);
			});
		assertThat(WorkGoal.from(null)).isNull();
		assertThat(WorkGoal.from(GameGoal.light().toConditions())).isNull();
	}

}
