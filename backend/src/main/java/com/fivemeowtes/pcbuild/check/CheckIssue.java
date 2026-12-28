package com.fivemeowtes.pcbuild.check;

import java.util.List;

/**
 * 걸린 검사 하나. API 초안 v0.3 3-5 `issues`의 한 줄과 같은 모양 (`fixes`는 간섭 확인 API #42가 붙임).
 *
 * @param check   검사 이름 (GPU_LENGTH, COOLER_RAM, DATA_MISSING ...)
 * @param about   check가 DATA_MISSING일 때 원래 하려던 검사 이름 [제안]. 아니면 null
 * @param verdict WARN 또는 FAIL
 * @param step    3D가 멈추는 곳 (3-1 `step`)
 * @param kinds   걸린 부품 종류 (3-1 `kind`)
 * @param actual  부품 쪽 값 (mm). 값을 몰라 못 쟀으면 null
 * @param limit   케이스·보드 쪽 한계 (mm). 몰랐으면 null
 * @param over    actual − limit. 양수면 넘침, 음수면 남은 여유
 * @param unit    "mm" 또는 null
 * @param message 화면에 그대로 보여 줄 문장
 */
public record CheckIssue(
        String check,
        String about,
        Verdict verdict,
        String step,
        List<String> kinds,
        Double actual,
        Double limit,
        Double over,
        String unit,
        String message) {
}
