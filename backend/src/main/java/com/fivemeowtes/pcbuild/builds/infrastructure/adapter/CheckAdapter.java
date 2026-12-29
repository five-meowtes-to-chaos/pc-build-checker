package com.fivemeowtes.pcbuild.builds.infrastructure.adapter;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.builds.application.port.CheckPort;
import com.fivemeowtes.pcbuild.builds.application.port.PartPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.CheckView;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.LastCheck;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.check.BuildRules;
import com.fivemeowtes.pcbuild.check.CheckResult;
import com.fivemeowtes.pcbuild.check.Fix;
import com.fivemeowtes.pcbuild.check.FixFinder;
import com.fivemeowtes.pcbuild.check.Kind;
import com.fivemeowtes.pcbuild.check.Part;
import com.fivemeowtes.pcbuild.check.PcBuild;
import com.fivemeowtes.pcbuild.check.Verdict;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** 견적을 판정 규칙(check)에 넘기고, 걸린 항목에 고칠 부품을 붙인다. 확인한 기록도 여기서 읽고 쓴다. */
@Component
class CheckAdapter implements CheckPort {

	private final PartPort parts;

	private final JdbcClient jdbc;

	private final JsonMapper json;

	CheckAdapter(PartPort parts, JdbcClient jdbc, JsonMapper json) {
		this.parts = parts;
		this.jdbc = jdbc;
		this.json = json;
	}

	@Override
	public Judged judge(Build build, Map<Long, ListedPart> found) {
		PcBuild pcBuild = RuleParts.toPcBuild(build, found);
		List<CheckResult> results = BuildRules.check(pcBuild);
		return new Judged(name(BuildRules.verdict(results)), BuildRules.stopAt(results), issues(pcBuild, results));
	}

	@Override
	public Map<Long, String> verdictsWith(Build build, Map<Long, ListedPart> found, Collection<ListedPart> candidates) {
		PcBuild pcBuild = RuleParts.toPcBuild(build, found);
		Map<Long, String> verdicts = new HashMap<>();
		candidates.forEach(part -> verdicts.put(part.partId(),
				name(BuildRules.verdict(BuildRules.check(pcBuild.with(RuleParts.listed(part)))))));
		return verdicts;
	}

	@Override
	public String verdictReplacing(Build build, Map<Long, ListedPart> found, BuildItem item, ListedPart replacement) {
		List<BuildItem> items = build.getItems().stream().map(each -> each.equals(item) ? item.replacedBy(replacement) : each).toList();
		Map<Long, ListedPart> all = new HashMap<>(found);
		all.put(replacement.partId(), replacement);
		return name(BuildRules.verdict(BuildRules.check(RuleParts.toPcBuild(build, items, all))));
	}

	@Override
	public void record(Build build, String verdict, List<CheckView.Issue> issues, LocalDateTime now) {
		jdbc.sql("INSERT INTO check_run (build_id, revision, verdict, issues, created_at) VALUES (?, ?, ?, ?, ?)")
			.params(build.getId(), build.getRevision(), verdict, json.writeValueAsString(issues), now)
			.update();
	}

	@Override
	public void copyLast(long fromBuildId, long toBuildId) {
		jdbc.sql("""
				INSERT INTO check_run (build_id, revision, verdict, issues, created_at)
				SELECT ?, revision, verdict, issues, created_at FROM check_run WHERE build_id = ? ORDER BY id DESC LIMIT 1
				""").params(toBuildId, fromBuildId).update();
	}

	@Override
	public Optional<LastCheck> findLast(long buildId) {
		return jdbc.sql("SELECT id, revision, verdict FROM check_run WHERE build_id = ? ORDER BY id DESC LIMIT 1")
			.param(buildId)
			.query((row, index) -> new LastCheck(row.getLong("id"), row.getInt("revision"), row.getString("verdict").equals("FAIL")))
			.optional();
	}

	@Override
	public Judged findRecorded(long checkId) {
		return jdbc.sql("SELECT verdict, issues FROM check_run WHERE id = ?")
			.param(checkId)
			.query((row, index) -> new Judged(row.getString("verdict"), null,
					json.readValue(row.getString("issues"), new TypeReference<List<CheckView.Issue>>() {
					})))
			.single();
	}

	private List<CheckView.Issue> issues(PcBuild build, List<CheckResult> results) {
		Map<Kind, List<Part>> onSale = new EnumMap<>(Kind.class);
		return results.stream()
			.filter(result -> result.verdict() != Verdict.PASS)
			.sorted(Comparator.comparing(CheckResult::verdict).reversed())
			.map(result -> {
				List<Part> candidates = result.kinds()
					.stream()
					.flatMap(kind -> onSale.computeIfAbsent(kind, this::onSale).stream())
					.toList();
				return new CheckView.Issue(result.check().name(), result.verdict().name(), BuildRules.step(result.check()),
						result.kinds().stream().map(RuleParts::toCommon).toList(), result.actual(), result.limit(),
						result.over(), result.unit(), result.message(),
						FixFinder.find(build, result, candidates, BuildRules::check).stream().map(CheckAdapter::toView).toList());
			})
			.toList();
	}

	private List<Part> onSale(Kind kind) {
		return parts.findOnSale(RuleParts.toCommon(kind)).stream().map(RuleParts::listed).toList();
	}

	private static CheckView.Fix toView(Fix fix) {
		return new CheckView.Fix(RuleParts.toCommon(fix.kind()), fix.partId(), fix.name(), fix.priceDiff(),
				fix.verdictAfter().name(), fix.added());
	}

	private static String name(Verdict verdict) {
		return verdict == null ? null : verdict.name();
	}

}
