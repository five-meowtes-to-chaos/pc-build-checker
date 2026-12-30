package com.fivemeowtes.pcbuild.check.domain.model;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 시험용 부품. 칸이 늘어나면 이 파일만 고친다. */
final class TestParts {

	private TestParts() {
	}

	static Part part(Spec spec) {
		return new Part(null, null, spec.kind(), false, 0, spec);
	}

	static Part owned(Spec spec) {
		return new Part(null, null, spec.kind(), true, 0, spec);
	}

	static Part unknown(Kind kind) {
		return new Part(null, null, kind, true, 0, null);
	}

	static Part cpu(String socket, String ramTypes) {
		return part(new Spec.Cpu(socket, ramTypes, null, null));
	}

	static Part cpu(int watt) {
		return part(new Spec.Cpu(null, null, watt, null));
	}

	static Part cpuTier(String tier) {
		return part(new Spec.Cpu(null, null, null, tier));
	}

	static Part board(String socket, String ramType) {
		return part(new Spec.Board(socket, null, null, ramType, null));
	}

	static Part boardSize(String formFactor) {
		return part(new Spec.Board(null, null, formFactor, null, null));
	}

	static Part boardChipset(String chipset) {
		return part(new Spec.Board(null, chipset, null, null, null));
	}

	static Part ram(String type, Integer gb) {
		return part(new Spec.Ram(type, gb));
	}

	static Part psu(Integer watt, String efficiency) {
		return part(new Spec.Psu(watt, efficiency));
	}

	static Part cooler(Integer tdp) {
		return part(new Spec.Cooler(tdp));
	}

	static Part pcCase(String maxBoard, String front, Boolean intakeFan) {
		return part(new Spec.Case(maxBoard, front, intakeFan));
	}

	static Part gpu(int watt, Integer recommendedPsu) {
		return part(new Spec.Gpu(null, null, watt, recommendedPsu));
	}

	static Part gpuTier(String tier) {
		return part(new Spec.Gpu(null, tier, null, null));
	}

}
