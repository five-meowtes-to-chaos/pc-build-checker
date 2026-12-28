package com.fivemeowtes.pcbuild.common.infrastructure;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 날짜가 하루 밀리지 않게 모두 한국 시간 시계를 쓴다. */
@Configuration
class ClockConfig {

	@Bean
	Clock clock() {
		return Clock.system(ZoneId.of("Asia/Seoul"));
	}

}
