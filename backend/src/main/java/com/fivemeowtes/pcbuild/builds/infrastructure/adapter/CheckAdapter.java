package com.fivemeowtes.pcbuild.builds.infrastructure.adapter;

import java.time.LocalDateTime;
import java.util.Collection;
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
import com.fivemeowtes.pcbuild.check.application.usecase.CheckTarget;
import com.fivemeowtes.pcbuild.check.application.usecase.CheckUseCase;
import com.fivemeowtes.pcbuild.check.application.usecase.JudgementView;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** 견적을 간섭 확인(check)에 넘기고, 고칠 후보로 오늘 살 수 있는 부품을 준다. 확인한 기록도 여기서 읽고 쓴다. */
@Component
class CheckAdapter implements CheckPort {

	private final CheckUseCase check;

	private final PartPort parts;

	private final JdbcClient jdbc;

	private final JsonMapper json;

	CheckAdapter(CheckUseCase check, PartPort parts, JdbcClient jdbc, JsonMapper json) {
		this.check = check;
		this.parts = parts;
		this.jdbc = jdbc;
		this.json = json;
	}

	@Override
	public Judged judge(Build build, Map<Long, ListedPart> found) {
		JudgementView judged = check.judge(CheckTargets.of(build, found),
				kind -> parts.findOnSale(kind).stream().map(CheckTargets::listed).toList());
		return new Judged(judged.verdict(), judged.stopAt(), judged.issues().stream().map(CheckAdapter::toView).toList());
	}

	@Override
	public Map<Long, String> verdictsWith(Build build, Map<Long, ListedPart> found, Collection<ListedPart> candidates) {
		CheckTarget target = CheckTargets.of(build, found);
		Map<Long, String> verdicts = new HashMap<>();
		candidates.forEach(part -> verdicts.put(part.partId(), check.findVerdict(target.with(CheckTargets.listed(part)))));
		return verdicts;
	}

	@Override
	public String verdictReplacing(Build build, Map<Long, ListedPart> found, BuildItem item, ListedPart replacement) {
		List<BuildItem> items = build.getItems().stream().map(each -> each.equals(item) ? item.replacedBy(replacement) : each).toList();
		Map<Long, ListedPart> all = new HashMap<>(found);
		all.put(replacement.partId(), replacement);
		return check.findVerdict(CheckTargets.of(build, items, all));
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

	private static CheckView.Issue toView(JudgementView.Issue issue) {
		return new CheckView.Issue(issue.check(), issue.verdict(), issue.step(), issue.kinds(), issue.actual(), issue.limit(),
				issue.over(), issue.unit(), issue.message(), issue.fixes().stream().map(CheckAdapter::toView).toList());
	}

	private static CheckView.Fix toView(JudgementView.Fix fix) {
		return new CheckView.Fix(fix.kind(), fix.partId(), fix.name(), fix.priceDiff(), fix.verdictAfter(), fix.added());
	}

}
