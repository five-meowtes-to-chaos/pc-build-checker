package com.fivemeowtes.pcbuild.builds.infrastructure.persistence;

import java.time.LocalDateTime;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.fivemeowtes.pcbuild.builds.domain.model.PurchaseRoute;
import com.fivemeowtes.pcbuild.builds.domain.repository.PurchaseRepository;

@Repository
class PurchaseRepositoryAdapter implements PurchaseRepository {

	private final JdbcClient jdbc;

	PurchaseRepositoryAdapter(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public void save(long buildId, long checkId, PurchaseRoute route, int partsTotal, LocalDateTime now) {
		jdbc.sql("INSERT INTO purchase_demo (build_id, check_run_id, route, parts_total, fee, fee_basis, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)")
			.params(buildId, checkId, route.name(), partsTotal, route.feeOf(partsTotal), route.feeBasis(), now)
			.update();
	}

}
