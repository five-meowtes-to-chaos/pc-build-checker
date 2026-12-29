package com.fivemeowtes.pcbuild;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

/**
 * AI 설명 API (API 초안 3-6). 키를 비워서 Gemini를 부르지 않는다.
 * 서비스가 직접 여는 읽기 트랜잭션을 시험하려고 시험 쪽에서는 트랜잭션을 열지 않는다. 견적마다 새로 만들어서 서로 섞이지 않는다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "gemini.api-key=")
@AutoConfigureMockMvc
class ExplanationApiTests {

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void Gemini가_답하지_않으면_503이고_견적은_그대로다() {
		String code = newBuild();
		MvcTestResult result = mvc.post().uri("/api/builds/{code}/explanation", code).exchange();
		assertThat(result).hasStatus(503);
		assertThat(read(result, "$.error")).isEqualTo("AI_UNAVAILABLE");
		assertThat(mvc.get().uri("/api/builds/{code}", code).exchange()).hasStatusOk();
		assertThat(jdbc.queryForObject(
				"SELECT COUNT(*) FROM ai_explanation e JOIN build b ON b.id = e.build_id WHERE b.code = ?", Integer.class,
				code)).isZero();
	}

	@Test
	void 같은_번호의_설명이_있으면_Gemini_없이_주고_견적_읽기에도_붙는다() {
		String code = newBuild();
		jdbc.update("INSERT INTO ai_explanation (build_id, revision, body, model, fact_ok, mismatches, created_at) "
				+ "SELECT id, revision, '저장된 설명', '시험 모델', TRUE, NULL, NOW() FROM build WHERE code = ?", code);
		MvcTestResult result = mvc.post().uri("/api/builds/{code}/explanation", code).exchange();
		assertThat(result).hasStatusOk();
		assertThat(read(result, "$.body")).isEqualTo("저장된 설명");
		assertThat(read(result, "$.factOk")).isEqualTo(true);
		assertThat(read(mvc.get().uri("/api/builds/{code}", code).exchange(), "$.explanation.body")).isEqualTo("저장된 설명");
	}

	@Test
	void 숨긴_설명은_body가_null이다() {
		String code = newBuild();
		jdbc.update("INSERT INTO ai_explanation (build_id, revision, body, model, fact_ok, mismatches, created_at) "
				+ "SELECT id, revision, NULL, '시험 모델', FALSE, '[{\"type\":\"MONEY\",\"text\":\"290만 원\"}]', NOW() FROM build WHERE code = ?",
				code);
		MvcTestResult result = mvc.post().uri("/api/builds/{code}/explanation", code).exchange();
		assertThat(result).hasStatusOk();
		assertThat(read(result, "$.body")).isNull();
		assertThat(read(result, "$.factOk")).isEqualTo(false);
	}

	@Test
	void 없는_견적이면_404() {
		MvcTestResult result = mvc.post().uri("/api/builds/{code}/explanation", "nothing000").exchange();
		assertThat(result).hasStatus(404);
		assertThat(read(result, "$.error")).isEqualTo("NOT_FOUND");
	}

	String newBuild() {
		return (String) read(mvc.post().uri("/api/builds").exchange(), "$.code");
	}

	static Object read(MvcTestResult result, String path) {
		return JsonPath.read(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8), path);
	}

}
