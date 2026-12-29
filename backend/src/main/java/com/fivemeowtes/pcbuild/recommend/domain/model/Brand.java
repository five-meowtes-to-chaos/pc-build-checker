package com.fivemeowtes.pcbuild.recommend.domain.model;

public enum Brand {

	NVIDIA, AMD;

	/** 칩셋 이름으로 안다. 우리가 파는 그래픽카드는 RTX와 RX뿐이다 */
	static Brand of(String chipset) {
		return chipset.startsWith("RX ") ? AMD : NVIDIA;
	}

}
