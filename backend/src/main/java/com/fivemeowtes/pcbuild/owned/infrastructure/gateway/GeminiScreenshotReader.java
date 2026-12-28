package com.fivemeowtes.pcbuild.owned.infrastructure.gateway;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fivemeowtes.pcbuild.owned.application.command.ReadOwnedPartsCommand.Image;
import com.fivemeowtes.pcbuild.owned.application.port.ScreenshotReaderPort;
import com.fivemeowtes.pcbuild.owned.domain.model.ScreenRead;

/**
 * Gemini로 그림 2장을 읽는다. 프롬프트와 답의 모양은 문서 레포 own2-gemini-read.md 3절 (시험 120칸 중 120칸).
 * 키는 환경 변수 GEMINI_API_KEY로만 받는다. 코드 · 채팅 · 레포에 적지 않는다 (12/24 PM).
 * 그림은 보내기만 하고 저장하거나 로그에 남기지 않는다 (05 P16).
 */
@Component
class GeminiScreenshotReader implements ScreenshotReaderPort {

	private static final String URL = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent";

	static final String PROMPT = """
			You are reading two Windows screenshots. Copy text exactly as shown. Do not guess, translate, or fix spelling.

			Image 1 is System Information (msinfo32), Image 2 is Task Manager > Performance.
			The system name and user name may be hidden with a box. Ignore hidden areas.

			From Image 1, copy the value of these rows (Korean or English label):
			- processor: "프로세서" / "Processor"
			- baseboardManufacturer: "기본 보드 제조업체" or "베이스보드 제조업체" / "BaseBoard Manufacturer"
			- baseboardProduct: "기본 보드 제품" or "베이스보드 제품" / "BaseBoard Product"
			  (Use the BaseBoard rows, NOT "시스템 모델" / "System Model".)
			- platformRole: "플랫폼 역할" / "Platform Role"
			- installedRam: "설치된 실제 메모리(RAM)" / "Installed Physical Memory (RAM)"

			From Image 2, copy:
			- headerGpuName: the GPU name written large at the top right of the GPU page (this is the full name)
			- dedicatedGpuMemory: the "전용 GPU 메모리" / "Dedicated GPU memory" value on the GPU page, as shown (e.g. "1.2/8.0GB")
			- every GPU shown in the left list: its label (e.g. "GPU 0") and name
			  (The left list often cuts long names with "..." — copy them as shown, do not complete them.)
			- memory, only if the Memory page is visible: the total with type in the header (e.g. "16.0GB DDR4"),
			  speed, and form factor ("폼 팩터" / "Form factor", e.g. "DIMM", "SODIMM", "칩 행" / "Row of chips")

			Rules:
			- If a row is not visible or not readable, use null. Never invent a value.
			- Set readable to false for an image that is not the expected window or is too blurry to read any row.
			- Return only JSON that matches the schema.""";

	private final RestClient client;

	private final String apiKey;

	private final String model;

	private final JsonParser json = JsonParserFactory.getJsonParser();

	GeminiScreenshotReader(@Value("${gemini.api-key:}") String apiKey,
			@Value("${gemini.model:gemini-3.5-flash-lite}") String model,
			@Value("${gemini.timeout-seconds:15}") int timeoutSeconds) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(Duration.ofSeconds(timeoutSeconds));
		factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));
		this.client = RestClient.builder().requestFactory(factory).build();
		this.apiKey = apiKey;
		this.model = model;
	}

	@Override
	public ScreenRead read(Image systemInfo, Image taskManager) {
		if (apiKey == null || apiKey.isBlank()) {
			throw new ReadFailedException("GEMINI_API_KEY가 없어요", null);
		}
		try {
			String body = client.post()
				.uri(URL, model)
				.header("x-goog-api-key", apiKey)
				.contentType(MediaType.APPLICATION_JSON)
				.body(request(systemInfo, taskManager))
				.retrieve()
				.body(String.class);
			return toScreenRead(answerText(body));
		} catch (RestClientException | IllegalArgumentException e) {
			throw new ReadFailedException("Gemini에서 답을 받지 못했어요", e);
		}
	}

	private static Map<String, Object> request(Image systemInfo, Image taskManager) {
		return Map.of("contents",
				List.of(Map.of("role", "user", "parts",
						List.of(Map.of("text", PROMPT), image(systemInfo), image(taskManager)))),
				"generationConfig", Map.of("responseMimeType", "application/json", "responseSchema", SCHEMA));
	}

	private static Map<String, Object> image(Image screenshot) {
		String type = screenshot.mediaType() == null || screenshot.mediaType().isBlank() ? "image/png"
				: screenshot.mediaType();
		return Map.of("inline_data", Map.of("mime_type", type, "data", Base64.getEncoder().encodeToString(screenshot.data())));
	}

	/** candidates[0].content.parts[0].text */
	private String answerText(String body) {
		if (body == null) {
			throw new IllegalArgumentException("답이 비어 있어요");
		}
		Map<String, Object> first = map(first(json.parseMap(body).get("candidates")));
		return text(map(first(map(first.get("content")).get("parts"))), "text");
	}

	/** 답의 모양이 다르면 IllegalArgumentException → 읽기 실패로 본다 */
	ScreenRead toScreenRead(String text) {
		if (text == null) {
			throw new IllegalArgumentException("답이 비어 있어요");
		}
		Map<String, Object> read = json.parseMap(text);
		Map<String, Object> system = map(read.get("systemInfo"));
		Map<String, Object> task = map(read.get("taskManager"));
		List<String> gpus = task.get("gpus") instanceof List<?> list
				? list.stream().map(gpu -> text(map(gpu), "name")).toList() : List.of();
		return new ScreenRead(Boolean.TRUE.equals(system.get("readable")), text(system, "processor"),
				text(system, "baseboardManufacturer"), text(system, "baseboardProduct"), text(system, "platformRole"),
				text(system, "installedRam"), Boolean.TRUE.equals(task.get("readable")), gpus, text(task, "headerGpuName"),
				text(task, "dedicatedGpuMemory"), text(task, "memoryHeader"), text(task, "memoryFormFactor"));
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

	private static String text(Map<String, Object> map, String key) {
		Object value = map.get(key);
		return value == null ? null : value.toString();
	}

	private static Map<String, Object> nullable() {
		return Map.of("type", "STRING", "nullable", true);
	}

	/** Gemini가 이 모양으로만 답하게 한다 (own2-gemini-read.md 3절) */
	private static final Map<String, Object> SCHEMA = Map.of("type", "OBJECT", "properties",
			Map.of("systemInfo",
					Map.of("type", "OBJECT", "properties",
							Map.of("readable", Map.of("type", "BOOLEAN"), "processor", nullable(), "baseboardManufacturer",
									nullable(), "baseboardProduct", nullable(), "platformRole", nullable(), "installedRam",
									nullable()),
							"required",
							List.of("readable", "processor", "baseboardManufacturer", "baseboardProduct", "platformRole",
									"installedRam")),
					"taskManager",
					Map.of("type", "OBJECT", "properties",
							Map.of("readable", Map.of("type", "BOOLEAN"), "gpus",
									Map.of("type", "ARRAY", "items",
											Map.of("type", "OBJECT", "properties",
													Map.of("label", nullable(), "name", Map.of("type", "STRING")), "required",
													List.of("name"))),
									"headerGpuName", nullable(), "dedicatedGpuMemory", nullable(), "memoryHeader", nullable(),
									"memorySpeed", nullable(), "memoryFormFactor", nullable()),
							"required",
							List.of("readable", "headerGpuName", "dedicatedGpuMemory", "gpus", "memoryHeader", "memorySpeed",
									"memoryFormFactor"))),
			"required", List.of("systemInfo", "taskManager"));

}
