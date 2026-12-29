package com.fivemeowtes.pcbuild.recommend.domain.model;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 바꿀 부품이 정해진 뒤 더 물을 것. 모양과 이름은 API 초안 3-9 notices와 같다. */
public record Question(String code, Kind kind, String message, String next) {

	static final Question RAM_TYPE = new Question("ASK_RAM_TYPE", Kind.RAM, "램 종류를 골라 주세요", "ASK_RAM_TYPE");

	static final Question BOARD_SIZE = new Question("ASK_BOARD_SIZE", Kind.BOARD, "보드 크기를 골라 주세요", "ASK_BOARD_SIZE");

	static final Question GPU_PRODUCT = new Question("PICK_PRODUCT", Kind.GPU, "내 제품을 골라 주세요. 모르면 가장 긴 제품으로 확인해요",
			"PICK_PRODUCT");

	/** @param topic 조사까지 붙인 이름. 예: "파워는" */
	static Question notInScreenshot(Kind kind, String topic) {
		return new Question("NOT_IN_SCREENSHOT", kind, topic + " 스크린샷에 나오지 않아요. 알면 골라 주세요", "PICK_PART");
	}

}
