package com.fivemeowtes.pcbuild.builds.infrastructure.adapter;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.builds.application.port.CheckPort;
import com.fivemeowtes.pcbuild.builds.domain.model.LastCheck;

/** 간섭 확인 컨텍스트에 아직 공개 UseCase가 없어 기록 표를 바로 읽는다. #42에서 UseCase가 생기면 이 파일만 바꾼다. */
@Component
class CheckAdapter implements CheckPort {

	private final JdbcClient jdbc;

	CheckAdapter(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public Optional<LastCheck> findLast(long buildId) {
		return jdbc.sql("SELECT revision, verdict FROM check_run WHERE build_id = ? ORDER BY id DESC LIMIT 1")
			.param(buildId)
			.query((row, index) -> new LastCheck(row.getInt("revision"), row.getString("verdict").equals("FAIL")))
			.optional();
	}

}
