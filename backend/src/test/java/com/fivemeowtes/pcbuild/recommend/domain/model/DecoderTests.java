package com.fivemeowtes.pcbuild.recommend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 기준 구현 test_rec_work.py의 test_quicksync, test_rtx50, test_owned_400_combos_260_without_decoder */
class DecoderTests {

	/** 문서 레포 data/owned-parts-20261223.tsv의 가진 부품 이름 */
	static final List<String> OWNED_CPUS = List.of("AMD 라이젠5 2600", "AMD 라이젠5 3500X", "AMD 라이젠5 3600", "AMD 라이젠5 5600",
			"AMD 라이젠5 5600X", "AMD 라이젠7 5700X", "AMD 라이젠7 5800X3D", "AMD 라이젠5 7600", "인텔 코어i5-8400", "인텔 코어i7-8700",
			"인텔 코어i5-9400F", "인텔 코어i5-10400", "인텔 코어i7-10700", "인텔 코어i5-11400", "인텔 코어i5-12400", "인텔 코어i7-12700",
			"인텔 코어i5-13400", "인텔 코어i5-13600K", "인텔 코어i5-14400", "인텔 코어i7-14700K");

	static final List<String> OWNED_GPUS = List.of("GTX 1050 Ti", "GTX 1060", "GTX 1650", "GTX 1660 SUPER", "RTX 2060",
			"RTX 2070 SUPER", "RTX 3050", "RTX 3060", "RTX 3060 Ti", "RTX 3070", "RTX 3080", "RTX 4060", "RTX 4060 Ti", "RTX 4070",
			"RTX 4070 SUPER", "RTX 4070 Ti SUPER", "RX 580", "RX 6600", "RX 6700 XT", "RX 7800 XT");

	@ParameterizedTest
	@CsvSource({ "인텔 코어 울트라5 250K Plus 정품, true", "인텔 코어i5-12400, true", "인텔 코어i5-11400, true",
			"인텔 코어 울트라5 225F 정품, false", "인텔 코어i5-10400, false", "Intel Core i5-12400F, false", "AMD 라이젠7 7800X3D, false" })
	void 퀵싱크는_11세대_이상_인텔에서_F가_아닐_때만_있다(String cpu, boolean expected) {
		assertThat(Decoder.hasQuickSync(cpu)).isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({ "RTX 5060 Ti 16GB, true", "NVIDIA GeForce RTX 5090, true", "RTX 4070, false", "RX 9070 XT, false" })
	void RTX_50만_고른다(String gpu, boolean expected) {
		assertThat(Decoder.isRtx50(gpu)).isEqualTo(expected);
	}

	@Test
	void 그래픽카드가_먼저고_CPU가_다음이다() {
		assertThat(Decoder.of("인텔 코어i5-12400", "RTX 5060")).isEqualTo(Decoder.RTX_50);
		assertThat(Decoder.of("인텔 코어i5-12400", "RX 9070")).isEqualTo(Decoder.QUICK_SYNC);
		assertThat(Decoder.of("AMD 라이젠5 7500F", "RX 9070")).isEqualTo(Decoder.NONE);
		assertThat(Decoder.of(null, null)).isEqualTo(Decoder.NONE);
	}

	/** 상세 기획: 컷 편집까지 내리면 가진 부품 조합 400개 중 260개가 걸린다 */
	@Test
	void 가진_부품_400조합_중_260조합은_디코더가_없다() {
		assertThat(OWNED_CPUS.size() * OWNED_GPUS.size()).isEqualTo(400);
		long none = OWNED_CPUS.stream()
			.mapToLong(cpu -> OWNED_GPUS.stream().filter(gpu -> Decoder.of(cpu, gpu) == Decoder.NONE).count())
			.sum();
		assertThat(none).isEqualTo(260);
	}

}
