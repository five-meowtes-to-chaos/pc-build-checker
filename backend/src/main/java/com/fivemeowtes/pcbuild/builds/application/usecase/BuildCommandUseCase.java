package com.fivemeowtes.pcbuild.builds.application.usecase;

import com.fivemeowtes.pcbuild.builds.application.command.ReplaceItemsCommand;

public interface BuildCommandUseCase {

	/** 빈 견적 만들기 */
	BuildView create();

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
