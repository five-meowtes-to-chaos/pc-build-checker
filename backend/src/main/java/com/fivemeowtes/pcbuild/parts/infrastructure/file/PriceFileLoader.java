package com.fivemeowtes.pcbuild.parts.infrastructure.file;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.parts.application.usecase.PriceCommandUseCase;
import com.fivemeowtes.pcbuild.parts.domain.model.PriceBatch;

import tools.jackson.databind.json.JsonMapper;

/**
 * 수집 파일을 찾아 DB에 넣는다. 수집이 끝난 뒤인 매일 05:40과 서버가 켜질 때 돈다.
 * PRICES_BUCKET이 있으면 S3에서, 없으면 PRICES_DIR 폴더에서 읽는다.
 */
@Component
@EnableScheduling
class PriceFileLoader {

	private static final Logger log = LoggerFactory.getLogger(PriceFileLoader.class);

	/** 서버가 며칠 꺼져 있었어도 빠진 날을 채운다. */
	private static final int DAYS = 7;

	private final PriceCommandUseCase prices;

	private final JsonMapper json;

	private final Clock clock;

	/** 읽을 곳을 정하지 않았으면 null */
	private final PriceSource source;

	@Autowired
	PriceFileLoader(PriceCommandUseCase prices, JsonMapper json, Clock clock, @Value("${prices.dir:}") String folder,
			@Value("${prices.bucket:}") String bucket) {
		this(prices, json, clock, !bucket.isBlank() ? S3PriceSource.inSeoul(bucket)
				: !folder.isBlank() ? new FolderPriceSource(Path.of(folder)) : null);
	}

	PriceFileLoader(PriceCommandUseCase prices, JsonMapper json, Clock clock, PriceSource source) {
		this.prices = prices;
		this.json = json;
		this.clock = clock;
		this.source = source;
	}

	@EventListener(ApplicationReadyEvent.class)
	@Scheduled(cron = "0 40 5 * * *", zone = "Asia/Seoul")
	void loadRecent() {
		if (source == null) {
			log.info("PRICES_BUCKET과 PRICES_DIR이 없어서 가격 파일을 읽지 않음");
			return;
		}
		LocalDate today = LocalDate.now(clock);
		for (int ago = DAYS - 1; ago >= 0; ago--) {
			loadDay(today.minusDays(ago), ago == 0);
		}
	}

	/** S3에 접속하지 못해도 서버는 켜져 있어야 한다. */
	private void loadDay(LocalDate day, boolean isToday) {
		try {
			List<String> files = source.find(day);
			if (files.isEmpty() && isToday) {
				log.warn("오늘 가격 파일이 없음: {}", day);
			}
			files.forEach(this::loadFile);
		}
		catch (IOException | RuntimeException e) {
			log.error("가격 파일을 찾지 못함: {}", day, e);
		}
	}

	/** 파일 하나가 깨져도 나머지는 넣는다. */
	private void loadFile(String file) {
		try {
			int saved = prices.save(json.readValue(source.read(file), PriceBatch.class));
			log.info("가격 {}개를 넣음: {}", saved, file);
		}
		catch (IOException | RuntimeException e) {
			log.error("가격 파일을 넣지 못함: {}", file, e);
		}
	}

}
