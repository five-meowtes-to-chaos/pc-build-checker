package com.fivemeowtes.pcbuild.builds.infrastructure.gateway;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.builds.domain.model.ExplanationFacts;

import tools.jackson.databind.json.JsonMapper;

/** Gemini에 보내는 글만 본다. Gemini는 부르지 않는다. */
class GeminiExplanationWriterTests {

	final GeminiExplanationWriter writer = new GeminiExplanationWriter(JsonMapper.builder().build(), "", "시험 모델", 1);

	/** 코드를 보내면 설명에 "PASS 통과"처럼 섞여 나온다 */
	@Test
	void 판정은_코드가_아니라_우리말로_보낸다() {
		ExplanationFacts.Issue issue = new ExplanationFacts.Issue("WARN", "램 용량을 확인해 주세요", null, null, null, null, List.of());
		String prompt = writer.prompt(new ExplanationFacts(null, null, 2_880_000, List.of(), "FAIL", List.of(issue), null), List.of());
		assertTrue(prompt.contains("\"verdict\":\"불가\""));
		assertTrue(prompt.contains("\"verdict\":\"주의\""));
		for (String code : List.of("PASS", "WARN", "FAIL")) {
			assertFalse(prompt.contains(code), code);
		}
	}

	/** 이유 없이 "주의"라고만 쓰면 램 추천인데도 부품이 부딪히는 것으로 읽힌다 (12/31 예행연습 T034, T048) */
	@Test
	void 주의나_불가이면_이유를_같이_쓰게_한다() {
		String message = "이 그래픽카드에는 램 32GB를 추천해요. 지금 16GB";
		ExplanationFacts.Issue issue = new ExplanationFacts.Issue("WARN", message, null, null, null, null, List.of());
		String prompt = writer.prompt(new ExplanationFacts(null, null, 0, List.of(), "WARN", List.of(issue), null), List.of());
		assertTrue(prompt.contains("이유 없이 판정만 쓰지 마"));
		assertTrue(prompt.contains(message));
	}

	@Test
	void 조건은_화면에서_고르는_말로_보낸다() {
		Map<String, Object> conditions = Map.of("purpose", "LOCAL_AI", "localAi", Map.of("runsLocally", true, "task", "ADVANCED"));
		String prompt = writer.prompt(new ExplanationFacts(conditions, null, 0, List.of(), "PASS", List.of(), null), List.of());
		assertTrue(prompt.contains("\"purpose\":\"로컬 AI\""));
		assertTrue(prompt.contains("\"task\":\"고급 대화·코딩\""));
		assertTrue(prompt.contains("\"runsLocally\":true"));
	}

	@Test
	void 판정이_없는_견적도_보낼_수_있다() {
		String prompt = writer.prompt(new ExplanationFacts(null, null, 0, List.of(), null, List.of(), null), List.of());
		assertTrue(prompt.contains("\"verdict\":null"));
	}

}
