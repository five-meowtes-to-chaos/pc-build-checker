package com.fivemeowtes.pcbuild.builds.application.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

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
import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * AI 설명 (API 초안 3-6, 05 P19). 견적과 사실은 짧은 읽기 트랜잭션 안에서 모으고(부품 목록이 지연 로딩이라),
 * Gemini는 몇 초 걸려서 트랜잭션을 닫은 뒤에 부른다.
 * 틀리면 한 번 다시 쓰고, 또 틀리면 설명만 숨긴다. 판정과 숫자는 견적 읽기에서 그대로 나온다.
 */
@Service
class ExplanationService implements ExplanationUseCase {

	/** 처음 쓰기 + 다시 쓰기 한 번 (05 P18 · P19) */
	static final int TRIES = 2;

	/** 설명에 영어 코드가 나오지 않게 우리말로 넘긴다 */
	private static final Map<String, String> REQUIREMENTS = Map.of("RAM", "램", "VRAM", "그래픽카드 메모리", "DECODER",
			"10비트 4:2:2 영상 재생");

	private static final Map<String, String> LEVELS = Map.of("GOOD", "쾌적", "OK", "가능", "HARD", "버거움");

	private final BuildRepository builds;

	private final BuildViewAssembler views;

	private final ExplanationRepository explanations;

	private final ExplanationWriterPort writer;

	private final Clock clock;

	private final TransactionTemplate readOnly;

	ExplanationService(BuildRepository builds, BuildViewAssembler views, ExplanationRepository explanations,
			ExplanationWriterPort writer, Clock clock, PlatformTransactionManager transactions) {
		this.builds = builds;
		this.views = views;
		this.explanations = explanations;
		this.writer = writer;
		this.clock = clock;
		this.readOnly = new TransactionTemplate(transactions);
		this.readOnly.setReadOnly(true);
	}

	/** 트랜잭션 안에서 읽은 것. 저장된 설명이 있으면 facts는 null */
	private record Loaded(long buildId, int revision, Explanation saved, ExplanationFacts facts) {
	}

	@Override
	public ExplanationView explain(String code) {
		Loaded loaded = readOnly.execute(status -> load(code));
		if (loaded.saved() != null) {
			return toView(loaded.saved());
		}
		Explanation written = write(loaded.revision(), loaded.facts());
		explanations.saveIfAbsent(loaded.buildId(), written, LocalDateTime.now(clock));
		return toView(explanations.find(loaded.buildId(), loaded.revision()).orElse(written));
	}

	private Loaded load(String code) {
		Build build = builds.findByCode(code).orElseThrow(() -> DomainException.notFound("없는 견적이에요"));
		// Gemini 하루 한도를 아끼려고 같은 번호의 설명은 다시 쓰지 않는다 (API 초안 3-6)
		Explanation saved = explanations.find(build.getId(), build.getRevision()).orElse(null);
		ExplanationFacts facts = saved == null ? factsOf(views.toView(build)) : null;
		return new Loaded(build.getId(), build.getRevision(), saved, facts);
	}

	/**
	 * 틀리면 한 번 다시 쓰고, 두 번 다 틀리면 숨긴다 (05 P19).
	 * 한 번이라도 답이 없었으면 두 번 다 틀린 것이 아니라서 저장하지 않고 503을 준다. 다음에 다시 쓸 수 있다.
	 */
	private Explanation write(int revision, ExplanationFacts facts) {
		List<FactChecker.Mismatch> mistakes = List.of();
		Explanation last = null;
		boolean noAnswer = false;
		for (int i = 0; i < TRIES; i++) {
			Written answer;
			try {
				answer = writer.write(facts, mistakes);
			}
			catch (WriteFailedException e) {
				noAnswer = true;
				continue;
			}
			mistakes = FactChecker.check(answer.body(), facts);
			last = Explanation.checked(revision, answer.body(), answer.model(), mistakes);
			if (last.factOk()) {
				return last;
			}
		}
		if (last == null || noAnswer) {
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
	/** 디코더는 숫자가 없다 */
	private static Map<String, Object> requirementOf(BuildView.Requirement requirement) {
		String name = REQUIREMENTS.get(requirement.name());
		return requirement.needed() == null ? Map.of("name", name, "ok", requirement.ok())
				: Map.of("name", name, "needed", requirement.needed(), "actual", requirement.actual(), "unit", requirement.unit(), "ok",
						requirement.ok());
	}

	static Map<String, Object> performanceOf(BuildView.Performance performance) {
		if (performance == null) {
			return null;
		}
		Map<String, Object> values = new LinkedHashMap<>();
		values.put("level", performance.level() == null ? null : LEVELS.get(performance.level()));
		// "가능"만 넘기면 목표를 채웠다는 뜻으로 읽어서, 모자랄 때는 따로 적는다. 그대로 옮겨 써도 자연스럽게 문장으로 넘긴다
		if (performance.level() != null && !"GOOD".equals(performance.level())) {
			values.put("goal", "목표에 모자라요");
		}
		values.put("target", performance.target());
		values.put("value", performance.value());
		values.put("unit", "fps".equals(performance.unit()) ? "프레임" : performance.unit());
		values.put("gpuFps", performance.gpuFps());
		values.put("cpuFps", performance.cpuFps());
		values.put("bottleneck", performance.bottleneck() == null ? null : performance.bottleneck() == Kind.GPU ? "그래픽카드" : "CPU");
		values.put("estimated", performance.estimated());
		values.put("notice", performance.notice());
		// 다른 제품을 권하지 않게 fix는 넘기지 않는다
		if (performance.requirements() != null) {
			values.put("requirements", performance.requirements()
				.stream()
				.map(ExplanationService::requirementOf)
				.toList());
		}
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
