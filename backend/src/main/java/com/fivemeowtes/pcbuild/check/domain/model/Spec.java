package com.fivemeowtes.pcbuild.check.domain.model;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 판정에 쓰는 부품 값. 칸 이름과 뜻은 V1__init.sql과 같다.
 * 모르는 값은 0이 아니라 null이다. 0으로 넣으면 잘못 통과한다.
 * 치수(mm) 칸은 물리 간섭 판정(PhysicalCheck)이 쓴다. 치수 없이 만드는 생성자는 치수를 모름(null)으로 둔다.
 */
public sealed interface Spec {

	Kind kind();

	/** ramTypes: "DDR5" 또는 "DDR4/DDR5". tier: part.tier, 가진 부품용은 null */
	record Cpu(String socket, String ramTypes, Integer maxPowerW, String tier) implements Spec {
		public Kind kind() {
			return Kind.CPU;
		}
	}

	/**
	 * m2Slots: SSD를 꽂는 M.2 슬롯 수. 무선랜용은 세지 않는다.
	 * x16SlotPos: 그래픽카드 슬롯이 위에서 몇 번째 칸인가. cpuToX16Mm: CPU 중심에서 그래픽카드 슬롯 중심까지
	 */
	record Board(String socket, String chipset, String formFactor, String ramType, Integer m2Slots,
			Integer x16SlotPos, Double cpuToX16Mm) implements Spec {
		public Board(String socket, String chipset, String formFactor, String ramType, Integer m2Slots) {
			this(socket, chipset, formFactor, ramType, m2Slots, null, null);
		}

		public Kind kind() {
			return Kind.BOARD;
		}
	}

	record Ram(String ramType, Integer totalGb, Double heightMm) implements Spec {
		public Ram(String ramType, Integer totalGb) {
			this(ramType, totalGb, null);
		}

		public Kind kind() {
			return Kind.RAM;
		}
	}

	record Storage(Integer capacityGb) implements Spec {
		public Kind kind() {
			return Kind.STORAGE;
		}
	}

	record Psu(Integer watt, String efficiency, Double lengthMm) implements Spec {
		public Psu(Integer watt, String efficiency) {
			this(watt, efficiency, null);
		}

		public Kind kind() {
			return Kind.PSU;
		}
	}

	/** coolerType: AIR LIQUID. heightMm는 공랭만, radFans는 수랭만 (2=240mm급, 3=360mm급) */
	record Cooler(Integer tdpW, String coolerType, Double widthMm, Double heightMm, Integer radFans) implements Spec {
		public Cooler(Integer tdpW) {
			this(tdpW, null, null, null, null);
		}

		public boolean isLiquid() {
			return "LIQUID".equals(coolerType);
		}

		public Kind kind() {
			return Kind.COOLER;
		}
	}

	/** slotCount: 가로 확장 슬롯 수. radTopFans: 윗면에 들어간다고 확인된 최대 (2=240mm 3=360mm 0=수랭 불가) */
	record Case(String maxBoard, String frontType, Boolean hasIntakeFan, Double gpuMaxMm, Double coolerMaxMm,
			Double psuMaxMm, Integer slotCount, Integer radTopFans) implements Spec {
		public Case(String maxBoard, String frontType, Boolean hasIntakeFan) {
			this(maxBoard, frontType, hasIntakeFan, null, null, null, null, null);
		}

		public Kind kind() {
			return Kind.CASE;
		}
	}

	/**
	 * powerW: 제품이 아니라 칩셋의 공식 전력.
	 * assumed: 제품을 몰라 같은 칩셋 중 가장 긴 제품의 치수를 넣었다 (05 P10, S4 assumed)
	 */
	record Gpu(String chipset, String tier, Integer powerW, Integer recommendedPsuW, Double lengthMm, Double thickMm,
			Double heightMm, boolean assumed) implements Spec {
		public Gpu(String chipset, String tier, Integer powerW, Integer recommendedPsuW) {
			this(chipset, tier, powerW, recommendedPsuW, null, null, null, false);
		}

		public Kind kind() {
			return Kind.GPU;
		}
	}

}
