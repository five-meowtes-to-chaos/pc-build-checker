package com.fivemeowtes.pcbuild.builds.application.usecase;

import com.fivemeowtes.pcbuild.builds.application.command.ReplaceItemsCommand;

public interface BuildCommandUseCase {

	/** 빈 견적 만들기 */
	BuildView create();

	/** 부품 바꾸기 */
	BuildView replaceItems(ReplaceItemsCommand command);

	/** 간섭을 확인하고 기록을 남긴다 */
	CheckView check(String code);

}
