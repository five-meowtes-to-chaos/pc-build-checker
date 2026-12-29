package com.fivemeowtes.pcbuild.owned.application.usecase;

import com.fivemeowtes.pcbuild.owned.application.command.ReadOwnedPartsCommand;

/** 스크린샷에서 가진 부품을 읽는 문. 읽은 결과와 그림은 저장하지 않는다 (05 P16). */
public interface OwnedPartReadUseCase {

	OwnedPartsView read(ReadOwnedPartsCommand command);

}
