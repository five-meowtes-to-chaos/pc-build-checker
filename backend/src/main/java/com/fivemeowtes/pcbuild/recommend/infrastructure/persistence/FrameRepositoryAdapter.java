package com.fivemeowtes.pcbuild.recommend.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.fivemeowtes.pcbuild.recommend.domain.model.Frame;
import com.fivemeowtes.pcbuild.recommend.domain.model.FrameTable;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGroup;
import com.fivemeowtes.pcbuild.recommend.domain.model.Resolution;
import com.fivemeowtes.pcbuild.recommend.domain.repository.FrameRepository;

/** 프레임 표를 DB에서 읽는다. */
@Repository
class FrameRepositoryAdapter implements FrameRepository {

	private final JdbcClient jdbc;

	FrameRepositoryAdapter(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public FrameTable findAll() {
		FrameTable table = new FrameTable();
		jdbc.sql("""
				SELECT c.name, g.game_group, g.ray_tracing, f.resolution, f.avg_fps AS fps, f.is_estimated, f.settings, f.measured_on
				FROM gpu_fps f JOIN gpu_chipset c ON c.id = f.chipset_id JOIN bench_game g ON g.id = f.bench_game_id
				""")
			.query((row, index) -> table.gpu(row.getString("name"), group(row), row.getBoolean("ray_tracing"),
					Resolution.valueOf(row.getString("resolution")), frame(row)))
			.list();
		jdbc.sql("""
				SELECT p.name, g.game_group, g.ray_tracing, f.max_fps AS fps, f.is_estimated, f.settings, f.measured_on
				FROM cpu_fps f JOIN part p ON p.id = f.part_id JOIN bench_game g ON g.id = f.bench_game_id
				""")
			.query((row, index) -> table.cpu(row.getString("name"), group(row), row.getBoolean("ray_tracing"), frame(row)))
			.list();
		return table;
	}

	private static GameGroup group(ResultSet row) throws SQLException {
		return GameGroup.valueOf(row.getString("game_group"));
	}

	private static Frame frame(ResultSet row) throws SQLException {
		return new Frame(row.getDouble("fps"), row.getBoolean("is_estimated"), row.getString("settings"),
				row.getObject("measured_on", LocalDate.class));
	}

}
