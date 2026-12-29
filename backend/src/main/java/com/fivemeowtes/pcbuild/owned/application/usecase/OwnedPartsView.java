package com.fivemeowtes.pcbuild.owned.application.usecase;

import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.owned.domain.model.ReadOutcome;

/** 밖에 보여 주는 스크린샷 읽기 결과. 모양은 API 초안 v0.3 3-9와 같다. */
public record OwnedPartsView(String device, List<PartView> parts, List<NoticeView> notices) {

	public record PartView(Kind kind, String readText, String match, List<CandidateView> candidates,
			Map<String, Object> spec, Boolean has422Decode) {
	}

	public record CandidateView(long partId, String name) {
	}

	public record NoticeView(String code, Kind kind, String message, String next) {
	}

	public static OwnedPartsView of(ReadOutcome outcome) {
		return new OwnedPartsView(outcome.device(), outcome.parts()
			.stream()
			.map(part -> new PartView(part.kind(), part.readText(), part.match().name(),
					part.candidates().stream().map(c -> new CandidateView(c.partId(), c.name())).toList(), part.spec(),
					part.has422Decode()))
			.toList(),
				outcome.notices()
					.stream()
					.map(notice -> new NoticeView(notice.code(), notice.kind(), notice.message(), notice.next()))
					.toList());
	}

}
