package com.fivemeowtes.pcbuild.builds.domain.model;

import java.util.List;

/**
 * 견적 한 번호(revision)의 AI 설명. 같은 번호면 다시 만들지 않는다 (API 초안 3-6).
 *
 * @param body       두 번 써도 사실과 다르면 null. 화면은 "설명을 만들지 못했어요"를 보인다 (05 P19)
 * @param mismatches 마지막으로 쓴 글에서 걸린 것. 맞으면 빈 목록
 */
public record Explanation(int revision, String body, boolean factOk, String model, List<FactChecker.Mismatch> mismatches) {

	public Explanation {
		mismatches = List.copyOf(mismatches);
	}

	public static Explanation checked(int revision, String body, String model, List<FactChecker.Mismatch> mismatches) {
		boolean ok = mismatches.isEmpty();
		return new Explanation(revision, ok ? body : null, ok, model, mismatches);
	}

}
