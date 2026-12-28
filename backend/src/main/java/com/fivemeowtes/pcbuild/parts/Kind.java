package com.fivemeowtes.pcbuild.parts;

/** 부품 종류 (API 초안 3-1). 견적에서 이 순서로 보여 준다. */
public enum Kind {

	CPU, BOARD, RAM, STORAGE, PSU, COOLER, CASE, GPU;

	/** 규격이 든 표. 예: cpu_spec */
	String specTable() {
		return name().toLowerCase() + "_spec";
	}

}
