package com.fivemeowtes.pcbuild.builds.infrastructure.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.fivemeowtes.pcbuild.builds.domain.model.Explanation;
import com.fivemeowtes.pcbuild.builds.domain.model.FactChecker;
import com.fivemeowtes.pcbuild.builds.domain.repository.ExplanationRepository;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** ai_explanation 표 (V1__init.sql). 걸린 것은 지표 ④ 집계(#50)에 쓰려고 JSON으로 남긴다. */
@Repository
class ExplanationRepositoryAdapter implements ExplanationRepository {

	private final JdbcClient jdbc;

	private final JsonMapper json;

	ExplanationRepositoryAdapter(JdbcClient jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
	}

	@Override
	public Optional<Explanation> find(long buildId, int revision) {
		return jdbc.sql("SELECT revision, body, model, fact_ok, mismatches FROM ai_explanation WHERE build_id = ? AND revision = ?")
			.params(buildId, revision)
			.query((row, index) -> new Explanation(row.getInt("revision"), row.getString("body"), row.getBoolean("fact_ok"),
					row.getString("model"), mismatchesOf(row.getString("mismatches"))))
			.optional();
	}

	@Override
	public void saveIfAbsent(long buildId, Explanation explanation, LocalDateTime now) {
		String mismatches = explanation.mismatches().isEmpty() ? null : json.writeValueAsString(explanation.mismatches());
		// 같은 번호를 두 곳에서 동시에 써도 먼저 들어간 하나만 남긴다
		jdbc.sql("INSERT IGNORE INTO ai_explanation (build_id, revision, body, model, fact_ok, mismatches, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)")
			.params(buildId, explanation.revision(), explanation.body(), explanation.model(), explanation.factOk(), mismatches, now)
			.update();
	}

	private List<FactChecker.Mismatch> mismatchesOf(String text) {
		return text == null ? List.of() : json.readValue(text, new TypeReference<List<FactChecker.Mismatch>>() {
		});
	}

}
