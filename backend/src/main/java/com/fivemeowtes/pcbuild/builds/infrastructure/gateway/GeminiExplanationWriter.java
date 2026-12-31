package com.fivemeowtes.pcbuild.builds.infrastructure.gateway;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fivemeowtes.pcbuild.builds.application.port.ExplanationWriterPort;
import com.fivemeowtes.pcbuild.builds.domain.model.ExplanationFacts;
import com.fivemeowtes.pcbuild.builds.domain.model.FactChecker;

import tools.jackson.databind.json.JsonMapper;

/**
 * Gemini로 견적 설명 문장을 쓴다. 판정과 숫자는 규칙 코드가 정하고, Gemini는 문장만 쓴다 (01 7절).
 * 키는 환경 변수나 .env의 GEMINI_API_KEY로만 받는다. .env 값은 이름이 바뀌어 찾아지지 않아 직접 적는다. 코드 · 채팅 · 레포에 적지 않는다 (12/24 PM).
 */
@Component
class GeminiExplanationWriter implements ExplanationWriterPort {

	private static final String URL = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent";

	/** 성능 쪽은 "판정" 대신 "예상 성능"이라고 쓴다 (12/29 PM) */
	static final String PROMPT = """
			너는 PC 견적을 처음 사는 사람에게 설명하는 도우미야. 아래 JSON은 규칙 코드가 이미 정한 견적이야.
			이 견적이 왜 이렇게 짜였는지 한국어로 3~4문장, 300자 안으로 써 줘.

			지킬 것:
			- 모든 문장을 "~어요", "~이에요"처럼 해요체로 끝내. "~습니다"는 쓰지 마.
			- 읽는 사람이 누구인지 짐작해서 말하지 마. 인사 없이 견적 이야기부터 시작해.
			- 견적에 CPU와 그래픽카드가 있으면 두 부품의 모델 이름을 꼭 넣어. 이름이 길면 제조사 이름은 빼도 돼. 이름(name)이 null인 부품은 이름을 짐작하지 말고 빼.
			- 총액과 판정만 읽어 주지 말고 이렇게 고른 이유를 말해. performance에 값이 있으면 목표(target)를 넘는지, CPU와 그래픽카드 중 어느 쪽이 성능을 정하는지(bottleneck)로 설명해. 값이 없는 것은 말하지 마.
			- performance의 goal이 "목표에 모자라요"이면 모자란다는 말을 꼭 넣고, 목표를 넘거나 채웠다고 하지 마. requirements가 있으면 ok가 false인 것이 모자란 점이야. level이 "버거움"이면 "조금"이나 "다소"를 붙여 약하게 말하지 마.
			- performance에 notice가 있으면 그 뜻을 빠뜨리지 말고 전해.
			- 부품 이름, 가격, 숫자는 JSON에 있는 것만 써. 없는 부품이나 숫자를 지어내지 말고, 차이나 비율을 직접 계산해서 쓰지 마. 숫자는 한글로 풀지 말고 아라비아 숫자로 써.
			- 가격은 "286만 원"처럼 만 원 아래를 버려서만 써. 버렸다는 말은 쓰지 마. 총액(total)을 예산(budget)이라고 하지 마.
			- 간섭 판정(verdict)은 통과, 주의, 불가 중 하나야. 적힌 말 그대로 쓰고, 판정과 다른 말을 하지 마. "판정"은 간섭에만 쓰고 예상 성능에는 쓰지 마.
			- 간섭 판정이 주의나 불가이면 그 이유인 issues의 message를 빠뜨리지 말고 판정과 붙여서 전해. 이유 없이 판정만 쓰지 마.
			- performance가 null이면 프레임이나 성능 숫자를 말하지 마. 있으면 "예상 성능"이라고 불러.
			- 가진 부품(owned)은 새로 사지 않는 부품이야. 가격을 말하지 마.
			- JSON의 칸 이름이나 영어 코드 값은 글에 그대로 옮기지 말고 우리말로 풀어 써.
			- issues에 적힌 추천 말고는 다른 제품을 추천하거나 비교하지 마. 마크다운 없이 문장만 써.
			- JSON 모양으로만 답해.""";

	/** 코드를 그대로 넘기면 "PASS 통과"처럼 글에 섞여 나와서 화면에서 쓰는 말로 바꿔 넘긴다 */
	private static final Map<String, String> VERDICTS = Map.of("PASS", "통과", "WARN", "주의", "FAIL", "불가");

	/** 조건의 코드도 화면에서 고르는 말로 바꾼다. LOCAL_AI를 넘기면 "지역 인공지능"이라고 옮긴다 */
	private static final Map<String, String> CONDITIONS = Map.ofEntries(Map.entry("GAME", "게임"), Map.entry("VIDEO", "영상 편집"),
			Map.entry("LOCAL_AI", "로컬 AI"), Map.entry("FPS", "FPS 대전"), Map.entry("BATTLE_ROYALE", "배틀로얄"),
			Map.entry("AAA", "최신 대작"), Map.entry("STRATEGY", "전략·시뮬레이션"), Map.entry("LIGHT", "가벼운 온라인 게임"),
			Map.entry("UHD", "4K"), Map.entry("CUT", "컷 편집"), Map.entry("COLOR", "색보정"), Map.entry("CHAT", "대화·요약"),
			Map.entry("CODING", "코딩 보조"), Map.entry("ADVANCED", "고급 대화·코딩"), Map.entry("IMAGE", "이미지 생성"));

	private final RestClient client;

	private final String apiKey;

	private final String model;

	private final JsonMapper mapper;

	private final JsonParser parser = JsonParserFactory.getJsonParser();

	GeminiExplanationWriter(JsonMapper mapper, @Value("${gemini.api-key:${GEMINI_API_KEY:}}") String apiKey,
			@Value("${gemini.model:gemini-3.5-flash-lite}") String model,
			@Value("${gemini.timeout-seconds:15}") int timeoutSeconds) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(Duration.ofSeconds(timeoutSeconds));
		factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));
		this.client = RestClient.builder().requestFactory(factory).build();
		this.mapper = mapper;
		this.apiKey = apiKey;
		this.model = model;
	}

	@Override
	public Written write(ExplanationFacts facts, List<FactChecker.Mismatch> mistakes) {
		if (apiKey == null || apiKey.isBlank()) {
			throw new WriteFailedException("GEMINI_API_KEY가 없어요", null);
		}
		try {
			String body = client.post()
				.uri(URL, model)
				.header("x-goog-api-key", apiKey)
				.contentType(MediaType.APPLICATION_JSON)
				.body(request(prompt(facts, mistakes)))
				.retrieve()
				.body(String.class);
			return new Written(bodyOf(answerText(body)), model);
		}
		catch (RestClientException | IllegalArgumentException e) {
			throw new WriteFailedException("Gemini에서 답을 받지 못했어요", e);
		}
	}

	String prompt(ExplanationFacts facts, List<FactChecker.Mismatch> mistakes) {
		StringBuilder text = new StringBuilder(PROMPT).append("\n\n견적:\n").append(mapper.writeValueAsString(inKorean(facts)));
		if (!mistakes.isEmpty()) {
			// 다시 쓸 때는 앞 글에서 틀린 곳을 알려 준다 (05 P19)
			text.append("\n\n앞서 쓴 글에서 견적과 다른 곳이 있었어. 이것을 빼거나 고쳐서 다시 써 줘: ")
				.append(mistakes.stream().map(m -> m.type() + " \"" + m.text() + "\"").collect(Collectors.joining(", ")));
		}
		return text.toString();
	}

	/** 사실 대조는 원래 코드로 하므로 Gemini에 보내는 것만 바꾼다 */
	private static ExplanationFacts inKorean(ExplanationFacts facts) {
		List<ExplanationFacts.Issue> issues = facts.issues()
			.stream()
			.map(issue -> new ExplanationFacts.Issue(verdictOf(issue.verdict()), issue.message(), issue.actual(), issue.limit(),
					issue.over(), issue.unit(), issue.priceDiffs()))
			.toList();
		return new ExplanationFacts(conditionsOf(facts.conditions()), facts.budget(), facts.total(), facts.items(), verdictOf(facts.verdict()),
				issues, facts.performance());
	}

	private static Map<String, Object> conditionsOf(Map<?, ?> conditions) {
		if (conditions == null) {
			return null;
		}
		Map<String, Object> korean = new LinkedHashMap<>();
		conditions.forEach((name, value) -> korean.put(name.toString(), value instanceof Map<?, ?> inner ? conditionsOf(inner)
				: value instanceof String text ? CONDITIONS.getOrDefault(text, text) : value));
		return korean;
	}

	private static String verdictOf(String code) {
		return code == null ? null : VERDICTS.getOrDefault(code, code);
	}

	private static Map<String, Object> request(String prompt) {
		return Map.of("contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", prompt)))),
				"generationConfig",
				Map.of("responseMimeType", "application/json", "responseSchema",
						Map.of("type", "OBJECT", "properties", Map.of("body", Map.of("type", "STRING")), "required",
								List.of("body"))));
	}

	/** candidates[0].content.parts[0].text */
	private String answerText(String body) {
		if (body == null) {
			throw new IllegalArgumentException("답이 비어 있어요");
		}
		Map<String, Object> first = map(first(parser.parseMap(body).get("candidates")));
		Object text = map(first(map(first.get("content")).get("parts"))).get("text");
		if (text == null) {
			throw new IllegalArgumentException("답이 비어 있어요");
		}
		return text.toString();
	}

	/** {"body": "..."}. 모양이 다르면 IllegalArgumentException → 답이 없는 것으로 본다 */
	String bodyOf(String text) {
		Object body = parser.parseMap(text).get("body");
		if (body == null) {
			throw new IllegalArgumentException("body가 없어요");
		}
		return body.toString().strip();
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> map(Object value) {
		if (value instanceof Map<?, ?> map) {
			return (Map<String, Object>) map;
		}
		throw new IllegalArgumentException("답의 모양이 달라요");
	}

	private static Object first(Object value) {
		if (value instanceof List<?> list && !list.isEmpty()) {
			return list.get(0);
		}
		throw new IllegalArgumentException("답의 모양이 달라요");
	}

}
