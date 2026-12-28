package com.fivemeowtes.pcbuild;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class BackendApplicationTests {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void 서버가_켜지고_MySQL_8_4에_표_21개가_만들어진다() {
		assertThat(jdbc.queryForObject("SELECT VERSION()", String.class)).startsWith("8.4.");
		assertThat(jdbc.queryForObject("""
				SELECT COUNT(*) FROM information_schema.tables
				WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'
				""", Integer.class)).isEqualTo(21);
	}

}
