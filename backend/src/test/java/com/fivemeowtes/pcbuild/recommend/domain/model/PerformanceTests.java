package com.fivemeowtes.pcbuild.recommend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 프레임은 시험용으로 지어낸 값이다. */
class PerformanceTests {

	static final LocalDate DAY = LocalDate.of(2026, 1, 1);

	static Frame frame(double fps) {
		return new Frame(fps, false, "울트라", DAY);
	}

	static GameGoal goal(Resolution resolution, int target) {
		return new GameGoal(GameGroup.AAA, resolution, target, false);
	}

	/** 가장 빠른 조합은 QHD에서 200 */
	static FrameTable frames(double gpu, double cpu) {
		return new FrameTable().gpu("G", GameGroup.AAA, false, Resolution.QHD, frame(gpu))
			.cpu("C", GameGroup.AAA, false, frame(cpu))
			.gpu("빠른 G", GameGroup.AAA, false, Resolution.QHD, frame(200))
			.cpu("빠른 C", GameGroup.AAA, false, frame(250));
	}

	static Performance judge(int target, double gpu, double cpu) {
		return Performance.judge(goal(Resolution.QHD, target), "G", "C", frames(gpu, cpu));
	}

	@ParameterizedTest
	@CsvSource({ "144, 144.0, GOOD", "144, 143.9, OK", "144, 115.2, OK", "144, 115.1, HARD", "60, 59.6, OK" })
	void 목표_이상이면_쾌적_80퍼센트_이상이면_가능이다(int target, double fps, Level level) {
		assertThat(judge(target, fps, 190).level()).isEqualTo(level);
	}

	@Test
	void 낮은_쪽이_값이고_병목이다() {
		assertThat(judge(60, 96.9, 80.7)).isEqualTo(
				new Performance(Level.GOOD, 60, 80, 96, 80, Kind.CPU, false, "울트라", DAY, null));
		assertThat(judge(60, 59.6, 80).value()).isEqualTo(59);
		assertThat(judge(60, 59.6, 80).bottleneck()).isEqualTo(Kind.GPU);
	}

	@Test
	void 추정과_옵션과_날짜는_낮은_쪽_것이다() {
		FrameTable frames = new FrameTable().gpu("G", GameGroup.AAA, false, Resolution.QHD, frame(100))
			.cpu("C", GameGroup.AAA, false, new Frame(70, true, "중간", null));
		Performance performance = Performance.judge(goal(Resolution.QHD, 60), "G", "C", frames);
		assertThat(performance.estimated()).isTrue();
		assertThat(performance.settings()).isEqualTo("중간");
		assertThat(performance.measuredOn()).isNull();
	}

	@Test
	void 안내_문구는_표의_위부터_맞는_것_하나다() {
		assertThat(judge(240, 150, 190).notice())
			.isEqualTo("이 게임은 지금 나온 부품으로 200프레임 정도가 한계예요. 프레임 생성을 지원하는 게임이면 켰을 때 화면에는 더 높게 나와요");
		assertThat(judge(144, 190, 120).notice())
			.isEqualTo("CPU가 한계라 옵션을 낮춰도 크게 안 올라요. 프레임 생성을 지원하는 게임이면 켰을 때 화면에는 더 높게 나와요");
		assertThat(judge(144, 120, 190).notice()).isEqualTo("옵션을 조금 낮추거나 업스케일링을 켜면 목표에 닿을 만해요");
		assertThat(judge(144, 100, 190).notice()).isEqualTo("옵션을 낮춰도 목표에 닿기 어려워요");
		assertThat(judge(144, 150, 190).notice()).isNull();
	}

	@Test
	void 값이_비어_있으면_더_무거운_해상도의_값을_대신_쓴다() {
		Performance performance = Performance.judge(goal(Resolution.FHD, 60), "G", "C", frames(90, 190));
		assertThat(performance.gpuFps()).isEqualTo(90);
		assertThat(performance.estimated()).isTrue();
	}

	/** 프레임 자료가 없는 조건. 판정과 숫자를 비우고 이유만 알린다 */
	static final Performance NO_DATA = new Performance(null, 60, null, null, null, null, false, null, null,
			"이 조건에서 잰 자료가 없어 예상 프레임을 보여 드리지 못해요");

	@Test
	void 더_가벼운_해상도의_값은_대신_쓰지_않고_자료가_없다고_알린다() {
		assertThat(Performance.judge(goal(Resolution.UHD, 60), "G", "C", frames(90, 190))).isEqualTo(NO_DATA);
	}

	@Test
	void 자료가_없어도_가장_빠른_조합이_목표에_못_닿으면_한계를_이어서_알린다() {
		assertThat(Performance.judge(goal(Resolution.QHD, 240), "모르는 G", "C", frames(90, 190))).isEqualTo(new Performance(null, 240, null,
				null, null, null, false, null, null,
				"이 조건에서 잰 자료가 없어 예상 프레임을 보여 드리지 못해요. 이 게임은 지금 나온 부품으로 200프레임 정도가 한계예요. 프레임 생성을 지원하는 게임이면 켰을 때 화면에는 더 높게 나와요"));
	}

	@Test
	void 프레임_자료가_하나도_없으면_한계를_알리지_않는다() {
		assertThat(Performance.judge(goal(Resolution.QHD, 60), "G", "C", new FrameTable())).isEqualTo(NO_DATA);
	}

	@Test
	void 포장만_다른_CPU는_같은_값을_쓴다() {
		FrameTable frames = new FrameTable().gpu("G", GameGroup.AAA, false, Resolution.QHD, frame(100))
			.cpu("AMD 라이젠5 7500F 정품", GameGroup.AAA, false, frame(90));
		GameGoal goal = goal(Resolution.QHD, 60);
		assertThat(Performance.judge(goal, "G", "AMD 라이젠5 7500F 멀티팩", frames))
			.isEqualTo(Performance.judge(goal, "G", "7500F", frames))
			.extracting(Performance::cpuFps).isEqualTo(90);
	}

	@Test
	void CPU_자료만_없어도_판정하지_않는다() {
		assertThat(Performance.judge(goal(Resolution.QHD, 60), "G", "모르는 C", frames(90, 190))).isEqualTo(NO_DATA);
	}

	@Test
	void 레이_트레이싱을_켠_값과_끈_값은_따로다() {
		assertThat(Performance.judge(new GameGoal(GameGroup.AAA, Resolution.QHD, 60, true), "G", "C", frames(90, 190)))
			.isEqualTo(NO_DATA);
	}

}
