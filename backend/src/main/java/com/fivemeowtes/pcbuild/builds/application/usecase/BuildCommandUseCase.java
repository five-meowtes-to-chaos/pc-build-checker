package com.fivemeowtes.pcbuild.builds.application.usecase;

import java.util.List;

import com.fivemeowtes.pcbuild.builds.application.command.ReplaceItemsCommand;

public interface BuildCommandUseCase {

	/** 빈 견적 만들기 */
	BuildView create();

	/**
	 * 추천한 견적을 서로 이어서 저장하기
	 *
	 * @return 먼저 보여 줄 브랜드의 견적 주소. 받은 순서와 같다
	 */
	List<String> createRecommended(RecommendedBuilds recommended);

	/** 부품 바꾸기 */
	BuildView replaceItems(ReplaceItemsCommand command);

	/**
	 * 읽기 전용 사본 만들기
	 *
	 * @return 사본의 주소
	 */
	String share(String code);

	/** 같은 부품으로 고칠 수 있는 새 견적 만들기 */
	BuildView copy(String code);

	/** 간섭을 확인하고 기록을 남긴다 */
	CheckView check(String code);

}
