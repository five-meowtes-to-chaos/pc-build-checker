package com.fivemeowtes.pcbuild.check;

/**
 * 판정에 쓰는 부품 값. 칸 이름과 뜻은 V1__init.sql과 같다.
 * 모르는 값은 0이 아니라 null이다. 0으로 넣으면 잘못 통과한다.
 */
public sealed interface Spec {

	Kind kind();

	/** ramTypes: "DDR5" 또는 "DDR4/DDR5". tier: part.tier, 가진 부품용은 null */
	record Cpu(String socket, String ramTypes, Integer maxPowerW, String tier) implements Spec {
		public Kind kind() {
			return Kind.CPU;
		}
	}

	/** m2Slots: SSD를 꽂는 M.2 슬롯 수. 무선랜용은 세지 않는다 */
	record Board(String socket, String chipset, String formFactor, String ramType, Integer m2Slots) implements Spec {
		public Kind kind() {
			return Kind.BOARD;
		}
	}

	record Ram(String ramType, Integer totalGb) implements Spec {
		public Kind kind() {
			return Kind.RAM;
		}
	}

	record Storage(Integer capacityGb) implements Spec {
		public Kind kind() {
			return Kind.STORAGE;
		}
	}

	record Psu(Integer watt, String efficiency) implements Spec {
		public Kind kind() {
			return Kind.PSU;
		}
	}

	record Cooler(Integer tdpW) implements Spec {
		public Kind kind() {
			return Kind.COOLER;
		}
	}

	record Case(String maxBoard, String frontType, Boolean hasIntakeFan) implements Spec {
		public Kind kind() {
			return Kind.CASE;
		}
	}

	/** powerW: 제품이 아니라 칩셋의 공식 전력 */
	record Gpu(String chipset, String tier, Integer powerW, Integer recommendedPsuW) implements Spec {
		public Kind kind() {
			return Kind.GPU;
		}
	}

}
