package com.fivemeowtes.pcbuild.recommend.application.port;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.recommend.domain.model.Recommendation.Side;

/** 추천이 견적에 맡기는 것 */
public interface BuildPort {

	/**
	 * 함께 나온 견적끼리 서로를 가리키게 저장한다.
	 *
	 * @param budget 업그레이드에서 비웠으면 null
	 * @return 먼저 보여 줄 브랜드의 견적 주소. options와 같은 순서
	 */
	List<String> save(List<Side> sides, Map<String, Object> conditions, Integer budget);

}
