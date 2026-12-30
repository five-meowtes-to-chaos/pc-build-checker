package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;

import com.fivemeowtes.pcbuild.recommend.domain.model.AiPerformance.Card;

/**
 * 영상 편집 예상 성능 (REC-3, rec34-work-rules.md 1절). 램과 그래픽카드 메모리가 둘 다 넘으면 쾌적, 하나 모자라면 가능, 둘 다 모자라면
 * 버거움이다. 4:2:2를 푸는 부품이 없으면 색보정만 한 단계 내린다 (05 P27).
 *
 * @param decoder 그래픽카드 메모리를 몰라 계산하지 않았으면 null
 * @param notice 예상 성능을 낮추지 않고 알려만 주는 문구. 없으면 null
 * @param fix 디코더가 있는 그래픽카드. 없으면 null
 */
public record VideoPerformance(Level level, List<Requirement> requirements, Decoder decoder, String notice, GpuFix fix) {

	static final String UNKNOWN_VRAM = "그래픽카드 메모리를 몰라 영상 편집 예상 성능을 계산하지 못했어요";

	static final String UNKNOWN_RAM = "램 용량을 몰라 영상 편집 예상 성능을 계산하지 못했어요";

	static final String TEN_BIT = "카메라로 찍은 10비트 4:2:2 영상은 재생이 끊길 수 있어요";

	static final String H264 = "카메라로 찍은 H.264 4:2:2 영상은 재생이 끊길 수 있어요";

	private static final int SMALLEST_RTX_50_GB = 8;

	/**
	 * @param ramGb 시스템 램 전체. 모르면 null
	 * @param vramGb 그래픽카드 메모리. 목록 밖 그래픽카드라 모르면 null. 둘 다 모르면 그래픽카드 메모리 문구가 나온다
	 * @param selling 바꿀 카드를 찾을 목록. 안 붙이려면 빈 목록 (API 초안 3-7)
	 */
	public static VideoPerformance judge(Resolution resolution, VideoWork work, Integer ramGb, Integer vramGb, String cpuName,
			String gpuName, List<Card> selling) {
		int neededRam = neededRam(resolution, work);
		int neededVram = neededVram(resolution, work);
		if (vramGb == null) return new VideoPerformance(null, List.of(), null, UNKNOWN_VRAM, null);
		if (ramGb == null) return new VideoPerformance(null, List.of(), null, UNKNOWN_RAM, null);
		Requirement ram = Requirement.gb("RAM", neededRam, ramGb);
		Requirement vram = Requirement.gb("VRAM", neededVram, vramGb);
		Decoder decoder = Decoder.of(cpuName, gpuName);
		int shortages = (ram.ok() ? 0 : 1) + (vram.ok() ? 0 : 1);
		Level level = Level.values()[shortages];
		String notice = null;
		GpuFix fix = null;
		if (decoder == Decoder.QUICK_SYNC) notice = H264;
		else if (decoder == Decoder.NONE && work == VideoWork.CUT) notice = TEN_BIT;
		else if (decoder == Decoder.NONE) {
			level = stepDown(level);
			fix = rtx50(neededVram, selling);
		}
		Requirement decoding = new Requirement("DECODER", null, null, null, decoder != Decoder.NONE);
		return new VideoPerformance(level, List.of(ram, vram, decoding), decoder, notice, fix);
	}

	/** 메모리가 모자란 카드로는 바꿔도 오르지 않아서 뺀다. 파는 것이 없으면 null (12/29 확정, PM) */
	private static GpuFix rtx50(int neededVram, List<Card> selling) {
		List<String> chipsets = selling.stream()
			.filter(card -> Decoder.isRtx50(card.chipset()) && card.vramGb() >= neededVram)
			.map(Card::chipset)
			.toList();
		String which = neededVram > SMALLEST_RTX_50_GB ? "메모리 %dGB 이상인 ".formatted(neededVram) : "";
		return chipsets.isEmpty() ? null : new GpuFix(which + "RTX 50 그래픽카드로 바꾸면 예상 성능이 올라가요", chipsets);
	}

	/** 어도비 권장에 색보정은 한 단계 더 (rec34-work-rules.md 1절 표) */
	static int neededRam(Resolution resolution, VideoWork work) {
		return switch (resolution) {
			case FHD -> work == VideoWork.CUT ? 16 : 32;
			case UHD -> work == VideoWork.CUT ? 32 : 64;
			case QHD -> throw new IllegalArgumentException("영상 편집 해상도는 FHD와 UHD만 있어요");
		};
	}

	/** Puget 그래픽카드 메모리 권장 (rec34-work-rules.md 1절 표) */
	static int neededVram(Resolution resolution, VideoWork work) {
		return switch (resolution) {
			case FHD -> work == VideoWork.CUT ? 4 : 8;
			case UHD -> work == VideoWork.CUT ? 8 : 12;
			case QHD -> throw new IllegalArgumentException("영상 편집 해상도는 FHD와 UHD만 있어요");
		};
	}

	/** 버거움은 더 내려가지 않는다 */
	private static Level stepDown(Level level) {
		return Level.values()[Math.min(level.ordinal() + 1, Level.HARD.ordinal())];
	}

}
