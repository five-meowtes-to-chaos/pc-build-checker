package com.fivemeowtes.pcbuild.owned.application.port;

import com.fivemeowtes.pcbuild.owned.application.command.ReadOwnedPartsCommand.Image;
import com.fivemeowtes.pcbuild.owned.domain.model.ScreenRead;

/**
 * 외부 시스템(Gemini)에 바라는 것: "그림 2장에서 이 칸들을 그대로 옮겨 적어 달라".
 * 구현: infrastructure.gateway.GeminiScreenshotReader. 다른 AI로 바꿀 때는 어댑터만 새로 만든다.
 */
public interface ScreenshotReaderPort {

	/** @throws ReadFailedException 한도 초과, 응답 없음, 답의 모양이 틀림, 키가 없음 */
	ScreenRead read(Image systemInfo, Image taskManager);

	/** 읽기를 끝내지 못함. 서비스는 한 번 다시 읽고, 또 실패하면 AI_LIMIT 안내를 준다 (05 P18). */
	class ReadFailedException extends RuntimeException {

		public ReadFailedException(String reason, Throwable cause) {
			super(reason, cause);
		}

	}

}
