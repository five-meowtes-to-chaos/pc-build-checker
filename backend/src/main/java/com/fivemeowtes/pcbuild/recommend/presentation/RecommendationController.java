package com.fivemeowtes.pcbuild.recommend.presentation;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fivemeowtes.pcbuild.recommend.application.usecase.RecommendationCommandUseCase;
import com.fivemeowtes.pcbuild.recommend.application.usecase.RecommendationView;
import com.fivemeowtes.pcbuild.recommend.presentation.request.RecommendationRequest;

@RestController
class RecommendationController {

	private final RecommendationCommandUseCase recommendations;

	RecommendationController(RecommendationCommandUseCase recommendations) {
		this.recommendations = recommendations;
	}

	/** 용도와 예산으로 견적을 만들어 저장하고 주소를 준다 */
	@PostMapping("/api/recommendations")
	RecommendationView recommend(@RequestBody RecommendationRequest request) {
		return recommendations.recommend(request.toCommand());
	}

}
