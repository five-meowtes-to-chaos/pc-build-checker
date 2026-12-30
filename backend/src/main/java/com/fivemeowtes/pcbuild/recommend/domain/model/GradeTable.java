package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** 급 표. 게임은 해상도와 목표로, 영상 편집과 로컬 AI는 하고 싶은 일로 그래픽카드 칩셋과 CPU를 정한다. */
public final class GradeTable {

	private static final String NONE = "-";

	static final Row LOWEST = row("RTX 5050", "RX 7600", "7500F", "225F");

	private static final Map<String, Row> ROWS = read("/recommend/game-grades.tsv");

	private static final Map<String, Row> WORK_ROWS = read("/recommend/work-grades.tsv");

	/** @param gpus 그 브랜드가 없으면 칸도 없다 */
	public record Row(Map<Brand, String> gpus, List<String> cpus) {
	}

	private GradeTable() {
	}

	public static Row find(GameGoal goal) {
		if (goal.group() == GameGroup.LIGHT) return LOWEST;
		Row row = ROWS.get(goal.group() + "\t" + goal.resolution() + "\t" + goal.targetFps());
		if (row == null) throw new IllegalArgumentException("급 표에 없는 조건: " + goal);
		return row;
	}

	public static Row find(WorkGoal goal) {
		return WORK_ROWS.get(switch (goal) {
			case VideoGoal video -> video.purpose() + "\t" + video.resolution() + "\t" + video.work();
			case AiGoal ai -> ai.purpose() + "\t" + NONE + "\t" + ai.task();
		});
	}

	private static Row row(String nvidia, String amd, String amdCpu, String intelCpu) {
		Map<Brand, String> gpus = new EnumMap<>(Brand.class);
		if (!nvidia.equals(NONE)) gpus.put(Brand.NVIDIA, nvidia);
		if (!amd.equals(NONE)) gpus.put(Brand.AMD, amd);
		return new Row(gpus, Stream.of(amdCpu, intelCpu).filter(cpu -> !cpu.equals(NONE)).toList());
	}

	private static Map<String, Row> read(String file) {
		Map<String, Row> rows = new HashMap<>();
		try (BufferedReader reader = new BufferedReader(
				new InputStreamReader(GradeTable.class.getResourceAsStream(file), StandardCharsets.UTF_8))) {
			reader.lines().filter(line -> !line.startsWith("#")).skip(1).forEach(line -> {
				String[] cells = line.split("\t");
				rows.put(String.join("\t", cells[0], cells[1], cells[2]), row(cells[3], cells[4], cells[5], cells[6]));
			});
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return rows;
	}

}
