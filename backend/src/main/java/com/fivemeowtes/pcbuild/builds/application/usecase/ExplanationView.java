package com.fivemeowtes.pcbuild.builds.application.usecase;

/**
 * 밖에 보여 주는 AI 설명 (API 초안 3-6). 견적 읽기(3-3)의 explanation 칸도 이 모양이다.
 *
 * @param body 사실과 다르면 null. 화면은 "설명을 만들지 못했어요"를 보인다 (05 P19)
 */
public record ExplanationView(int revision, String body, boolean factOk) {
}
