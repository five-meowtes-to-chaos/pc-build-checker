package com.fivemeowtes.pcbuild.owned.domain.model;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 스크린샷 읽기의 답 (API 초안 v0.3 3-9). 저장하지 않는다.
 *
 * @param device DESKTOP 또는 LAPTOP
 */
public record ReadOutcome(String device, List<PartRead> parts, List<Notice> notices) {

	/**
	 * 한 칸의 결과.
	 *
	 * @param spec         SPEC_FOUND일 때 판정할 규격 (보드: socket·ramType·formFactor, 램: ramType·totalGb). 아니면 null
	 * @param has422Decode F 모델 CPU를 F 없는 같은 모델로 찾았을 때만 false. 아니면 null
	 */
	public record PartRead(Kind kind, String readText, Match match, List<Candidate> candidates, Map<String, Object> spec,
			Boolean has422Decode) {
	}

	public record Candidate(long partId, String name) {
	}

	/**
	 * 화면이 보고 안내할 것.
	 *
	 * @param kind 일부만 못 읽었으면 그 종류, 전부면 null
	 */
	public record Notice(String code, Kind kind, String message, String next) {
	}

	/** 노트북 (05 P8, s4 경우 1) */
	public static ReadOutcome laptop() {
		return new ReadOutcome("LAPTOP", List.of(),
				List.of(new Notice("LAPTOP", null, "노트북은 부품을 바꾸기 어려워 판정 대상이 아니에요", "STOP")));
	}

	/** 다시 읽어도 그림에서 부품을 못 찾음 (P18, s4 경우 2) */
	public static ReadOutcome unreadable() {
		return new ReadOutcome("DESKTOP", List.of(), List.of(new Notice("UNREADABLE", null, "스크린샷을 읽지 못했어요", "RETAKE")));
	}

	/** Gemini 한도를 넘었거나 응답 없음. 다시 시도한 뒤에 준다 (P18, s4 경우 2-1) */
	public static ReadOutcome aiLimit() {
		return new ReadOutcome("DESKTOP", List.of(), List.of(new Notice("AI_LIMIT", null, "스크린샷을 읽지 못했어요", "PICK_PART")));
	}

}
