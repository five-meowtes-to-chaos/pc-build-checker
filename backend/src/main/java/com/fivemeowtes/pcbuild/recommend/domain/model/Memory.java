package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;

/** 견적에 넣는 램과 저장장치. 그래픽카드 등급마다 정한 01 5-1 "나머지 부품 기본값 표"를 따른다. */
record Memory(int gb, int speedMhz, int storageGb, boolean isLowered) {

	private static final int MAX_SSD_GB = 2000;

	static Memory basic(String gpuTier) {
		return switch (gpuTier) {
			case "입문" -> new Memory(16, 5600, 1000, false);
			case "보급" -> new Memory(32, 5600, 1000, false);
			case "최상급" -> new Memory(64, 6000, 2000, false);
			default -> new Memory(32, 6000, 1000, false);
		};
	}

	/**
	 * 영상 편집과 로컬 AI용. 저장장치를 1TB 더하고, 램은 등급 기본값과 작업에 필요한 용량 중 큰 쪽을 쓴다.
	 * 파는 64GB는 6000뿐이다.
	 */
	static Memory forWork(String gpuTier, int neededRamGb) {
		Memory basic = basic(gpuTier);
		int gb = Math.max(basic.gb(), neededRamGb);
		return new Memory(gb, gb == 64 ? 6000 : basic.speedMhz(), basic.storageGb() + 1000, false);
	}

	/** 예산이 모자랄 때 한 단계 낮춘 작업용 램. 따로 필요한 용량이 없는 로컬 AI와 더 낮출 램이 없는 16GB는 null */
	static Memory loweredForWork(String gpuTier, int neededRamGb) {
		Memory full = forWork(gpuTier, neededRamGb);
		if (neededRamGb == 0 || full.gb() == 16) return null;
		int gb = full.gb() / 2;
		return new Memory(gb, gb == 16 ? 5600 : basic(gpuTier).speedMhz(), full.storageGb(), true);
	}

	/** SSD마다의 용량. 파는 SSD는 2TB까지라 3TB는 두 개로 나눈다 */
	List<Integer> ssds() {
		return storageGb <= MAX_SSD_GB ? List.of(storageGb) : List.of(MAX_SSD_GB, storageGb - MAX_SSD_GB);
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
