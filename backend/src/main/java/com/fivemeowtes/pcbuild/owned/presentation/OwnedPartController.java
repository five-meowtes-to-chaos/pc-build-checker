package com.fivemeowtes.pcbuild.owned.presentation;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.owned.application.command.ReadOwnedPartsCommand;
import com.fivemeowtes.pcbuild.owned.application.command.ReadOwnedPartsCommand.Image;
import com.fivemeowtes.pcbuild.owned.application.usecase.OwnedPartReadUseCase;
import com.fivemeowtes.pcbuild.owned.application.usecase.OwnedPartsView;

@RestController
@RequestMapping("/api/owned-parts")
class OwnedPartController {

	private final OwnedPartReadUseCase reads;

	OwnedPartController(OwnedPartReadUseCase reads) {
		this.reads = reads;
	}

	/** 스크린샷 2장에서 가진 부품을 읽는다 (API 초안 v0.3 3-9). 읽은 결과와 그림은 저장하지 않는다 */
	@PostMapping(path = "/read", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	OwnedPartsView read(@RequestPart("systemInfo") MultipartFile systemInfo,
			@RequestPart("taskManager") MultipartFile taskManager) {
		return reads.read(new ReadOwnedPartsCommand(toImage(systemInfo), toImage(taskManager)));
	}

	private static Image toImage(MultipartFile file) {
		try {
			return new Image(file.getBytes(), file.getContentType());
		} catch (IOException e) {
			throw DomainException.badInput("그림을 읽지 못했어요. 다시 올려 주세요");
		}
	}

}
