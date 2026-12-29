package com.fivemeowtes.pcbuild.builds.application.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.fivemeowtes.pcbuild.builds.application.port.ExplanationWriterPort;
import com.fivemeowtes.pcbuild.builds.application.port.ExplanationWriterPort.WriteFailedException;
import com.fivemeowtes.pcbuild.builds.application.port.ExplanationWriterPort.Written;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.application.usecase.CheckView;
import com.fivemeowtes.pcbuild.builds.application.usecase.ExplanationUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.ExplanationView;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.Explanation;
import com.fivemeowtes.pcbuild.builds.domain.model.ExplanationFacts;
import com.fivemeowtes.pcbuild.builds.domain.model.FactChecker;
import com.fivemeowtes.pcbuild.builds.domain.model.ItemPrice;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.builds.domain.repository.ExplanationRepository;
import com.fivemeowtes.pcbuild.common.domain.DomainException;

/**
 * AI 설명 (API 초안 3-6, 05 P19). Gemini는 몇 초 걸려서 트랜잭션을 열어 둔 채 부르지 않는다.
 * 틀리면 한 번 다시 쓰고, 또 틀리면 설명만 숨긴다. 판정과 숫자는 견적 읽기에서 그대로 나온다.
 */
@Service
class ExplanationService implements ExplanationUseCase {

	/** 처음 쓰기 + 다시 쓰기 한 번 (05 P18 · P19) */
	static final int TRIES = 2;

	private final BuildRepository builds;

	private final BuildViewAssembler views;

	private final ExplanationRepository explanations;

	private final ExplanationWriterPort writer;

	private final Clock clock;

	ExplanationService(BuildRepository builds, BuildViewAssembler views, ExplanationRepository explanations,
			ExplanationWriterPort writer, Clock clock) {
		this.builds = builds;
		this.views = views;
		this.explanations = explanations;
		this.writer = writer;
		this.clock = clock;
	}

	@Override
	public ExplanationView explain(String code) {
		Build build = builds.findByCode(code).orElseThrow(() -> DomainException.notFound("없는 견적이에요"));
		// Gemini 하루 한도를 아끼려고 같은 번호의 설명은 다시 쓰지 않는다 (API 초안 3-6)
		var saved = explanations.find(build.getId(), build.getRevision());
		if (saved.isPresent()) {
			return toView(saved.get());
		}
		ExplanationFacts facts = factsOf(views.toView(build));
		Explanation written = write(build.getRevision(), facts);
		explanations.saveIfAbsent(build.getId(), written, LocalDateTime.now(clock));
		return toView(explanations.find(build.getId(), build.getRevision()).orElse(written));
	}

	/** 한도를 넘었거나 답이 없는 것도 한 번 다시 묻는다. 두 번 다 답이 없으면 저장하지 않고 503 */
	private Explanation write(int revision, ExplanationFacts facts) {
		List<FactChecker.Mismatch> mistakes = List.of();
		Explanation last = null;
		for (int i = 0; i < TRIES; i++) {
			Written answer;
			try {
				answer = writer.write(facts, mistakes);
			}
			catch (WriteFailedException e) {
				continue;
			}
			mistakes = FactChecker.check(answer.body(), facts);
			last = Explanation.checked(revision, answer.body(), answer.model(), mistakes);
			if (last.factOk()) {
				return last;
			}
		}
		if (last == null) {
			throw DomainException.unavailable("AI_UNAVAILABLE", "지금은 설명을 만들 수 없어요. 견적은 그대로 쓸 수 있어요");
		}
		return last;
	}

	static ExplanationView toView(Explanation explanation) {
		return new ExplanationView(explanation.revision(), explanation.body(), explanation.factOk());
	}

	/** 견적 읽기(3-3)와 같은 값으로 사실을 모은다. 화면에 보이는 숫자와 설명의 숫자가 같아야 하기 때문이다 */
	static ExplanationFacts factsOf(BuildView view) {
		List<ExplanationFacts.Line> items = view.items().stream().map(ExplanationService::lineOf).toList();
		List<ExplanationFacts.Issue> issues = view.issues().stream().map(ExplanationService::issueOf).toList();
		return new ExplanationFacts(view.conditions(), view.budget(), view.total(), items, view.verdict(), issues,
				performanceOf(view.performance()));
	}

	/** 예상 성능(#34)에서 설명에 쓸 수 있는 값. 자료가 없으면 숫자 없이 안내만 넘긴다 */
	private static Map<String, Object> performanceOf(BuildView.Performance performance) {
		if (performance == null) {
			return null;
		}
		Map<String, Object> values = new LinkedHashMap<>();
		values.put("level", performance.level());
		values.put("target", performance.target());
		values.put("value", performance.value());
		values.put("unit", performance.unit());
		values.put("gpuFps", performance.gpuFps());
		values.put("cpuFps", performance.cpuFps());
		values.put("bottleneck", performance.bottleneck() == null ? null : performance.bottleneck().name());
		values.put("estimated", performance.estimated());
		values.put("notice", performance.notice());
		return values;
	}

	private static ExplanationFacts.Line lineOf(Map<String, Object> item) {
		Object name = item.get("name") != null ? item.get("name") : item.get("customName");
		Integer price = item.get("price") instanceof ItemPrice itemPrice ? itemPrice.amount() : null;
		int quantity = item.get("quantity") instanceof Number number ? number.intValue() : 1;
		return new ExplanationFacts.Line(String.valueOf(item.get("kind")), name == null ? null : name.toString(), price,
				quantity, Boolean.TRUE.equals(item.get("owned")));
	}

	private static ExplanationFacts.Issue issueOf(CheckView.Issue issue) {
		List<Integer> priceDiffs = issue.fixes() == null ? List.of()
				: issue.fixes().stream().map(CheckView.Fix::priceDiff).toList();
		return new ExplanationFacts.Issue(issue.verdict(), issue.message(), issue.actual(), issue.limit(), issue.over(),
				issue.unit(), priceDiffs);
	}

}
