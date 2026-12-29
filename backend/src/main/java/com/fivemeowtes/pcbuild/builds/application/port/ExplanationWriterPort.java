package com.fivemeowtes.pcbuild.builds.application.port;

import java.util.List;

import com.fivemeowtes.pcbuild.builds.domain.model.ExplanationFacts;
import com.fivemeowtes.pcbuild.builds.domain.model.FactChecker;

/** 견적 설명 문장을 써 주는 AI (지금은 Gemini) */
public interface ExplanationWriterPort {

	/** @param model 쓴 모델 이름. 기록에 남긴다 */
	record Written(String body, String model) {
	}

	/**
	 * @param mistakes 앞서 쓴 글에서 틀린 것. 처음 쓸 때는 빈 목록
	 * @throws WriteFailedException 한도를 넘었거나 답이 없을 때
	 */
	Written write(ExplanationFacts facts, List<FactChecker.Mismatch> mistakes);

	class WriteFailedException extends RuntimeException {

		public WriteFailedException(String message, Throwable cause) {
			super(message, cause);
		}

	}

}
