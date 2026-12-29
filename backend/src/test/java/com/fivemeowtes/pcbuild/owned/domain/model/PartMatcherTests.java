package com.fivemeowtes.pcbuild.owned.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.owned.domain.model.ReadOutcome.Candidate;
import com.fivemeowtes.pcbuild.owned.domain.model.ReadOutcome.PartRead;

/** 읽은 이름 맞추기 (own3-match.md 1절, API 초안 v0.3 3-9). 이름은 data/의 판매 · 가진 부품용 목록 꼴이다. 서버와 DB 없이 돈다. */
class PartMatcherTests {

	static final List<KnownPart> CATALOG = List.of(cpu(1, "AMD 라이젠5 7500F 멀티팩", true, "AM5"),
			cpu(2, "AMD 라이젠5 5600", false, "AM4"), cpu(3, "인텔 코어i5-10400", false, "LGA1200"),
			cpu(4, "인텔 코어i7-14700K", false, "LGA1700"), gpu(10, "짧은 RTX 5060", true, "RTX 5060", 200.0),
			gpu(11, "긴 RTX 5060", true, "RTX 5060", 300.0), gpu(12, "길이 모름 RTX 5060", true, "RTX 5060", null),
			gpu(13, "RTX 5060 Ti 16GB 제품", true, "RTX 5060 Ti 16GB", 250.0),
			gpu(20, "RTX 5060 Ti 8GB", false, "RTX 5060 Ti 8GB", null), gpu(21, "RX 570 4GB", false, "RX 570", null),
			gpu(22, "RX 570 8GB", false, "RX 570", null), gpu(23, "RTX 2070 8GB", false, "RTX 2070", null));

	static KnownPart cpu(long id, String name, boolean sellable, String socket) {
		return new KnownPart(id, Kind.CPU, name, sellable, socket, null, null);
	}

	static KnownPart gpu(long id, String name, boolean sellable, String chipset, Double length) {
		return new KnownPart(id, Kind.GPU, name, sellable, null, chipset, length);
	}

	static ReadOutcome match(String cpu, String board, String ram, String gpu, Double memory) {
		return new PartMatcher(CATALOG).match(new ReadText(cpu, board, ram, gpu, false, memory));
	}

	static PartRead part(ReadOutcome outcome, Kind kind) {
		return outcome.parts().stream().filter(part -> part.kind() == kind).findFirst().orElseThrow();
	}

	static List<Long> ids(PartRead part) {
		return part.candidates().stream().map(Candidate::partId).toList();
	}

	@Test
	void API_예시처럼_CPU는_찾고_보드와_램은_규격만_그래픽카드는_제품을_고른다() {
		ReadOutcome outcome = match("AMD Ryzen 5 5600 6-Core Processor", "Micro-Star International Co., Ltd. B550M PRO-VDH WIFI (MS-7C95)",
				"16.0GB", "NVIDIA GeForce RTX 5060", 8.0);
		assertEquals("DESKTOP", outcome.device());
		PartRead cpu = part(outcome, Kind.CPU);
		assertEquals(Match.FOUND, cpu.match());
		assertEquals(List.of(2L), ids(cpu));
		assertNull(cpu.has422Decode());
		PartRead board = part(outcome, Kind.BOARD);
		assertEquals(Match.SPEC_FOUND, board.match());
		assertEquals("AM4", board.spec().get("socket"));
		assertEquals("DDR4", board.spec().get("ramType"));
		assertTrue(board.spec().containsKey("formFactor"));
		assertNull(board.spec().get("formFactor"));
		assertEquals(Map.of("ramType", "DDR4", "totalGb", 16), part(outcome, Kind.RAM).spec());
		assertEquals(Match.PICK_PRODUCT, part(outcome, Kind.GPU).match());
		assertTrue(outcome.notices().isEmpty(), outcome.notices().toString());
	}

	@Test
	void 그래픽카드_후보는_길이가_긴_순서이고_길이를_모르면_맨_뒤() {
		assertEquals(List.of(11L, 10L, 12L), ids(part(match(null, null, null, "NVIDIA GeForce RTX 5060", null), Kind.GPU)));
	}

	@Test
	void F_모델은_F_없는_CPU로_찾고_영상_디코더는_없다고_본다() {
		PartRead cpu = part(match("Intel(R) Core(TM) i5-10400F CPU @ 2.90GHz", null, null, null, null), Kind.CPU);
		assertEquals(Match.FOUND, cpu.match());
		assertEquals(List.of(3L), ids(cpu));
		assertEquals(Boolean.FALSE, cpu.has422Decode());
	}

	@Test
	void 판매_목록에_있는_F_CPU는_그대로_찾는다() {
		PartRead cpu = part(match("AMD Ryzen 5 7500F 6-Core Processor", null, null, null, null), Kind.CPU);
		assertEquals(List.of(1L), ids(cpu));
		assertNull(cpu.has422Decode());
	}

	@Test
	void LGA1700은_보드_이름에_D4가_있으면_DDR4_없으면_모름() {
		String cpu = "Intel(R) Core(TM) i7-14700K";
		assertEquals("DDR4", part(match(cpu, "ASUSTeK COMPUTER INC. PRIME B760M-A D4", "32GB", null, null), Kind.RAM).spec()
			.get("ramType"));
		assertNull(part(match(cpu, "ASUSTeK COMPUTER INC. PRIME Z790-P", "32GB", null, null), Kind.RAM).spec().get("ramType"));
	}

	@Test
	void CPU가_목록에_없으면_보드_칩셋으로_램_종류를_정하고_CPU는_목록에_없음_안내() {
		ReadOutcome outcome = match("AMD Ryzen 7 5700X3D", "Gigabyte Technology Co., Ltd. B450M DS3H", "16GB", null, null);
		assertEquals(Match.NOT_IN_LIST, part(outcome, Kind.CPU).match());
		assertEquals("DDR4", part(outcome, Kind.RAM).spec().get("ramType"));
		assertTrue(outcome.notices()
			.stream()
			.anyMatch(n -> n.code().equals("NOT_IN_LIST") && n.kind() == Kind.CPU && n.next().equals("ENTER_SPEC")));
	}

	@Test
	void 칩셋을_모르는_보드는_목록에_없음() {
		ReadOutcome outcome = match(null, "SAMSUNG ELECTRONICS CO., LTD. DM500T7A", "8GB", null, null);
		assertEquals(Match.NOT_IN_LIST, part(outcome, Kind.BOARD).match());
	}

	@Test
	void 메모리만_다른_판매_칩셋은_전용_메모리로_구분하고_판매에_없는_메모리는_가진_부품용에서_찾는다() {
		assertEquals(List.of(13L), ids(part(match(null, null, null, "NVIDIA GeForce RTX 5060 Ti", 16.0), Kind.GPU)));
		PartRead eight = part(match(null, null, null, "NVIDIA GeForce RTX 5060 Ti", 8.0), Kind.GPU);
		assertEquals(Match.FOUND, eight.match());
		assertEquals(List.of(20L), ids(eight));
	}

	@Test
	void 구형은_고르지_않고_메모리만_다르면_전용_메모리로_모르면_고르게_한다() {
		PartRead rtx2070 = part(match(null, null, null, "NVIDIA GeForce RTX 2070", 8.0), Kind.GPU);
		assertEquals(Match.FOUND, rtx2070.match());
		assertEquals(List.of(23L), ids(rtx2070));
		assertEquals(List.of(22L), ids(part(match(null, null, null, "Radeon RX 570 Series", 8.0), Kind.GPU)));
		PartRead unknownMemory = part(match(null, null, null, "Radeon RX 570 Series", null), Kind.GPU);
		assertEquals(Match.PICK_PRODUCT, unknownMemory.match());
		assertEquals(2, unknownMemory.candidates().size());
	}

	@Test
	void 내장_그래픽만_있으면_INTEGRATED_안내는_없다() {
		ReadOutcome outcome = new PartMatcher(CATALOG)
			.match(new ReadText(null, null, null, "Intel(R) UHD Graphics 630", true, null));
		PartRead gpu = part(outcome, Kind.GPU);
		assertEquals(Match.INTEGRATED, gpu.match());
		assertEquals("Intel(R) UHD Graphics 630", gpu.readText());
		assertTrue(gpu.candidates().isEmpty());
		assertTrue(outcome.notices().stream().noneMatch(n -> n.kind() == Kind.GPU));
	}

	@Test
	void 못_읽은_칸은_그_종류로_UNREADABLE_안내() {
		ReadOutcome outcome = match(null, null, null, null, null);
		assertEquals(4, outcome.notices().size());
		assertTrue(outcome.notices().stream().allMatch(n -> n.code().equals("UNREADABLE") && n.next().equals("RETAKE")));
	}

	@Test
	void 읽은_직후에는_제품_고르기_안내를_주지_않는다() {
		assertTrue(match(null, null, null, "NVIDIA GeForce RTX 5060", null).notices()
			.stream()
			.noneMatch(n -> n.code().equals("PICK_PRODUCT")));
	}

	@Test
	void 이름_조각() {
		assertEquals(new PartMatcher.CpuKey("ultra", "250kplus"),
				PartMatcher.cpuKey("Intel(R) Core(TM) Ultra 5 250K Plus"));
		assertEquals(new PartMatcher.CpuKey("core", "12400"), PartMatcher.cpuKey("Intel Core i5-12400"));
		assertEquals("LGA1151", PartMatcher.boardSocket("ASUSTeK COMPUTER INC. H110M-K"));
		assertEquals("rtx 5060 ti", PartMatcher.chipKey("NVIDIA GeForce RTX 5060 Ti 16GB", false));
	}

}
