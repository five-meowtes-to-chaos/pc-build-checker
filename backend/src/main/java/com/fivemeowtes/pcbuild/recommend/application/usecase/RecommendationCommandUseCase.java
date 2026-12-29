package com.fivemeowtes.pcbuild.recommend.application.usecase;

import com.fivemeowtes.pcbuild.recommend.application.command.RecommendCommand;

public interface RecommendationCommandUseCase {

	/** 용도와 예산으로 견적을 만들어 저장한다 */
	RecommendationView recommend(RecommendCommand command);

}
