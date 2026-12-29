package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;

/**
 * @param sides     OK일 때만. 먼저 보여 줄 브랜드부터이고, 살 부품이 없으면 빈 목록
 * @param questions NEED_INFO일 때만
 * @param uncertain NO_CHANGE일 때만. 추정값이 기준과 가까워 확실하지 않은 종류
 */
public record UpgradeResult(Status status, List<Side> sides, List<Question> questions, List<Kind> uncertain) {

	public enum Status {

		OK, NEED_INFO, NO_CHANGE, NO_PERFORMANCE_DATA

	}

	static UpgradeResult ok(List<Side> sides) {
		return new UpgradeResult(Status.OK, sides, List.of(), List.of());
	}

	static UpgradeResult needInfo(List<Question> questions) {
		return new UpgradeResult(Status.NEED_INFO, List.of(), questions, List.of());
	}

	static UpgradeResult noChange(List<Kind> uncertain) {
		return new UpgradeResult(Status.NO_CHANGE, List.of(), List.of(), uncertain);
	}

	static UpgradeResult noPerformanceData() {
		return new UpgradeResult(Status.NO_PERFORMANCE_DATA, List.of(), List.of(), List.of());
	}

}
