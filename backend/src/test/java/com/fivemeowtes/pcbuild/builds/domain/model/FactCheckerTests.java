package com.fivemeowtes.pcbuild.builds.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.builds.domain.model.FactChecker.Mismatch;
import com.fivemeowtes.pcbuild.builds.domain.model.FactChecker.Type;

/** 부품 이름과 가격은 API 초안 3-3의 예를 줄인 것이다. */
class FactCheckerTests {

	static final List<ExplanationFacts.Line> ITEMS = List.of(
			new ExplanationFacts.Line("CPU", "AMD 라이젠7 7800X3D 멀티팩", 320060, 1, false),
			new ExplanationFacts.Line("RAM", "Apacer DDR5-6000 CL38 NOX BLACK 32GB(16Gx2)", 711550, 1, false),
			new ExplanationFacts.Line("GPU", "GAINWARD 지포스 RTX 5070 파이썬 III D7 12GB", 1398920, 1, false),
			new ExplanationFacts.Line("PSU", "MSI MAG A650GLS 80PLUS골드 풀모듈러 ATX3.1", 80080, 1, false));

	static final Map<String, Object> GAME = Map.of("purpose", "GAME", "game",
			Map.of("gameGroup", "AAA", "resolution", "QHD", "targetFps", 60, "rayTracing", false));

	static final ExplanationFacts FACTS = new ExplanationFacts(GAME, 3000000, 2862730, ITEMS, "PASS", List.of(), null);

	static List<Type> types(String body) {
		return FactChecker.check(body, FACTS).stream().map(Mismatch::type).toList();
	}

	@Test
	void 견적의_부품과_가격과_숫자만_쓰면_맞다() {
		String body = "QHD에서 60프레임을 목표로 짠 견적이에요. 그래픽카드는 RTX 5070 12GB로 1,398,920원이고, CPU는 라이젠7 7800X3D예요. "
				+ "램은 DDR5 32GB이고, 파워는 650W 골드 제품이에요. 합계는 286만 원으로 예산 300만 원보다 13만 7,270원 적어요. 부품끼리 간섭도 통과했어요.";
		assertEquals(List.of(), FactChecker.check(body, FACTS));
	}

	@Test
	void 견적에_없는_모델명은_치명_오류다() {
		List<Mismatch> found = FactChecker.check("RTX 5070 Ti라서 QHD에서 넉넉해요.", FACTS);
		assertEquals(List.of(new Mismatch(Type.PART, "RTX 5070 Ti")), found);
		assertTrue(found.get(0).type().fatal());
		assertEquals(List.of(Type.PART), types("CPU는 라이젠7 9800X3D예요."));
		assertEquals(List.of(Type.PART), types("i5-14600K와 함께 써요."));
		assertEquals(List.of(Type.PART), types("RTX  6000으로 구성했어요."));
	}

	@Test
	void 띄어쓰기와_영어_이름이_달라도_같은_모델이다() {
		assertEquals(List.of(), types("RTX5070과 Ryzen 7 7800X3D 조합이에요."));
		assertEquals(List.of(), types("CPU는 7800X3D예요."));
		assertEquals(List.of(Type.PART), types("CPU는 9800X3D예요."));
	}

	@Test
	void 틀린_가격과_틀린_합계는_치명_오류다() {
		assertEquals(List.of(Type.MONEY), types("합계는 290만 원이에요."));
		assertEquals(List.of(Type.MONEY), types("그래픽카드는 1,400,000원이에요."));
		assertEquals(List.of(Type.MONEY), types("합계는 286만 2,000원이에요."));
		assertEquals(List.of(Type.MONEY), types("합계는 287만 원이에요."));
	}

	@Test
	void 만_원_아래를_버리거나_반올림한_가격은_맞다() {
		assertEquals(List.of(), types("그래픽카드가 139만 원, 합계가 286만 원이에요."));
		assertEquals(List.of(), types("그래픽카드가 140만 원이에요."));
		assertEquals(List.of(), types("램은 71.2만 원이에요."));
	}

	/** 12/31 예행연습에서 218만 원을 이렇게 써서 놓쳤다 */
	@Test
	void 글자로_쓴_숫자는_틀린_것이다() {
		assertEquals(List.of(new Mismatch(Type.NUMBER, "이백일만")), FactChecker.check("총 예산은 이백일만 팔천 원대로 나왔어요.", FACTS).subList(0, 1));
		assertEquals(List.of(new Mismatch(Type.NUMBER, "삼십이 기가")), FactChecker.check("램은 삼십이 기가바이트를 담았어요.", FACTS));
		assertEquals(List.of(), types("추천 원하는 분께 맞고, 부품 사이 만듦새도 이만하면 충분해요. 천천히 골라도 돼요."));
	}

	/** 12/31 예행연습에서 "가능"인 견적을 "목표를 넘어요"라고 썼다 */
	@Test
	void 목표에_모자란데_채웠다고_하면_치명_오류다() {
		ExplanationFacts lacking = new ExplanationFacts(GAME, 3000000, 2862730, ITEMS, "PASS", List.of(), Map.of("level", "가능"));
		assertEquals(List.of(new Mismatch(Type.LEVEL, "목표를 넘")), FactChecker.check("예상 성능은 가능 수준으로 목표를 넘어요.", lacking));
		assertEquals(List.of(new Mismatch(Type.LEVEL, "목표를 달성")), FactChecker.check("예상 성능 목표를 달성할 수 있어요.", lacking));
		assertEquals(List.of(), FactChecker.check("목표에 모자라요. 목표를 넘지 못해요. 목표를 달성하기 어려워요.", lacking));
		assertEquals(List.of(), FactChecker.check("목표를 넘을 수 없어요. 목표를 달성할 수 없어요.", lacking));
		assertEquals(List.of(), FactChecker.check("지금은 목표에 모자라요. 옵션을 낮추면 목표를 달성할 수 있어요.", lacking));
		assertEquals(List.of(new Mismatch(Type.LEVEL, "목표를 넘")), FactChecker.check("옵션을 낮출 필요는 없어요. 목표를 넘었지만 VRAM이 모자라요.", lacking));
		ExplanationFacts met = new ExplanationFacts(GAME, 3000000, 2862730, ITEMS, "PASS", List.of(), Map.of("level", "쾌적"));
		assertEquals(List.of(), FactChecker.check("목표를 충분히 넘어요.", met));
	}

	/** #109 리뷰에서 석민 님이 찾은 문장 */
	@Test
	void 목표_프레임을_넘는다고_하거나_업스케일링_없이_넘는다고_해도_걸린다() {
		for (String level : List.of("가능", "버거움")) {
			ExplanationFacts lacking = new ExplanationFacts(GAME, 3000000, 2862730, ITEMS, "PASS", List.of(), Map.of("level", level));
			for (String wrong : List.of("목표 60프레임을 넘어요.", "목표인 60프레임을 충분히 넘어요.", "목표 프레임을 달성해요.", "목표를 여유 있게 넘어요.", "업스케일링 없이도 목표를 넘어요.",
					"업스케일링을 켜지 않아도 목표를 넘어요.", "옵션을 낮추지 않아도 목표를 넘어요.", "목표를 넘고 램도 모자라지 않아요.")) {
				assertEquals(List.of(Type.LEVEL), FactChecker.check(wrong, lacking).stream().map(Mismatch::type).toList(), wrong);
			}
			for (String right : List.of("목표 60프레임을 넘지 못해요.", "목표 60프레임은 못 넘어요.", "목표 60프레임에 모자라요.",
					"업스케일링을 켜면 목표 60프레임을 넘을 수 있어요.", "목표에 모자라지만 램은 조건을 충족해요.")) {
				assertEquals(List.of(), FactChecker.check(right, lacking), right);
			}
		}
	}

	/** 12/31 예행연습에서 맞는 설명이 "불가" 때문에 숨겨졌다 */
	@Test
	void 성능이_모자란다는_말은_간섭_판정과_견주지_않는다() {
		assertEquals(List.of(), types("10비트 영상 재생이 불가능하고 필요한 조건에 맞지 않아요. 부품 간섭 판정은 통과예요."));
		assertEquals(List.of(Type.VERDICT), types("영상 재생은 되지만 간섭 판정은 불가예요."));
		assertEquals(List.of(Type.VERDICT), types("그래픽카드가 케이스에 맞지 않아요."));
	}

	@Test
	void 목표를_위해_골랐다는_말은_채웠다는_말이_아니다() {
		ExplanationFacts lacking = new ExplanationFacts(GAME, 3000000, 2862730, ITEMS, "PASS", List.of(), Map.of("level", "가능"));
		assertEquals(List.of(), FactChecker.check("목표를 충족하기에는 부족해요. 목표를 달성하기 위해 골랐어요.", lacking));
	}

	@Test
	void 총액을_예산이라고_하면_틀린_가격이다() {
		assertEquals(List.of(Type.MONEY), types("286만 원의 예산에 맞추었어요."));
		assertEquals(List.of(Type.MONEY), types("예산은 286만 원으로 잡았어요."));
		assertEquals(List.of(), types("예산 300만 원 안에서 286만 원으로 맞췄어요. 총 286만 원으로 예산 안이에요."));
	}

	/** #109 리뷰에서 석민 님이 찾은 문장 */
	@Test
	void 예산이_남거나_넘은_금액은_맞는_가격이다() {
		assertEquals(List.of(), types("예산이 13만 원 남았어요."));
		assertEquals(List.of(), types("예산은 약 13만 원 정도 남아요."));
		assertEquals(List.of(Type.MONEY), types("예산을 13만 원 넘었어요."));
		assertEquals(List.of(Type.MONEY), types("예산은 13만 원이에요."));
		assertEquals(List.of(Type.MONEY), types("예산이 286만 원 남았어요."));
		ExplanationFacts over = new ExplanationFacts(GAME, 2800000, 2862730, ITEMS, "PASS", List.of(), null);
		assertEquals(List.of(), FactChecker.check("예산을 6만 원 넘었어요. 예산보다 6만 원 초과했어요.", over));
		assertEquals(List.of(Type.MONEY), FactChecker.check("예산이 6만 원 남았어요.", over).stream().map(Mismatch::type).toList());
	}

	@Test
	void 깨진_말과_새어_나온_지시문은_다시_쓴다() {
		assertEquals(List.of(new Mismatch(Type.TEXT, "견 이에요")), FactChecker.check("RTX 5070으로 구성된 견 이에요.", FACTS));
		assertEquals(List.of(Type.TEXT), types("만 원 아래를 버림해서 286만 원이에요."));
		assertEquals(List.of(), types("RTX 5070으로 구성된 견적이에요."));
	}

	@Test
	void 견적에_없는_숫자는_틀린_것이다() {
		assertEquals(List.of(new Mismatch(Type.NUMBER, "144")), FactChecker.check("144프레임까지 나와요.", FACTS));
		assertEquals(List.of(Type.NUMBER), types("램은 64GB예요."));
	}

	@Test
	void 해상도의_숫자와_작은_수는_넘긴다() {
		assertEquals(List.of(), types("2560×1440 해상도에서 부품 8개를 모두 새로 사요. 2개짜리 램이에요."));
	}

	@Test
	void 판정과_반대되는_말은_치명_오류다() {
		assertEquals(List.of(Type.VERDICT), types("케이스에 그래픽카드가 안 들어가요."));
		ExplanationFacts failed = new ExplanationFacts(GAME, 3000000, 2862730, ITEMS, "FAIL", List.of(), null);
		assertEquals(List.of(new Mismatch(Type.VERDICT, "문제없")),
				FactChecker.check("부품끼리는 문제없어요.", failed));
	}

	@Test
	void 걸린_검사의_숫자와_고칠_부품의_가격_차이는_쓸_수_있다() {
		ExplanationFacts.Issue issue = new ExplanationFacts.Issue("FAIL", "그래픽카드가 케이스보다 12mm 길어요", 342.0, 330.0, 12.0,
				"mm", List.of(22280));
		ExplanationFacts failed = new ExplanationFacts(GAME, 3000000, 2862730, ITEMS, "FAIL", List.of(issue), null);
		assertEquals(List.of(), FactChecker.check("그래픽카드가 342mm라 330mm 케이스보다 12mm 길어요. 2만 2,280원을 더 쓰면 풀려요.", failed));
	}

	@Test
	void 예상_성능이_있으면_그_숫자와_버린_숫자를_쓸_수_있다() {
		Map<String, Object> performance = Map.of("level", "GOOD", "target", 60, "value", 78.6, "gpuFps", 78.6, "cpuFps", 130);
		ExplanationFacts facts = new ExplanationFacts(GAME, 3000000, 2862730, ITEMS, "PASS", List.of(), performance);
		assertEquals(List.of(), FactChecker.check("예상 성능은 78프레임으로 목표 60프레임을 넘어요. CPU는 130프레임까지 버텨요.", facts));
		assertEquals(List.of(new Mismatch(Type.NUMBER, "79")), FactChecker.check("예상 성능은 79프레임이에요.", facts));
	}

	@Test
	void 예상_성능의_근거와_안내_문구에_있는_숫자를_쓸_수_있다() {
		Map<String, Object> performance = Map.of("level", "GOOD", "requirements",
				List.of(Map.of("name", "그래픽카드 메모리", "needed", 12, "actual", 16, "unit", "GB")), "notice",
				"카메라로 찍은 H.264 4:2:2 영상은 재생이 끊길 수 있어요");
		ExplanationFacts facts = new ExplanationFacts(GAME, 3000000, 2862730, ITEMS, "PASS", List.of(), performance);
		assertEquals(List.of(), FactChecker.check("그래픽카드 메모리는 12GB가 필요한데 16GB라 넉넉해요. H.264 4:2:2 영상은 끊길 수 있어요.", facts));
		assertEquals(List.of(new Mismatch(Type.NUMBER, "24")), FactChecker.check("메모리는 24GB예요.", facts));
	}

	@Test
	void 빈_글과_너무_긴_글은_틀린_것이다() {
		assertEquals(List.of(Type.EMPTY), types(" "));
		assertEquals(List.of(Type.TOO_LONG), types("좋아요. ".repeat(90)));
	}

	@Test
	void 가진_부품만_있으면_가격이_없다() {
		List<ExplanationFacts.Line> owned = List.of(new ExplanationFacts.Line("GPU", "RTX 2070 8GB", null, 1, true));
		ExplanationFacts facts = new ExplanationFacts(null, null, 0, owned, null, List.of(), null);
		assertEquals(List.of(), FactChecker.check("가진 RTX 2070 8GB를 그대로 써요.", facts));
		assertEquals(List.of(Type.MONEY), FactChecker.check("RTX 2070은 30만 원이에요.", facts).stream().map(Mismatch::type).toList());
	}

}
