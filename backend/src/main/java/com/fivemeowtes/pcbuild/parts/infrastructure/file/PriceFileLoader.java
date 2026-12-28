package com.fivemeowtes.pcbuild.parts.infrastructure.file;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
 * 지금은 폴더에서 읽는다. S3는 AWS 계정을 받은 뒤 잇는다 (#36).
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

	private final String folder;

	PriceFileLoader(PriceCommandUseCase prices, JsonMapper json, Clock clock, @Value("${prices.dir:}") String folder) {
		this.prices = prices;
		this.json = json;
		this.clock = clock;
		this.folder = folder;
	}

	@EventListener(ApplicationReadyEvent.class)
	@Scheduled(cron = "0 40 5 * * *", zone = "Asia/Seoul")
	void loadRecent() {
		if (folder.isBlank()) {
			log.info("PRICES_DIR이 없어서 가격 파일을 읽지 않음");
			return;
		}
		LocalDate today = LocalDate.now(clock);
		for (int ago = DAYS - 1; ago >= 0; ago--) {
			Path day = Path.of(folder, today.minusDays(ago).toString());
			if (Files.isDirectory(day)) {
				loadDay(day);
			}
			else if (ago == 0) {
				log.warn("오늘 가격 파일이 없음: {}", day);
			}
		}
	}

	private void loadDay(Path day) {
		try (DirectoryStream<Path> files = Files.newDirectoryStream(day, "batch-*.json")) {
			for (Path file : files) {
				loadFile(file);
			}
		}
		catch (IOException e) {
			log.error("가격 폴더를 읽지 못함: {}", day, e);
		}
	}

	/** 파일 하나가 깨져도 나머지는 넣는다. */
	private void loadFile(Path file) {
		try {
			int saved = prices.save(json.readValue(Files.readString(file), PriceBatch.class));
			log.info("가격 {}개를 넣음: {}", saved, file);
		}
		catch (IOException | RuntimeException e) {
			log.error("가격 파일을 넣지 못함: {}", file, e);
		}
	}

}
