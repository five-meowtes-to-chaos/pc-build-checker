package com.fivemeowtes.pcbuild.accuracy.domain.model;

import java.util.List;

/**
 * AI 정확도 화면(S9)에 보일 결과 전부. 측정할 때만 바뀌어 DB가 아니라 파일 하나에 둔다 (06 E13, 12/24).
 *
 * @param metrics   지표 ①~⑤
 * @param community 커뮤니티 견적 비교
 */
public record AccuracyReport(List<Metric> metrics, List<Metric> community) {

	public AccuracyReport {
		metrics = metrics == null ? List.of() : List.copyOf(metrics);
		community = community == null ? List.of() : List.copyOf(community);
	}

	/** 하나라도 보여 줄 수 있는 결과가 있으면 측정한 것이다 */
	public boolean measured() {
		return metrics.stream().anyMatch(Metric::showable) || community.stream().anyMatch(Metric::showable);
	}

}
