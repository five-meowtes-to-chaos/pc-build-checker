package com.fivemeowtes.pcbuild.owned.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Gemini 답에서 4칸 고르기와 노트북 찾기 (own2-gemini-read.md 4절). */
class ScreenReadTests {

	static ScreenRead read(String role, String installedRam, List<String> gpus, String header, String dedicated,
			String memoryHeader, String formFactor) {
		return new ScreenRead(true, "AMD Ryzen 5 5600 6-Core Processor", "Micro-Star International Co., Ltd.",
				"B550M PRO-VDH WIFI (MS-7C95)", role, installedRam, true, gpus, header, dedicated, memoryHeader, formFactor);
	}

	@Test
	void 잘린_이름은_빼고_외장_그래픽카드를_고르고_전용_메모리_전체를_읽는다() {
		ReadText text = read("데스크톱", "16.0GB", List.of("AMD Radeon(TM) Graphics", "NVIDIA GeForce R..."),
				"NVIDIA GeForce RTX 5060 Ti", "1.2/8.0GB", null, null).readText();
		assertEquals("NVIDIA GeForce RTX 5060 Ti", text.gpu());
		assertFalse(text.integratedOnly());
		assertEquals(8.0, text.gpuMemoryGb());
		assertEquals("Micro-Star International Co., Ltd. B550M PRO-VDH WIFI (MS-7C95)", text.board());
	}

	@Test
	void 내장_그래픽만_있으면_그_이름과_integratedOnly() {
		ReadText text = read("데스크톱", "8.0GB", List.of("Intel(R) UHD Graphics 630"), null, "0.5GB", null, null)
			.readText();
		assertEquals("Intel(R) UHD Graphics 630", text.gpu());
		assertTrue(text.integratedOnly());
		assertNull(text.gpuMemoryGb());
	}

	@Test
	void 설치된_램이_없으면_메모리_머리글을_쓰되_사용량은_램으로_읽지_않는다() {
		assertEquals("16.0GB DDR4", read("데스크톱", null, List.of(), null, null, "16.0GB DDR4", null).readText().ram());
		assertNull(read("데스크톱", null, List.of(), null, null, "8.0/31.4GB", null).readText().ram());
	}

	@Test
	void 모바일_칩_행_Laptop_중_하나라도_보이면_노트북() {
		assertTrue(read("모바일", "16GB", List.of(), null, null, null, null).isLaptop());
		assertTrue(read("데스크톱", "16GB", List.of(), null, null, null, "칩 행").isLaptop());
		assertTrue(read("Desktop", "16GB", List.of("NVIDIA GeForce RTX 4060 Laptop GPU"), null, null, null, null).isLaptop());
		assertFalse(read("데스크톱", "16GB", List.of("NVIDIA GeForce RTX 4060"), null, null, null, "DIMM").isLaptop());
	}

	@Test
	void 두_그림_다_못_읽었으면_다시_읽을_대상() {
		assertTrue(new ScreenRead(false, null, null, null, null, null, false, null, null, null, null, null).isUnreadable());
		assertFalse(read("데스크톱", "16GB", List.of(), null, null, null, null).isUnreadable());
	}

}
