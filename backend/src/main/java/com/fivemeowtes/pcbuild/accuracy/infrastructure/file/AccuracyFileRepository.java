package com.fivemeowtes.pcbuild.accuracy.infrastructure.file;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Repository;

import com.fivemeowtes.pcbuild.accuracy.domain.model.AccuracyReport;
import com.fivemeowtes.pcbuild.accuracy.domain.repository.AccuracyReportRepository;

import tools.jackson.databind.json.JsonMapper;

/**
 * 지표 결과 파일 (06 E13). 기본은 레포의 accuracy/results.json이고, accuracy.file로 서버의 다른 파일을 가리킬 수 있다.
 * 측정 날에만 바뀌는 작은 파일이라 부를 때마다 읽는다. 바꾼 결과가 다시 시작하지 않아도 보이게 하려고다.
 */
@Repository
class AccuracyFileRepository implements AccuracyReportRepository {

	private final Resource file;

	private final JsonMapper json;

	AccuracyFileRepository(ResourceLoader loader, JsonMapper json,
			@Value("${accuracy.file:classpath:accuracy/results.json}") String location) {
		this.file = loader.getResource(location);
		this.json = json;
	}

	@Override
	public AccuracyReport load() {
		try (InputStream in = file.getInputStream()) {
			return json.readValue(in, AccuracyReport.class);
		}
		catch (IOException e) {
			throw new UncheckedIOException("지표 결과 파일을 읽지 못했어요: " + file.getDescription(), e);
		}
	}

}
