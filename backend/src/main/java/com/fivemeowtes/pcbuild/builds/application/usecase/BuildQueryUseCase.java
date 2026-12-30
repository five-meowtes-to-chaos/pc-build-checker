package com.fivemeowtes.pcbuild.builds.application.usecase;

import java.util.Collection;
import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

public interface BuildQueryUseCase {

	BuildView findBuild(String code);

	/** 고른 부품의 크기. 간섭 확인 전에도 3D를 그리려고 쓴다. 모양은 간섭 확인의 dimensions와 같다 */
	Map<Kind, Map<String, Object>> findDimensions(String code);

	/** 이 견적을 다른 용도로 쓰면 낼 성능 (API 초안 3-7) */
	BuildView.Performance findOtherUse(String code, OtherUse use);

	/** 부품을 하나씩 이 견적에 넣어 본 판정 (API 초안 3-8). 맞춰 볼 부품이 없으면 null */
	Map<Long, String> findVerdictsWith(String code, Collection<Long> partIds);

}
