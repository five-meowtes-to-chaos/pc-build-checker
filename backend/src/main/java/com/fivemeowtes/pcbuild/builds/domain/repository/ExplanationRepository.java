package com.fivemeowtes.pcbuild.builds.domain.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import com.fivemeowtes.pcbuild.builds.domain.model.Explanation;

/** 견적 번호(revision)마다 하나씩 남기는 AI 설명 */
public interface ExplanationRepository {

	Optional<Explanation> find(long buildId, int revision);

	/** 같은 번호의 설명이 먼저 저장됐으면 그것을 둔다. 두 곳에서 동시에 불러도 하나만 남는다. */
	void saveIfAbsent(long buildId, Explanation explanation, LocalDateTime now);

}
