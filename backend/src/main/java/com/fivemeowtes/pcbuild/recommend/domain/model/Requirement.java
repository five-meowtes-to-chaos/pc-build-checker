package com.fivemeowtes.pcbuild.recommend.domain.model;

/** 영상 편집 예상 성능의 근거 한 줄 (API 초안 3-3 performance.requirements). DECODER는 숫자 칸이 null이다 */
public record Requirement(String name, Integer needed, Integer actual, String unit, boolean ok) {

	static Requirement gb(String name, int needed, int actual) {
		return new Requirement(name, needed, actual, "GB", actual >= needed);
	}

}
