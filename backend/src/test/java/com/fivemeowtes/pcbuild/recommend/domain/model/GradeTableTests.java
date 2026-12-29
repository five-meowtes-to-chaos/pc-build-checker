package com.fivemeowtes.pcbuild.recommend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class GradeTableTests {

	static GradeTable.Row find(GameGroup group, Resolution resolution, int target) {
		return GradeTable.find(new GameGoal(group, resolution, target, false));
	}

	@Test
	void 해상도와_목표로_그래픽카드와_CPU를_정한다() {
		assertThat(find(GameGroup.AAA, Resolution.QHD, 60)).isEqualTo(new GradeTable.Row(
				Map.of(Brand.NVIDIA, "RTX 5070", Brand.AMD, "RX 9070"), List.of("9600X", "250K Plus")));
	}

	@Test
	void 없는_칸은_빼고_준다() {
		assertThat(find(GameGroup.STRATEGY, Resolution.UHD, 144))
			.isEqualTo(new GradeTable.Row(Map.of(Brand.NVIDIA, "RTX 5090"), List.of("9800X3D")));
	}

	@Test
	void FPS_대전과_배틀로얄은_240에서_다르다() {
		assertThat(find(GameGroup.FPS, Resolution.FHD, 240).gpus()).containsEntry(Brand.NVIDIA, "RTX 5060");
		assertThat(find(GameGroup.BATTLE_ROYALE, Resolution.FHD, 240)).isEqualTo(new GradeTable.Row(
				Map.of(Brand.NVIDIA, "RTX 5070", Brand.AMD, "RX 9070"), List.of("7800X3D")));
	}

	@Test
	void 가벼운_게임은_입문_등급이다() {
		assertThat(GradeTable.find(GameGoal.light())).isEqualTo(new GradeTable.Row(
				Map.of(Brand.NVIDIA, "RTX 5050", Brand.AMD, "RX 7600"), List.of("7500F", "225F")));
	}

	@Test
	void 고를_수_있는_조건은_모두_표에_있다() {
		for (GameGroup group : GameGroup.values()) {
			if (group == GameGroup.LIGHT) continue;
			for (Resolution resolution : Resolution.values()) {
				for (int target : new int[] { 60, 144, 240 }) {
					assertThat(find(group, resolution, target)).as("%s %s %d", group, resolution, target).isNotNull();
				}
			}
		}
	}

}
