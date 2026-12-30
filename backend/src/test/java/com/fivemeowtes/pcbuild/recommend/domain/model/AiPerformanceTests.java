package com.fivemeowtes.pcbuild.recommend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.domain.model.AiPerformance.Card;

/** 기준 구현 test_rec_work.py의 test_ai_comfortable_cards_match_plan, test_ai_plan_example, test_ai_service_only_p13, test_unknown_vram */
class AiPerformanceTests {

	/** 파는 칩셋 12개, 등급 순 (rec34-work-rules.md 2절) */
	static final List<Card> SELLING = List.of(new Card("RTX 5050", 8), new Card("RX 7600", 8), new Card("RTX 5060", 8),
			new Card("RX 9060 XT 8GB", 8), new Card("RTX 5060 Ti 16GB", 16), new Card("RX 9060 XT 16GB", 16), new Card("RTX 5070", 12),
			new Card("RX 9070", 16), new Card("RTX 5070 Ti", 16), new Card("RX 9070 XT", 16), new Card("RTX 5080", 16),
			new Card("RTX 5090", 32));

	static List<String> comfortable(AiTask task) {
		return SELLING.stream()
			.filter(card -> AiPerformance.judge(task, true, card.vramGb(), 32, List.of()).level() == Level.GOOD)
			.map(Card::chipset)
			.toList();
	}

	@Test
	void 하고_싶은_일마다_쾌적한_카드가_상세_기획과_같다() {
		assertThat(comfortable(AiTask.CHAT)).hasSize(12);
		assertThat(comfortable(AiTask.CODING)).containsExactly("RTX 5060 Ti 16GB", "RX 9060 XT 16GB", "RTX 5070", "RX 9070",
				"RTX 5070 Ti", "RX 9070 XT", "RTX 5080", "RTX 5090");
		assertThat(comfortable(AiTask.ADVANCED)).containsExactly("RTX 5090");
		assertThat(comfortable(AiTask.IMAGE)).doesNotContain("RTX 5070").contains("RX 9060 XT 16GB");
	}

	/** 상세 기획: 16GB 카드에 램 32GB면 고급 대화·코딩이 가능(느림), 쾌적하려면 5090 */
	@Test
	void 쾌적이_아니면_문턱을_넘는_가장_낮은_카드를_붙인다() {
		assertThat(AiPerformance.judge(AiTask.ADVANCED, true, 16, 32, SELLING))
			.isEqualTo(new AiPerformance(Level.OK, 24, 16, null, new GpuFix("쾌적하려면 RTX 5090", List.of("RTX 5090"))));
	}

	@Test
	void 시스템_램에서_8GB를_빼고_더한다() {
		assertThat(AiPerformance.judge(AiTask.ADVANCED, true, 8, 16, List.of()).level()).isEqualTo(Level.HARD);
		assertThat(AiPerformance.judge(AiTask.ADVANCED, true, 8, 24, List.of()).level()).isEqualTo(Level.OK);
		assertThat(AiPerformance.judge(AiTask.CHAT, true, 4, 4, List.of()).level()).isEqualTo(Level.HARD);
	}

	@Test
	void 쾌적이면_카드를_붙이지_않는다() {
		assertThat(AiPerformance.judge(AiTask.CHAT, true, 8, 16, SELLING).fix()).isNull();
	}

	@Test
	void 서비스만_쓰면_계산하지_않는다() {
		assertThat(AiPerformance.judge(AiTask.CHAT, false, 8, 16, SELLING))
			.isEqualTo(new AiPerformance(null, null, null, AiPerformance.SERVICE_ONLY, null));
	}

	@Test
	void 그래픽카드_메모리를_모르면_계산하지_않는다() {
		assertThat(AiPerformance.judge(AiTask.CHAT, true, null, 16, SELLING))
			.isEqualTo(new AiPerformance(null, 8, null, AiPerformance.UNKNOWN_VRAM, null));
	}

	@Test
	void 램_용량을_몰라도_그래픽카드_메모리만으로_쾌적이면_쾌적이다() {
		assertThat(AiPerformance.judge(AiTask.CODING, true, 16, null, SELLING))
			.isEqualTo(new AiPerformance(Level.GOOD, 12, 16, null, null));
	}

	@Test
	void 쾌적이_아닌데_램_용량을_모르면_계산하지_않는다() {
		assertThat(AiPerformance.judge(AiTask.ADVANCED, true, 16, null, SELLING))
			.isEqualTo(new AiPerformance(null, 24, 16, AiPerformance.UNKNOWN_RAM, null));
	}

	@Test
	void 파는_그래픽카드를_등급_순으로_세운다() {
		List<Item> gpus = List.of(gpu("RTX 5090", 32), gpu("RX 9060 XT 16GB", 16), gpu("RTX 5060 Ti 16GB", 16), gpu("RTX 5060 Ti 16GB", 16),
				gpu("RTX 5080", 16), gpu("RX 7600", 8));
		assertThat(Card.of(gpus)).containsExactly(new Card("RX 7600", 8), new Card("RTX 5060 Ti 16GB", 16),
				new Card("RX 9060 XT 16GB", 16), new Card("RTX 5080", 16), new Card("RTX 5090", 32));
	}

	static Item gpu(String chipset, int vramGb) {
		return new Item(1, Kind.GPU, chipset, 1, Map.of("chipset", chipset, "vramGb", vramGb));
	}

}
