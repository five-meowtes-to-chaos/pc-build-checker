package com.fivemeowtes.pcbuild.builds.application.usecase;

import java.util.Collection;
import java.util.Map;

public interface BuildQueryUseCase {

	BuildView findBuild(String code);

	/** 부품을 하나씩 이 견적에 넣어 본 판정 (API 초안 3-8). 맞춰 볼 부품이 없으면 null */
	Map<Long, String> findVerdictsWith(String code, Collection<Long> partIds);

}
