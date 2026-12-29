package com.fivemeowtes.pcbuild.owned.domain.model;

/**
 * 맞추기에 쓰는 4칸. 화면에도 readText로 그대로 보여 준다.
 *
 * @param board          기본 보드 제조업체와 제품을 이은 것
 * @param gpu            그래픽카드 이름. 외장이 있으면 외장, 내장 그래픽만 있으면 그 이름이고 integratedOnly가 true
 * @param gpuMemoryGb    작업 관리자의 전용 GPU 메모리 전체(GB). 8GB와 16GB를 구분할 때 쓴다
 */
public record ReadText(String cpu, String board, String ram, String gpu, boolean integratedOnly, Double gpuMemoryGb) {
}
