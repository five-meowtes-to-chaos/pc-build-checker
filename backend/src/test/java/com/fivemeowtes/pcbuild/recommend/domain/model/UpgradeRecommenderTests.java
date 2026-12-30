package com.fivemeowtes.pcbuild.recommend.domain.model;

import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.FHD_144;
import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.FHD_60;
import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.frame;
import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.frames;
import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.item;
import static com.fivemeowtes.pcbuild.recommend.domain.model.GameRecommenderTests.shop;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.fivemeowtes.pcbuild.check.application.service.CheckService;
import com.fivemeowtes.pcbuild.check.domain.model.Spec;
import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;
import com.fivemeowtes.pcbuild.recommend.domain.model.Upgrade.Alternative;
import com.fivemeowtes.pcbuild.recommend.domain.model.Upgrade.Reason;
import com.fivemeowtes.pcbuild.recommend.domain.model.Upgrade.Replaced;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeResult.Status;
import com.fivemeowtes.pcbuild.recommend.infrastructure.adapter.CompatAdapter;

/** 가격과 프레임은 계산하기 쉽게 지어낸 값이다. 60프레임 기준은 48, 144프레임 기준은 115.2가 된다. */
class UpgradeRecommenderTests {

	static final String OLD_GPU = "GTX 1660";

	static final String OLD_CPU = "인텔 코어i5-9400F";

	/** 60프레임에 그래픽카드만 모자란 옛 PC */
	List<OwnedItem> owned = new ArrayList<>(List.of(owned(OLD_CPU, new Spec.Cpu("LGA1151v2", "DDR4", 65, null)),
			custom("B360 보드", new Spec.Board("LGA1151v2", null, "M-ATX", "DDR4", null)), custom("16GB", new Spec.Ram("DDR4", 16)),
			custom("500W", new Spec.Psu(500, null)), custom("쿨러", new Spec.Cooler(200)),
			custom("케이스", new Spec.Case("ATX", null, null)), owned(OLD_GPU, new Spec.Gpu(OLD_GPU, null, 120, null))));

	List<Item> shop = shop();

	FrameTable frames = frames().gpu(OLD_GPU, GameGroup.AAA, false, Resolution.FHD, frame(40))
		.cpu(OLD_CPU, GameGroup.AAA, false, frame(100));

	static OwnedItem owned(String name, Spec spec) {
		Item item = item(name, 0, spec);
		return new OwnedItem(item.kind(), item.partId(), name, item.spec(), 1, false, false, false);
	}

	static OwnedItem custom(String name, Spec spec) {
		Item item = item(name, 0, spec);
		return new OwnedItem(item.kind(), null, name, item.spec(), 1, false, false, false);
	}

	static OwnedItem unknown(Kind kind) {
		return new OwnedItem(kind, null, null, Map.of(), 1, false, false, true);
	}

	static OwnedItem with(OwnedItem item, String key, Object value) {
		Map<String, Object> values = new HashMap<>(item.spec());
		values.put(key, value);
		return new OwnedItem(item.kind(), item.partId(), item.name(), values, item.quantity(), item.assumed(),
				item.productAsked(), item.unknown());
	}

	void have(OwnedItem item) {
		remove(item.kind());
		owned.add(item);
	}

	void remove(Kind... kinds) {
		owned.removeIf(item -> Arrays.asList(kinds).contains(item.kind()));
	}

	void gpuFps(double fps, boolean estimated) {
		frames.gpu(OLD_GPU, GameGroup.AAA, false, Resolution.FHD, new Frame(fps, estimated, "울트라", null));
	}

	void cpuFps(double fps) {
		frames.cpu(OLD_CPU, GameGroup.AAA, false, frame(fps));
	}

	UpgradeResult recommend(GameGoal goal, Integer budget) {
		OwnedPc pc = OwnedPc.of(owned);
		return new UpgradeRecommender(shop, pc, frames, new CompatAdapter(new CheckService()).prepareUpgrade(shop, pc.items())).recommend(goal, budget);
	}

	static List<Option> options(UpgradeResult result, Brand brand) {
		assertThat(result.status()).isEqualTo(Status.OK);
		return result.sides().stream().filter(side -> side.brand() == brand).findFirst().orElseThrow().options();
	}

	Option only(GameGoal goal, Brand brand) {
		List<Option> options = options(recommend(goal, null), brand);
		assertThat(options).hasSize(1);
		return options.getFirst();
	}

	static List<Kind> kinds(Option option) {
		return option.upgrade().replaced().stream().map(Replaced::kind).toList();
	}

	static Replaced replaced(Option option, Kind kind) {
		return option.upgrade().replaced().stream().filter(each -> each.kind() == kind).findFirst().orElseThrow();
	}

	// ---------- 무엇을 바꾸나 ----------

	@Test
	void 그래픽카드만_모자라면_급_표_그래픽카드만_바꾸고_새로_사는_값만_더한다() {
		Option option = only(FHD_60, Brand.NVIDIA);
		assertThat(option.variant()).isEqualTo(Variant.ENOUGH);
		assertThat(option.items()).extracting(Item::name).containsExactly("RTX 5060 제품");
		assertThat(option.total()).isEqualTo(60);
		assertThat(option.diffFromBudget()).isNull();
		assertThat(option.performance().value()).isEqualTo(70);
		Replaced gpu = replaced(option, Kind.GPU);
		assertThat(gpu.ownedName()).isEqualTo(OLD_GPU);
		assertThat(gpu.reason()).isEqualTo(Reason.PERFORMANCE);
		assertThat(gpu.message()).isEqualTo("목표 60프레임에 모자라요");
		assertThat(gpu.alternatives()).isEmpty();
	}

	@Test
	void 그래픽카드를_바꾸면_브랜드마다_견적을_준다() {
		assertThat(recommend(FHD_60, null).sides()).extracting(Side::brand).containsExactly(Brand.NVIDIA, Brand.AMD);
	}

	@Test
	void 목표의_80퍼센트부터는_바꾸지_않는다() {
		gpuFps(48.0, false);
		assertThat(recommend(FHD_60, null).status()).isEqualTo(Status.NO_CHANGE);
		gpuFps(47.9, false);
		assertThat(recommend(FHD_60, null).status()).isEqualTo(Status.OK);
	}

	@Test
	void 급_표_부품도_목표에_못_닿으면_급_표_프레임의_80퍼센트와_비교한다() {
		GameGoal impossible = GameRecommenderTests.goal(Resolution.FHD, 240);
		cpuFps(200);
		gpuFps(120, false); // 급 표 RTX 5070이 150프레임
		assertThat(recommend(impossible, null).status()).isEqualTo(Status.NO_CHANGE);
		gpuFps(119.9, false);
		assertThat(recommend(impossible, null).status()).isEqualTo(Status.OK);
	}

	@Test
	void 두_브랜드의_급_표_프레임이_다르면_낮은_쪽과_비교한다() {
		cpuFps(200);
		gpuFps(110, false);
		frames.gpu("RTX 5070", GameGroup.AAA, false, Resolution.FHD, frame(137));
		assertThat(recommend(FHD_144, null).status()).isEqualTo(Status.NO_CHANGE);
	}

	@Test
	void 가진_부품에_프레임_값이_없으면_바꿀지_정하지_않는다() {
		frames = frames().gpu(OLD_GPU, GameGroup.AAA, false, Resolution.FHD, frame(40));
		assertThat(recommend(FHD_60, null).status()).isEqualTo(Status.NO_PERFORMANCE_DATA);
		frames = frames().cpu(OLD_CPU, GameGroup.AAA, false, frame(100));
		assertThat(recommend(FHD_60, null).status()).isEqualTo(Status.NO_PERFORMANCE_DATA);
		have(unknown(Kind.GPU));
		assertThat(recommend(FHD_60, null).status()).isEqualTo(Status.NO_PERFORMANCE_DATA);
	}

	static final GameGoal FHD_60_RT = new GameGoal(GameGroup.AAA, Resolution.FHD, 60, true);

	/** 새 부품과 옛 CPU에만 레이 트레이싱 값이 있다 */
	void 레이_트레이싱_프레임을_넣는다() {
		List.of("RTX 5050", "RTX 5060", "RTX 5060 Ti 16GB", "RTX 5070", "RTX 5080", "RX 7600", "RX 9060 XT 16GB", "RX 9070")
			.forEach(gpu -> frames.gpu(gpu, GameGroup.AAA, true, Resolution.FHD, frames.gpu(gpu, FHD_60)));
		List.of("7500F", "225F", "9600X", "250K Plus", "7800X3D", "270K Plus", OLD_CPU)
			.forEach(cpu -> frames.cpu(cpu, GameGroup.AAA, true, frames.cpu(cpu, FHD_60)));
	}

	@ParameterizedTest
	@ValueSource(strings = { "GTX 1050 Ti", "GTX 1060", "GTX 1650", "GTX 1660 SUPER", "RX 570 4GB", "RX 570 8GB", "RX 580" })
	void 레이_트레이싱을_켜면_지원하지_않는_그래픽카드는_값이_없어도_바꾼다(String chipset) {
		레이_트레이싱_프레임을_넣는다();
		have(owned(chipset, new Spec.Gpu(chipset, null, 120, null)));
		Option option = only(FHD_60_RT, Brand.NVIDIA);
		assertThat(kinds(option)).containsExactly(Kind.GPU);
		assertThat(replaced(option, Kind.GPU).reason()).isEqualTo(Reason.PERFORMANCE);
		assertThat(replaced(option, Kind.GPU).message()).isEqualTo("레이 트레이싱을 지원하지 않는 그래픽카드예요");
		assertThat(option.upgrade().uncertain()).isEmpty();
		assertThat(recommend(FHD_60, null).status()).isEqualTo(Status.NO_PERFORMANCE_DATA);
	}

	@Test
	void 레이_트레이싱을_지원하는_그래픽카드는_값이_없으면_바꿀지_정하지_않는다() {
		레이_트레이싱_프레임을_넣는다();
		have(owned("RTX 2060", new Spec.Gpu("RTX 2060", null, 160, null)));
		assertThat(recommend(FHD_60_RT, null).status()).isEqualTo(Status.NO_PERFORMANCE_DATA);
	}

	@Test
	void 레이_트레이싱을_지원하지_않아도_CPU_값이_없으면_바꿀지_정하지_않는다() {
		레이_트레이싱_프레임을_넣는다();
		have(owned("모르는 CPU", new Spec.Cpu("LGA1151v2", "DDR4", 65, null)));
		assertThat(recommend(FHD_60_RT, null).status()).isEqualTo(Status.NO_PERFORMANCE_DATA);
	}

	@Test
	void 레이_트레이싱을_지원하지_않으면_예산_안에서_지원하는_것으로_바꾼다() {
		레이_트레이싱_프레임을_넣는다();
		List<Option> options = options(recommend(FHD_60_RT, 55), Brand.NVIDIA);
		assertThat(options).extracting(Option::variant).containsExactly(Variant.IN_BUDGET, Variant.MEET_GOAL);
		assertThat(options.getFirst().items()).extracting(Item::name).containsExactly("RTX 5050 제품");
	}

	@Test
	void 내장_그래픽만_있으면_그래픽카드를_새로_산다() {
		remove(Kind.GPU);
		Replaced gpu = replaced(only(FHD_60, Brand.NVIDIA), Kind.GPU);
		assertThat(gpu.ownedName()).isNull();
		assertThat(gpu.reason()).isEqualTo(Reason.NOT_OWNED);
		assertThat(gpu.message()).isEqualTo("그래픽카드가 없어 새로 사야 해요");
	}

	@Test
	void 가벼운_게임은_그래픽카드가_있으면_바꾸지_않고_없으면_입문을_산다() {
		assertThat(recommend(GameGoal.light(), null).status()).isEqualTo(Status.NO_CHANGE);
		remove(Kind.GPU);
		assertThat(only(GameGoal.light(), Brand.AMD).items()).extracting(Item::name).containsExactly("RX 7600 제품");
		assertThat(options(recommend(GameGoal.light(), 30), Brand.AMD)).extracting(Option::variant).containsExactly(Variant.MEET_GOAL);
	}

	// ---------- 같이 바꿔야 하는 부품 ----------

	@Test
	void CPU를_바꾸면_맞지_않는_보드와_램도_이유와_함께_바꾼다() {
		cpuFps(40);
		gpuFps(100, false);
		Option option = recommend(FHD_60, null).sides().getFirst().options().getFirst();
		assertThat(option.items()).extracting(Item::name).containsExactly("라이젠5 7500F 멀티팩", "A620", "32GB 5600");
		assertThat(option.upgrade().replaced()).extracting(Replaced::kind, Replaced::reason, Replaced::message)
			.containsExactly(tuple(Kind.CPU, Reason.PERFORMANCE, "목표 60프레임에 모자라요"),
					tuple(Kind.BOARD, Reason.COMPATIBILITY, "새 CPU와 소켓이 달라 같이 바꿔야 해요"),
					tuple(Kind.RAM, Reason.COMPATIBILITY, "새 메인보드에는 DDR5 램만 맞아요"));
		assertThat(recommend(FHD_60, null).sides()).hasSize(1);
	}

	@Test
	void 소켓과_램이_맞으면_CPU만_바꾼다() {
		have(owned(OLD_CPU, new Spec.Cpu("AM5", "DDR5", 65, null)));
		have(custom("AM5 보드", new Spec.Board("AM5", null, "M-ATX", "DDR5", null)));
		have(custom("32GB", new Spec.Ram("DDR5", 32)));
		cpuFps(40);
		gpuFps(100, false);
		shop.add(item("아주 싼 H810", 1, new Spec.Board("LGA1851", "H810", "M-ATX", "DDR5", 1)));
		assertThat(kinds(recommend(FHD_60, null).sides().getFirst().options().getFirst())).containsExactly(Kind.CPU);
	}

	@Test
	void 파워가_모자라면_파워도_바꾼다() {
		have(custom("300W", new Spec.Psu(300, null)));
		Option option = only(FHD_60, Brand.NVIDIA);
		assertThat(option.items()).extracting(Item::name).containsExactly("550W", "RTX 5060 제품");
		assertThat(replaced(option, Kind.PSU).message()).isEqualTo("새 부품을 쓰기에는 지금 파워 용량이 모자라요");
	}

	@Test
	void 그래픽카드가_안_들어가면_케이스도_바꾼다() {
		have(with(custom("작은 케이스", new Spec.Case("ATX", null, null)), "gpuMaxMm", 160));
		Option option = only(FHD_60, Brand.NVIDIA);
		assertThat(kinds(option)).containsExactly(Kind.CASE, Kind.GPU);
		assertThat(replaced(option, Kind.CASE).message()).isEqualTo("새 그래픽카드가 지금 케이스보다 길어요");
	}

	@Test
	void 케이스를_바꾸는_대신_들어가는_그래픽카드를_고른다() {
		have(with(custom("작은 케이스", new Spec.Case("ATX", null, null)), "gpuMaxMm", 160));
		shop.add(GameRecommenderTests.with(item("짧은 RTX 5060", 75, new Spec.Gpu("RTX 5060", "보급", 145, 500)), "lengthMm", 150));
		assertThat(only(FHD_60, Brand.NVIDIA).items()).extracting(Item::name).containsExactly("짧은 RTX 5060");
	}

	@Test
	void 주의가_뜨는_제품보다_뜨지_않는_제품을_고르고_주의만으로_다른_부품까지_바꾸지는_않는다() {
		have(with(custom("빠듯한 케이스", new Spec.Case("ATX", null, null)), "gpuMaxMm", 172));
		assertThat(kinds(only(FHD_60, Brand.NVIDIA))).containsExactly(Kind.GPU);
		shop.add(GameRecommenderTests.with(item("짧은 RTX 5060", 75, new Spec.Gpu("RTX 5060", "보급", 145, 500)), "lengthMm", 150));
		assertThat(only(FHD_60, Brand.NVIDIA).items()).extracting(Item::name).containsExactly("짧은 RTX 5060");
	}

	@Test
	void 모르는_부품은_그대로_쓴다() {
		have(unknown(Kind.PSU));
		have(unknown(Kind.CASE));
		assertThat(kinds(only(FHD_60, Brand.NVIDIA))).containsExactly(Kind.GPU);
	}

	@Test
	void 살_부품이_없으면_빈_목록이다() {
		shop.removeIf(item -> item.kind() == Kind.GPU);
		UpgradeResult result = recommend(FHD_60, null);
		assertThat(result.status()).isEqualTo(Status.OK);
		assertThat(result.sides()).isEmpty();
	}

	// ---------- 예산 ----------

	@Test
	void 예산을_넘으면_예산_안에서_가장_나은_부품과_급_표_부품을_준다() {
		gpuFps(30, false);
		List<Option> options = options(recommend(FHD_60, 45), Brand.NVIDIA);
		assertThat(options).extracting(Option::variant, Option::total, Option::diffFromBudget)
			.containsExactly(tuple(Variant.IN_BUDGET, 40, -5), tuple(Variant.MEET_GOAL, 60, 15));
	}

	@Test
	void 예산_안에서_지금보다_나아지지_않으면_급_표_부품만_준다() {
		frames.gpu("RTX 5050", GameGroup.AAA, false, Resolution.FHD, frame(40));
		assertThat(options(recommend(FHD_60, 45), Brand.NVIDIA)).extracting(Option::variant).containsExactly(Variant.MEET_GOAL);
	}

	@Test
	void 예산_안_부품으로_이미_쾌적하면_하나만_준다() {
		frames.gpu("RTX 5050", GameGroup.AAA, false, Resolution.FHD, frame(60));
		assertThat(options(recommend(FHD_60, 45), Brand.NVIDIA)).extracting(Option::variant, Option::total)
			.containsExactly(tuple(Variant.ENOUGH, 40));
	}

	@Test
	void 둘_다_모자란데_예산이_적으면_더_느린_쪽부터_바꾼다() {
		cpuFps(40);
		gpuFps(30, false);
		Option best = options(recommend(FHD_60, 65), Brand.NVIDIA).getFirst();
		assertThat(best.variant()).isEqualTo(Variant.IN_BUDGET);
		assertThat(kinds(best)).containsExactly(Kind.GPU);
		assertThat(best.performance().value()).isEqualTo(40);
	}

	@Test
	void 새로_사는_램도_예산이_모자라면_16GB로_낮춘다() {
		cpuFps(30);
		gpuFps(100, false);
		frames.cpu("7500F", GameGroup.AAA, false, frame(55)).cpu("225F", GameGroup.AAA, false, frame(55));
		List<Option> options = recommend(FHD_60, 60).sides().getFirst().options();
		assertThat(options).extracting(Option::variant).containsExactly(Variant.IN_BUDGET, Variant.MEET_GOAL);
		assertThat(options.getFirst().items()).extracting(Item::name).contains("16GB 5600");
		assertThat(options.getLast().items()).extracting(Item::name).contains("32GB 5600");
	}

	// ---------- 더 묻기 ----------

	@Test
	void 그래픽카드를_바꾸는데_파워와_케이스를_모르면_묻는다() {
		remove(Kind.PSU, Kind.CASE, Kind.COOLER);
		UpgradeResult result = recommend(FHD_60, null);
		assertThat(result.status()).isEqualTo(Status.NEED_INFO);
		assertThat(result.questions()).extracting(Question::code, Question::kind, Question::next)
			.containsExactly(tuple("NOT_IN_SCREENSHOT", Kind.PSU, "PICK_PART"), tuple("NOT_IN_SCREENSHOT", Kind.CASE, "PICK_PART"));
		assertThat(result.questions().getFirst().message()).isEqualTo("파워는 스크린샷에 나오지 않아요. 알면 골라 주세요");
	}

	@Test
	void CPU를_바꾸면_쿨러를_묻고_램_종류는_소켓으로_모를_때만_묻는다() {
		cpuFps(40);
		gpuFps(100, false);
		remove(Kind.PSU, Kind.CASE, Kind.COOLER);
		have(custom("16GB", new Spec.Ram(null, 16)));
		assertThat(recommend(FHD_60, null).questions()).extracting(Question::kind).containsExactly(Kind.COOLER);

		have(owned(OLD_CPU, new Spec.Cpu("LGA1700", "DDR4/DDR5", 65, null)));
		have(custom("보드", new Spec.Board("LGA1700", null, null, null, null)));
		assertThat(recommend(FHD_60, null).questions()).extracting(Question::code, Question::kind)
			.containsExactly(tuple("NOT_IN_SCREENSHOT", Kind.COOLER), tuple("ASK_RAM_TYPE", Kind.RAM));
	}

	@Test
	void 보드는_두고_케이스를_바꾸면_보드_크기를_묻는다() {
		have(custom("보드", new Spec.Board("LGA1151v2", null, null, "DDR4", null)));
		assertThat(recommend(FHD_60, null).status()).isEqualTo(Status.OK);
		have(with(custom("작은 케이스", new Spec.Case("ATX", null, null)), "gpuMaxMm", 160));
		assertThat(recommend(FHD_60, null).questions()).extracting(Question::code, Question::kind)
			.containsExactly(tuple("ASK_BOARD_SIZE", Kind.BOARD));
	}

	/** CPU를 바꾸면 보드가 M-ATX가 되어 M-ITX 케이스도 바뀐다 */
	void replaceCpuAndCase() {
		cpuFps(40);
		have(custom("M-ITX 케이스", new Spec.Case("M-ITX", null, null)));
	}

	@Test
	void 파는_그래픽카드의_제품을_모르는데_케이스를_바꾸면_제품을_한_번만_묻는다() {
		replaceCpuAndCase();
		Item gpu = item("RTX 5060 긴 제품", 0, new Spec.Gpu("RTX 5060", "보급", 145, 500));
		have(new OwnedItem(Kind.GPU, gpu.partId(), "RTX 5060", gpu.spec(), 1, true, false, false));
		assertThat(recommend(FHD_60, null).questions()).extracting(Question::code, Question::kind)
			.containsExactly(tuple("PICK_PRODUCT", Kind.GPU));
		have(new OwnedItem(Kind.GPU, gpu.partId(), "RTX 5060", gpu.spec(), 1, true, true, false));
		assertThat(recommend(FHD_60, null).status()).isEqualTo(Status.OK);
	}

	// ---------- 케이스 대체안 ----------

	@Test
	void 구형_그래픽카드를_두고_케이스를_바꾸면_길이를_확인해야_하는_싼_케이스를_대체안으로_준다() {
		replaceCpuAndCase();
		gpuFps(100, false);
		shop.removeIf(item -> item.kind() == Kind.CASE);
		shop.add(GameRecommenderTests.with(item("넉넉한 케이스", 9, new Spec.Case("ATX", "MESH", true)), "gpuMaxMm", 180));
		for (int price : new int[] { 8, 5, 6, 7 }) {
			shop.add(GameRecommenderTests.with(item("짧은 케이스 " + price, price, new Spec.Case("ATX", "MESH", true)), "gpuMaxMm", 172));
		}
		shop.add(GameRecommenderTests.with(item("작은 케이스", 1, new Spec.Case("M-ITX", "MESH", true)), "gpuMaxMm", 172));
		Item narrow = GameRecommenderTests.with(item("케이블도 눌리는 케이스", 2, new Spec.Case("ATX", "MESH", true)), "gpuMaxMm", 172);
		shop.add(GameRecommenderTests.with(narrow, "coolerMaxMm", 60));
		Replaced pcCase = replaced(recommend(FHD_60, null).sides().getFirst().options().getFirst(), Kind.CASE);
		assertThat(pcCase.item().name()).isEqualTo("넉넉한 케이스");
		assertThat(pcCase.message()).isEqualTo("새 메인보드가 지금 케이스보다 커요");
		assertThat(pcCase.alternatives()).extracting(alternative -> alternative.item().name())
			.containsExactly("짧은 케이스 5", "짧은 케이스 6", "짧은 케이스 7");
		assertThat(pcCase.alternatives()).extracting(Alternative::message)
			.containsOnly("제품에 따라 안 들어갈 수 있어요. 그래픽카드 길이를 확인하세요");
	}

	// ---------- 기준 근처 ----------

	@Test
	void 주의가_하나_더_뜨는_싼_보드를_다른_선택으로_준다() {
		cpuFps(40);
		gpuFps(200, false);
		shop.add(item("소켓이 다른 보드", 1, new Spec.Board("LGA1851", "H810", "M-ATX", "DDR5", 1)));
		Replaced board = replaced(recommend(FHD_144, null).sides().getFirst().options().getFirst(), Kind.BOARD);
		assertThat(board.item().name()).isEqualTo("B650");
		assertThat(board.alternatives()).extracting(alternative -> alternative.item().name(), Alternative::message)
			.containsExactly(tuple("A620", "이 CPU에는 B650 메인보드를 추천해요. 지금 A620"));
	}

	@Test
	void 싼_그래픽카드_제품도_다른_선택으로_주고_파워_권장에_못_미치는_것은_뺀다() {
		have(with(custom("빠듯한 케이스", new Spec.Case("ATX", null, null)), "gpuMaxMm", 172));
		Item shorter = GameRecommenderTests.with(item("짧은 RTX 5060", 75, new Spec.Gpu("RTX 5060", "보급", 145, 500)), "lengthMm", 150);
		shop.add(shorter);
		shop.add(GameRecommenderTests.with(item("권장 650W RTX 5060", 50, new Spec.Gpu("RTX 5060", "보급", 145, 650)), "lengthMm", 150));
		shop.add(GameRecommenderTests.with(item("더 비싼 RTX 5060", 76, new Spec.Gpu("RTX 5060", "보급", 145, 500)), "lengthMm", 171));
		Replaced gpu = replaced(only(FHD_60, Brand.NVIDIA), Kind.GPU);
		assertThat(gpu.item().name()).isEqualTo("짧은 RTX 5060");
		assertThat(gpu.alternatives()).extracting(alternative -> alternative.item().name()).containsExactly("RTX 5060 제품");
	}

	@Test
	void 파워는_싼_것을_다른_선택으로_주지_않는다() {
		have(custom("300W", new Spec.Psu(300, null)));
		shop.add(item("빠듯한 파워", 1, new Spec.Psu(450, "BRONZE")));
		assertThat(replaced(only(FHD_60, Brand.NVIDIA), Kind.PSU).alternatives()).isEmpty();
	}

	@Test
	void 추정값이_기준에서_25퍼센트_안이면_확실하지_않다고_알린다() {
		gpuFps(36.0, true);
		assertThat(only(FHD_60, Brand.NVIDIA).upgrade().uncertain()).containsExactly(Kind.GPU);
		gpuFps(35.9, true);
		assertThat(only(FHD_60, Brand.NVIDIA).upgrade().uncertain()).isEmpty();
		gpuFps(60.0, true);
		assertThat(recommend(FHD_60, null).uncertain()).containsExactly(Kind.GPU);
		gpuFps(60.1, true);
		assertThat(recommend(FHD_60, null).uncertain()).isEmpty();
	}

	@Test
	void 실측값은_기준_근처여도_알리지_않는다() {
		gpuFps(47.9, false);
		assertThat(only(FHD_60, Brand.NVIDIA).upgrade().uncertain()).isEmpty();
	}

}
