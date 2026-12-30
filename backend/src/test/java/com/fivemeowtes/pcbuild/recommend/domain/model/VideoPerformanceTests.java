package com.fivemeowtes.pcbuild.recommend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.recommend.domain.model.AiPerformance.Card;

/** 기준 구현 test_rec_work.py의 test_video_thresholds, test_decoder_rule_p27, test_unknown_vram */
class VideoPerformanceTests {

	static final String AMD = "AMD 라이젠5 7500F";

	static final List<Card> SELLING = AiPerformanceTests.SELLING;

	@Test
	void 둘_다_넘으면_쾌적_하나_모자라면_가능_둘_다_모자라면_버거움이다() {
		assertThat(VideoPerformance.judge(Resolution.FHD, VideoWork.CUT, 16, 8, AMD, "RTX 5060", SELLING).level()).isEqualTo(Level.GOOD);
		assertThat(VideoPerformance.judge(Resolution.UHD, VideoWork.COLOR, 32, 16, AMD, "RTX 5070 Ti", SELLING).level()).isEqualTo(Level.OK);
		assertThat(VideoPerformance.judge(Resolution.UHD, VideoWork.COLOR, 32, 8, AMD, "RTX 5060", SELLING).level()).isEqualTo(Level.HARD);
	}

	@Test
	void 근거는_램_그래픽카드_메모리_디코더_순이다() {
		VideoPerformance performance = VideoPerformance.judge(Resolution.UHD, VideoWork.COLOR, 32, 16, AMD, "RTX 5070 Ti", SELLING);
		assertThat(performance.requirements()).containsExactly(new Requirement("RAM", 64, 32, "GB", false),
				new Requirement("VRAM", 12, 16, "GB", true), new Requirement("DECODER", null, null, null, true));
		assertThat(performance.decoder()).isEqualTo(Decoder.RTX_50);
		assertThat(performance.notice()).isNull();
		assertThat(performance.fix()).isNull();
	}

	@Test
	void 디코더가_없으면_색보정만_한_단계_내린다() {
		VideoPerformance color = VideoPerformance.judge(Resolution.FHD, VideoWork.COLOR, 32, 16, AMD, "RX 9070", SELLING);
		assertThat(color.level()).isEqualTo(Level.OK);
		assertThat(color.decoder()).isEqualTo(Decoder.NONE);
		assertThat(color.fix().message()).isEqualTo("RTX 50 그래픽카드로 바꾸면 예상 성능이 올라가요");
		assertThat(color.requirements().get(2).ok()).isFalse();

		VideoPerformance cut = VideoPerformance.judge(Resolution.FHD, VideoWork.CUT, 32, 16, AMD, "RX 9070", SELLING);
		assertThat(cut.level()).isEqualTo(Level.GOOD);
		assertThat(cut.notice()).isEqualTo(VideoPerformance.TEN_BIT);
		assertThat(cut.fix()).isNull();
	}

	@Test
	void 퀵싱크만_있으면_그대로_두고_H264_문구를_준다() {
		VideoPerformance performance = VideoPerformance.judge(Resolution.UHD, VideoWork.COLOR, 64, 16, "인텔 코어 울트라5 250K Plus 정품",
				"RX 9070", SELLING);
		assertThat(performance.level()).isEqualTo(Level.GOOD);
		assertThat(performance.notice()).isEqualTo(VideoPerformance.H264);
	}

	@Test
	void 버거움은_더_내려가지_않는다() {
		assertThat(VideoPerformance.judge(Resolution.UHD, VideoWork.COLOR, 16, 4, AMD, "RX 580", SELLING).level()).isEqualTo(Level.HARD);
	}

	@Test
	void 그래픽카드_메모리를_모르면_계산하지_않는다() {
		VideoPerformance performance = VideoPerformance.judge(Resolution.FHD, VideoWork.CUT, 16, null, "x", "RTX 4070 Ti", SELLING);
		assertThat(performance).isEqualTo(
				new VideoPerformance(null, List.of(), null, VideoPerformance.UNKNOWN_VRAM, null));
		assertThat(VideoPerformance.judge(Resolution.FHD, VideoWork.CUT, null, null, "x", "RTX 4070 Ti", SELLING).notice())
			.isEqualTo(VideoPerformance.UNKNOWN_VRAM);
	}

	@Test
	void 램_용량을_모르면_계산하지_않는다() {
		VideoPerformance performance = VideoPerformance.judge(Resolution.FHD, VideoWork.CUT, null, 8, AMD, "RTX 5060", SELLING);
		assertThat(performance).isEqualTo(
				new VideoPerformance(null, List.of(), null, VideoPerformance.UNKNOWN_RAM, null));
	}

	@Test
	void QHD는_영상_편집에_없다() {
		assertThatThrownBy(() -> VideoPerformance.judge(Resolution.QHD, VideoWork.CUT, 16, 8, AMD, "RTX 5060", SELLING))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void 바꾸면_예상_성능이_오르는_RTX_50만_권한다() {
		assertThat(VideoPerformance.judge(Resolution.FHD, VideoWork.COLOR, 32, 8, AMD, "RX 7600", SELLING).fix())
			.isEqualTo(new GpuFix("RTX 50 그래픽카드로 바꾸면 예상 성능이 올라가요",
					List.of("RTX 5050", "RTX 5060", "RTX 5060 Ti 16GB", "RTX 5070", "RTX 5070 Ti", "RTX 5080", "RTX 5090")));
		// 4K 색보정은 12GB가 필요해서 8GB인 5050과 5060으로 바꾸면 오르지 않는다
		assertThat(VideoPerformance.judge(Resolution.UHD, VideoWork.COLOR, 64, 16, AMD, "RX 9070", SELLING).fix())
			.isEqualTo(new GpuFix("메모리 12GB 이상인 RTX 50 그래픽카드로 바꾸면 예상 성능이 올라가요",
					List.of("RTX 5060 Ti 16GB", "RTX 5070", "RTX 5070 Ti", "RTX 5080", "RTX 5090")));
	}

	@Test
	void 이미_버거움이어도_올릴_방법을_알린다() {
		VideoPerformance performance = VideoPerformance.judge(Resolution.UHD, VideoWork.COLOR, 32, 8, AMD, "RX 7600", SELLING);
		assertThat(performance.level()).isEqualTo(Level.HARD);
		assertThat(performance.fix()).isNotNull();
	}

	@Test
	void 파는_카드를_넘기지_않으면_올릴_방법을_붙이지_않는다() {
		assertThat(VideoPerformance.judge(Resolution.FHD, VideoWork.COLOR, 32, 16, AMD, "RX 9070", List.of()).fix()).isNull();
	}

}
