package com.fivemeowtes.pcbuild;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

/** 레포의 결과 파일(accuracy/results.json)을 그대로 읽는다. 측정(1/12~14) 전이라 값이 비어 있다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AccuracyApiTests {

	@Autowired
	MockMvcTester mvc;

	@Test
	void 측정_전에는_목표와_시험_개수만_있고_값은_없다() {
		MvcTestResult result = mvc.get().uri("/api/accuracy").exchange();
		assertThat(result).hasStatusOk();
		assertThat(read(result, "$.measured")).isEqualTo(false);
		assertThat(read(result, "$.metrics[*].key")).isEqualTo(
				List.of("SCREENSHOT", "COMPATIBILITY", "PERFORMANCE", "EXPLANATION", "BUDGET"));
		assertThat(read(result, "$.metrics[0].target")).isEqualTo(90.0);
		assertThat(read(result, "$.metrics[0].cases")).isEqualTo(120);
		assertThat(read(result, "$.metrics[0].value")).isNull();
		assertThat(read(result, "$.metrics[3].details[0].key")).isEqualTo("FATAL");
		assertThat(read(result, "$.community.length()")).isEqualTo(5);
	}

	static Object read(MvcTestResult result, String path) {
		return JsonPath.read(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8), path);
	}

}
