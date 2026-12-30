package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.List;
import java.util.Set;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 새로 살 부품과 쓰던 부품이 맞는지 묻는 곳. 규칙은 간섭 확인에 있다. */
@FunctionalInterface
public interface UpgradeCheck {

	/**
	 * @param bought 아직 덜 고른 것도 넘어온다
	 * @param kept   그대로 쓰는 종류
	 * @return 통과하지 못한 검사만
	 */
	List<Clash> check(List<Item> bought, Set<Kind> kept);

	/**
	 * @param check  검사 이름 (API 초안 3-5)
	 * @param blocks 불가인가. 아니면 주의다
	 */
	record Clash(String check, boolean blocks, String message) {
	}

}
