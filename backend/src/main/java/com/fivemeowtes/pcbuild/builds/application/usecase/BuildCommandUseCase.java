package com.fivemeowtes.pcbuild.builds.application.usecase;

import com.fivemeowtes.pcbuild.builds.application.command.ReplaceItemsCommand;

public interface BuildCommandUseCase {

	/** 빈 견적 만들기 */
	BuildView create();

	/** 부품 바꾸기 */
	BuildView replaceItems(ReplaceItemsCommand command);

}
