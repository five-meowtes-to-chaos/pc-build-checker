package com.fivemeowtes.pcbuild.builds.application.port;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.fivemeowtes.pcbuild.builds.application.usecase.CheckView;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.LastCheck;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;

/** 견적이 간섭 확인에 묻는 것 */
public interface CheckPort {

	/**
	 * @param verdict 맞춰 볼 부품이 없으면 null
	 * @param issues  걸린 항목 전부. 불가가 먼저 온다
	 */
	record Judged(String verdict, String stopAt, List<CheckView.Issue> issues) {
	}

	/** 지금 부품끼리 판정한다. 기록은 남기지 않는다. */
	Judged judge(Build build, Map<Long, ListedPart> parts);

	/** 부품을 하나씩 이 견적에 넣어 본 판정. 부품 번호로 찾고, 맞춰 볼 부품이 없으면 null이다. */
	Map<Long, String> verdictsWith(Build build, Map<Long, ListedPart> parts, Collection<ListedPart> candidates);

	/** 담긴 부품 하나를 다른 것으로 바꿨을 때의 견적 판정. 맞춰 볼 부품이 없으면 null */
	String verdictReplacing(Build build, Map<Long, ListedPart> parts, BuildItem item, ListedPart replacement);

	void record(Build build, String verdict, List<CheckView.Issue> issues, LocalDateTime now);

	/** 마지막 간섭 확인 기록을 원래 값 그대로 옮겨 적는다. 기록이 없으면 아무것도 하지 않는다. */
	void copyLast(long fromBuildId, long toBuildId);

	Optional<LastCheck> findLast(long buildId);

	/** 기록해 둔 판정. 구매는 불가가 없을 때만 열려서 stopAt은 늘 null로 준다. */
	Judged findRecorded(long checkId);

}
