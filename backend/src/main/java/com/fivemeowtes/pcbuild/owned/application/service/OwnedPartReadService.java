package com.fivemeowtes.pcbuild.owned.application.service;

import org.springframework.stereotype.Service;

import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.owned.application.command.ReadOwnedPartsCommand;
import com.fivemeowtes.pcbuild.owned.application.port.PartCatalogPort;
import com.fivemeowtes.pcbuild.owned.application.port.ScreenshotReaderPort;
import com.fivemeowtes.pcbuild.owned.application.port.ScreenshotReaderPort.ReadFailedException;
import com.fivemeowtes.pcbuild.owned.application.usecase.OwnedPartReadUseCase;
import com.fivemeowtes.pcbuild.owned.application.usecase.OwnedPartsView;
import com.fivemeowtes.pcbuild.owned.domain.model.PartMatcher;
import com.fivemeowtes.pcbuild.owned.domain.model.ReadOutcome;
import com.fivemeowtes.pcbuild.owned.domain.model.ScreenRead;

/**
 * 그림 2장 읽기 → 노트북인지 보기 → 목록과 맞추기. 아는 것은 모두 Port다.
 * DB에 쓰는 것이 없어 트랜잭션이 없고, 그림은 이 요청이 끝나면 버려진다 (05 P16).
 */
@Service
class OwnedPartReadService implements OwnedPartReadUseCase {

	/** 처음 한 번 + 실패하면 한 번 더 (05 P18) */
	static final int TRIES = 2;

	private final ScreenshotReaderPort reader;

	private final PartCatalogPort catalog;

	OwnedPartReadService(ScreenshotReaderPort reader, PartCatalogPort catalog) {
		this.reader = reader;
		this.catalog = catalog;
	}

	@Override
	public OwnedPartsView read(ReadOwnedPartsCommand command) {
		if (command.systemInfo() == null || command.systemInfo().isEmpty() || command.taskManager() == null
				|| command.taskManager().isEmpty()) {
			throw DomainException.badInput("systemInfo와 taskManager 그림 2장을 넣어 주세요");
		}
		return OwnedPartsView.of(outcome(command));
	}

	private ReadOutcome outcome(ReadOwnedPartsCommand command) {
		// 실패했거나 못 읽었으면 한 번 다시 읽는다. 한 번이라도 답을 받았으면 그 답을 쓴다
		ScreenRead read = null;
		for (int i = 0; i < TRIES && (read == null || read.isUnreadable()); i++) {
			try {
				read = reader.read(command.systemInfo(), command.taskManager());
			} catch (ReadFailedException e) {
				// 다음 시도로 넘어간다. 그림과 사유는 로그에 남기지 않는다
			}
		}
		if (read == null) {
			return ReadOutcome.aiLimit();
		}
		if (read.isLaptop()) {
			return ReadOutcome.laptop();
		}
		if (read.isUnreadable()) {
			return ReadOutcome.unreadable();
		}
		return new PartMatcher(catalog.findCpusAndGpus()).match(read.readText());
	}

}
