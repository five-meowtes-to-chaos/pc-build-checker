package com.fivemeowtes.pcbuild.parts.application.usecase;

import com.fivemeowtes.pcbuild.parts.domain.model.PriceBatch;

public interface PriceCommandUseCase {

	/** 가격 저장하기. 넣은 가격 수를 돌려준다. 하나라도 잘못되면 이 묶음은 하나도 넣지 않는다. */
	int save(PriceBatch batch);

}
