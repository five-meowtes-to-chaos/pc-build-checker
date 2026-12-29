package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.time.LocalDate;

/** 리뷰에서 잰 평균 프레임. 소수점 한 자리까지 쓴다. */
public record Frame(double fps, boolean estimated, String settings, LocalDate measuredOn) {
}
