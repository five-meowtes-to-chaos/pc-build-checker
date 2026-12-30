package com.fivemeowtes.pcbuild.recommend.domain.model;

/**
 * 로컬 AI로 하고 싶은 일 (API 초안 3-1 localAi.task). 4비트 양자화 기준 모델 파일에 여유를 더한 그래픽카드 메모리 문턱
 * (rec34-work-rules.md 2절 표).
 */
public enum AiTask {
	CHAT("대화·요약 비서", 8, 5.2), CODING("코딩 보조", 12, 9.3), ADVANCED("고급 대화·코딩", 24, 20.0), IMAGE("이미지 생성", 16, 12.0);

	private final String label;

	private final int neededVramGb;

	private final double modelFileGb;

	AiTask(String label, int neededVramGb, double modelFileGb) {
		this.label = label;
		this.neededVramGb = neededVramGb;
		this.modelFileGb = modelFileGb;
	}

	public String label() {
		return label;
	}

	public int neededVramGb() {
		return neededVramGb;
	}

	public double modelFileGb() {
		return modelFileGb;
	}

}
