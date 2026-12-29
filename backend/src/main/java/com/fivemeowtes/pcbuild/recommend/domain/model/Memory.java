package com.fivemeowtes.pcbuild.recommend.domain.model;

/** 그래픽카드 등급마다 기본으로 넣는 램과 저장장치. 01 5-1 "나머지 부품 기본값 표"의 게임용 값이다. */
record Memory(int gb, int speedMhz, int storageGb, boolean isLowered) {

	static Memory basic(String gpuTier) {
		return switch (gpuTier) {
			case "입문" -> new Memory(16, 5600, 1000, false);
			case "보급" -> new Memory(32, 5600, 1000, false);
			case "최상급" -> new Memory(64, 6000, 2000, false);
			default -> new Memory(32, 6000, 1000, false);
		};
	}

	/** 예산이 모자랄 때 낮춘 램. 보급과 최상급만 낮추고, 다른 등급은 null */
	static Memory lowered(String gpuTier) {
		return switch (gpuTier) {
			case "보급" -> new Memory(16, 5600, 1000, true);
			case "최상급" -> new Memory(32, 6000, 2000, true);
			default -> null;
		};
	}

}
