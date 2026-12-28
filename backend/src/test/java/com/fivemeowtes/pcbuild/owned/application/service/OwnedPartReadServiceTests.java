package com.fivemeowtes.pcbuild.owned.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.owned.application.command.ReadOwnedPartsCommand;
import com.fivemeowtes.pcbuild.owned.application.command.ReadOwnedPartsCommand.Image;
import com.fivemeowtes.pcbuild.owned.application.port.ScreenshotReaderPort;
import com.fivemeowtes.pcbuild.owned.application.usecase.OwnedPartsView;
import com.fivemeowtes.pcbuild.owned.domain.model.KnownPart;
import com.fivemeowtes.pcbuild.owned.domain.model.ScreenRead;

/** 다시 읽기(P18)와 안내. Gemini와 DB 대신 가짜 Port로 돈다. */
class OwnedPartReadServiceTests {

	static final Image PNG = new Image(new byte[] { 1, 2, 3 }, "image/png");

	static final ReadOwnedPartsCommand COMMAND = new ReadOwnedPartsCommand(PNG, PNG);

	static final ScreenRead DESKTOP = new ScreenRead(true, "AMD Ryzen 5 5600 6-Core Processor",
			"Micro-Star International Co., Ltd.", "B550M PRO-VDH WIFI", "데스크톱", "16.0GB", true,
			List.of("NVIDIA GeForce RTX 2070"), null, "1.0/8.0GB", null, "DIMM");

	static final ScreenRead BLANK = new ScreenRead(false, null, null, null, null, null, false, null, null, null, null, null);

	static final List<KnownPart> CATALOG = List.of(new KnownPart(2, Kind.CPU, "AMD 라이젠5 5600", false, "AM4", null, null),
			new KnownPart(23, Kind.GPU, "RTX 2070 8GB", false, null, "RTX 2070", null));

	/** 차례대로 답한다. null이면 실패하고, 답이 떨어지면 계속 실패한다 */
	static class FakeReader implements ScreenshotReaderPort {

		final List<ScreenRead> answers;

		int calls;

		FakeReader(ScreenRead... answers) {
			this.answers = Arrays.asList(answers);
		}

		@Override
		public ScreenRead read(Image systemInfo, Image taskManager) {
			ScreenRead next = calls < answers.size() ? answers.get(calls) : null;
			calls++;
			if (next == null) {
				throw new ReadFailedException("시험용 실패", null);
			}
			return next;
		}

	}

	static OwnedPartsView read(FakeReader reader) {
		return new OwnedPartReadService(reader, () -> CATALOG).read(COMMAND);
	}

	@Test
	void 한_번에_읽으면_한_번만_부른다() {
		FakeReader reader = new FakeReader(DESKTOP);
		OwnedPartsView view = read(reader);
		assertEquals(1, reader.calls);
		assertEquals("DESKTOP", view.device());
		assertEquals(List.of("FOUND", "SPEC_FOUND", "SPEC_FOUND", "FOUND"),
				view.parts().stream().map(OwnedPartsView.PartView::match).toList());
		assertTrue(view.notices().isEmpty());
	}

	@Test
	void 실패하면_한_번_다시_읽는다() {
		FakeReader reader = new FakeReader((ScreenRead) null, DESKTOP);
		assertEquals("DESKTOP", read(reader).device());
		assertEquals(2, reader.calls);
	}

	@Test
	void 두_번_다_실패하면_AI_LIMIT_안내로_답한다() {
		FakeReader reader = new FakeReader((ScreenRead) null, (ScreenRead) null);
		OwnedPartsView view = read(reader);
		assertEquals(2, reader.calls);
		assertTrue(view.parts().isEmpty());
		assertEquals("AI_LIMIT", view.notices().get(0).code());
		assertEquals("PICK_PART", view.notices().get(0).next());
	}

	@Test
	void 다시_읽어도_못_읽으면_UNREADABLE_안내() {
		FakeReader reader = new FakeReader(BLANK, BLANK);
		OwnedPartsView view = read(reader);
		assertEquals(2, reader.calls);
		assertEquals("UNREADABLE", view.notices().get(0).code());
		assertEquals(null, view.notices().get(0).kind());
		assertEquals("RETAKE", view.notices().get(0).next());
	}

	@Test
	void 노트북이면_부품_없이_LAPTOP_안내() {
		ScreenRead laptop = new ScreenRead(true, "Intel(R) Core(TM) i7-12700H", null, null, "모바일", "16GB", true,
				List.of("NVIDIA GeForce RTX 3060 Laptop GPU"), null, null, null, null);
		OwnedPartsView view = read(new FakeReader(laptop));
		assertEquals("LAPTOP", view.device());
		assertTrue(view.parts().isEmpty());
		assertEquals("STOP", view.notices().get(0).next());
	}

	@Test
	void 그림이_빠지면_400() {
		ReadOwnedPartsCommand missing = new ReadOwnedPartsCommand(PNG, new Image(new byte[0], "image/png"));
		DomainException e = assertThrows(DomainException.class,
				() -> new OwnedPartReadService(new FakeReader(DESKTOP), () -> CATALOG).read(missing));
		assertEquals(DomainException.Type.BAD_INPUT, e.type());
	}

}
