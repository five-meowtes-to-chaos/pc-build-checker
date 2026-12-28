package com.fivemeowtes.pcbuild.check;

/**
 * 물리 간섭 판정에 필요한 치수만 모은 입력. DB 표(schema-v0.1)와 상관없이 판정 규칙만 시험할 수 있게 따로 둔다.
 * 모르는 값은 0이 아니라 null이다 (API 초안 v0.3 2절). null이면 그 검사는 통과가 아니라 DATA_MISSING 주의가 된다 (05 P9).
 * 각 부품의 owned가 true면 사용자가 이미 쓰고 있는 부품이다. 검사에 걸리는 부품이 모두 owned면 그 검사는 하지 않는다 (API 3-5, 12/24).
 */
public record PhysicalParts(Gpu gpu, Case pcCase, Cooler cooler, Ram ram, Psu psu, Board board) {

    /**
     * @param lengthMm 길이. assumed면 같은 칩셋 중 가장 긴 제품의 길이
     * @param heightMm 높이 (보드 면에서 옆판 쪽)
     * @param thickMm  두께
     * @param assumed  제품을 몰라 가장 긴 제품으로 본 값 (P10)
     * @param legacy   구형 칩셋(가진 부품용 목록). assumed이면서 legacy면 길이가 들어가면 통과 (01 5-1 v2.38)
     */
    public record Gpu(Double lengthMm, Double heightMm, Double thickMm, boolean assumed, boolean legacy, boolean owned) {
    }

    /**
     * @param gpuMaxMm    그래픽카드 최대 길이
     * @param coolerMaxMm CPU 쿨러 최대 높이
     * @param psuMaxMm    파워 최대 길이
     * @param slotCount   확장 슬롯 수. 직접 넣은 케이스면 null로 두고 maxBoard로 정함 (ATX 7, M-ATX 4)
     * @param maxBoard    ATX / M-ATX / M-ITX
     * @param radTopMaxMm 윗면에 달 수 있다고 확인된 라디에이터 최대 크기. 확인 안 됐거나 공랭만이면 null
     */
    public record Case(Double gpuMaxMm, Double coolerMaxMm, Double psuMaxMm, Integer slotCount, String maxBoard,
                       Integer radTopMaxMm, boolean owned) {
    }

    /**
     * @param liquid      일체형 수랭이면 true
     * @param heightMm    공랭 높이
     * @param widthMm     공랭 폭 (쿨러↔그래픽카드)
     * @param radiatorMm  수랭 라디에이터 크기 (240, 360 ...)
     * @param frontMount  사용자가 앞면에 달겠다고 함 (1차는 확인 못 함)
     */
    public record Cooler(boolean liquid, Double heightMm, Double widthMm, Integer radiatorMm, boolean frontMount,
                         boolean owned) {
    }

    /** @param heightMm 램 높이. 스크린샷으로 읽은 램은 모름(null) */
    public record Ram(Double heightMm, boolean owned) {
    }

    public record Psu(Double lengthMm, boolean owned) {
    }

    /**
     * @param formFactor 보드 크기. 스크린샷으로 읽은 보드는 모를 수 있음
     * @param x16SlotPos 그래픽카드를 꽂는 슬롯 위치 (위에서 몇 번째 칸). 모르면 null → 2
     * @param cpuToX16Mm CPU 중심에서 그래픽카드 슬롯까지 거리. 모르면 null → 80 (M-ITX는 판정 못 함)
     */
    public record Board(String formFactor, Integer x16SlotPos, Double cpuToX16Mm, boolean owned) {
    }
}
