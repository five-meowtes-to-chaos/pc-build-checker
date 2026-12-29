package com.fivemeowtes.pcbuild.builds.domain.model;

/** 구매 두 갈래와 연결 수수료 (01 6절). 수수료는 쇼핑몰이나 조립 업체가 내고, 부품 총액에 더하지 않는다. */
public enum PurchaseRoute {

	/** 부품만 사기 */
	PARTS,
	/** 조립까지 맡기기 */
	ASSEMBLY;

	private static final int PARTS_FEE_PERCENT = 3;

	private static final int ASSEMBLY_FEE = 5_000;

	/** 1원 아래는 버린다. */
	public int feeOf(int partsTotal) {
		return this == PARTS ? (int) (partsTotal * (long) PARTS_FEE_PERCENT / 100) : ASSEMBLY_FEE;
	}

	public String feeBasis() {
		return this == PARTS ? "판매액의 " + PARTS_FEE_PERCENT + "%" : "조립 확정 건당 %,d원".formatted(ASSEMBLY_FEE);
	}

}
