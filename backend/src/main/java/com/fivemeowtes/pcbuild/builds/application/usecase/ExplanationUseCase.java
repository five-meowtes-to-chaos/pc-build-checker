package com.fivemeowtes.pcbuild.builds.application.usecase;

/** AI 설명 (API 초안 3-6) */
public interface ExplanationUseCase {

	/**
	 * 지금 번호(revision)의 설명. 있으면 저장된 것을 주고, 없으면 새로 쓴다.
	 * Gemini에 두 번 물어도 답이 없으면 503 AI_UNAVAILABLE이다. 이때는 저장하지 않아 다음에 다시 쓸 수 있다.
	 */
	ExplanationView explain(String code);

}
