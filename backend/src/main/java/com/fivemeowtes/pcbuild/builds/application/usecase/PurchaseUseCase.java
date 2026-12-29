package com.fivemeowtes.pcbuild.builds.application.usecase;

public interface PurchaseUseCase {

	/**
	 * 연결과 수수료 계산까지만 시연한다. 실제 주문이나 결제는 없다 (05 SP2).
	 *
	 * @param route PARTS 부품만 사기, ASSEMBLY 조립까지 맡기기
	 */
	PurchaseView purchase(String code, String route);

}
