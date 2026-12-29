package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;

/** 고른 부품끼리 맞는지 묻는 곳. 규칙은 간섭 확인에 있다. */
@FunctionalInterface
public interface Compatibility {

	/**
	 * @param picked       아직 덜 고른 견적도 넘어온다
	 * @param isRamLowered 예산 때문에 램을 일부러 낮췄나. 그러면 램이 적다는 주의는 넘어간다
	 */
	boolean passes(List<Item> picked, boolean isRamLowered);

}
