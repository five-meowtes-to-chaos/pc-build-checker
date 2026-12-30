package com.fivemeowtes.pcbuild.check.domain.model;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** 규격·전력 규칙(#30)과 물리 간섭 규칙(#31)을 한 목록으로 합친다. */
public final class BuildRules {

	private BuildRules() {
	}

	/** 통과한 검사도 넣는다. 서로 맞춰 볼 부품이 없으면 빈 목록이다. */
	public static List<CheckResult> check(PcBuild build) {
		return Stream.concat(CompatRules.check(build).stream(), PhysicalCheck.check(build).stream()).toList();
	}

	/** 맞춰 볼 부품이 없으면 null (API 초안 3-3) */
	public static Verdict verdict(List<CheckResult> results) {
		return results.stream().map(CheckResult::verdict).max(Comparator.naturalOrder()).orElse(null);
	}

	/** 불가 중 조립 순서가 가장 앞인 단계. 불가가 없으면 null */
	public static String stopAt(List<CheckResult> results) {
		return results.stream()
			.filter(result -> result.verdict() == Verdict.FAIL)
			.map(result -> step(result.check()))
			.min(Comparator.comparing(PhysicalCheck.STEP_ORDER::indexOf))
			.orElse(null);
	}

	/** 3D가 멈추는 곳 (API 초안 3-1). 전력, 발열, 균형처럼 조립은 되는 것은 전원을 켜는 단계에 둔다 [제안] */
	public static String step(CheckName check) {
		return switch (check) {
			case BOARD_SIZE -> "BOARD";
			case SOCKET -> "CPU";
			case RAM_TYPE -> "RAM";
			default -> PhysicalCheck.STEPS.getOrDefault(check, "POWER_ON");
		};
	}

}
