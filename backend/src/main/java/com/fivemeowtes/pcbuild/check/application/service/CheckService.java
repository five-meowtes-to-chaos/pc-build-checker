package com.fivemeowtes.pcbuild.check.application.service;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.stereotype.Service;

import com.fivemeowtes.pcbuild.check.application.usecase.CheckTarget;
import com.fivemeowtes.pcbuild.check.application.usecase.CheckUseCase;
import com.fivemeowtes.pcbuild.check.application.usecase.JudgementView;
import com.fivemeowtes.pcbuild.check.domain.model.BuildRules;
import com.fivemeowtes.pcbuild.check.domain.model.CheckResult;
import com.fivemeowtes.pcbuild.check.domain.model.Fix;
import com.fivemeowtes.pcbuild.check.domain.model.FixFinder;
import com.fivemeowtes.pcbuild.check.domain.model.Part;
import com.fivemeowtes.pcbuild.check.domain.model.PcBuild;
import com.fivemeowtes.pcbuild.check.domain.model.Verdict;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 추천 규칙 테스트가 진짜 판정을 쓰려고 직접 만들어서 public이다. */
@Service
public class CheckService implements CheckUseCase {

	@Override
	public JudgementView judge(CheckTarget target, Function<Kind, List<CheckTarget.Part>> onSale) {
		PcBuild build = PcBuildAssembler.toPcBuild(target);
		List<CheckResult> results = BuildRules.check(build);
		Map<Kind, List<Part>> found = new EnumMap<>(Kind.class);
		List<JudgementView.Issue> issues = results.stream()
			.filter(result -> result.verdict() != Verdict.PASS)
			.sorted(Comparator.comparing(CheckResult::verdict).reversed())
			.map(result -> {
				List<Part> candidates = result.kinds()
					.stream()
					.flatMap(kind -> found.computeIfAbsent(kind, key -> toParts(onSale.apply(key))).stream())
					.toList();
				return toIssue(result, FixFinder.find(build, result, candidates, BuildRules::check));
			})
			.toList();
		return new JudgementView(name(BuildRules.verdict(results)), BuildRules.stopAt(results), issues);
	}

	@Override
	public String findVerdict(CheckTarget target) {
		return name(BuildRules.verdict(BuildRules.check(PcBuildAssembler.toPcBuild(target))));
	}

	@Override
	public List<JudgementView.Issue> findIssues(CheckTarget target) {
		return BuildRules.check(PcBuildAssembler.toPcBuild(target))
			.stream()
			.filter(result -> result.verdict() != Verdict.PASS)
			.map(result -> toIssue(result, List.of()))
			.toList();
	}

	private static List<Part> toParts(List<CheckTarget.Part> parts) {
		return parts.stream().flatMap(part -> PcBuildAssembler.toParts(part).stream()).toList();
	}

	private static JudgementView.Issue toIssue(CheckResult result, List<Fix> fixes) {
		return new JudgementView.Issue(result.check().name(), result.verdict().name(), BuildRules.step(result.check()),
				result.kinds(), result.actual(), result.limit(), result.over(), result.unit(), result.message(),
				fixes.stream().map(CheckService::toView).toList());
	}

	private static JudgementView.Fix toView(Fix fix) {
		return new JudgementView.Fix(fix.kind(), fix.partId(), fix.name(), fix.priceDiff(), fix.verdictAfter().name(),
				fix.added());
	}

	private static String name(Verdict verdict) {
		return verdict == null ? null : verdict.name();
	}

}
