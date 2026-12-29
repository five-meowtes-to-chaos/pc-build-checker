package com.fivemeowtes.pcbuild.accuracy.presentation;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fivemeowtes.pcbuild.accuracy.application.usecase.AccuracyQueryUseCase;
import com.fivemeowtes.pcbuild.accuracy.application.usecase.AccuracyView;

/** AI 정확도 화면(S9)의 결과 (API 초안 3절 #14) */
@RestController
class AccuracyController {

	private final AccuracyQueryUseCase accuracy;

	AccuracyController(AccuracyQueryUseCase accuracy) {
		this.accuracy = accuracy;
	}

	@GetMapping("/api/accuracy")
	AccuracyView find() {
		return accuracy.find();
	}

}
