package com.fivemeowtes.pcbuild.parts.infrastructure.persistence;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.fivemeowtes.pcbuild.parts.domain.model.PriceBatch;
import com.fivemeowtes.pcbuild.parts.domain.repository.PriceRepository;

/** 모은 가격을 DB에 넣는다. 같은 것을 다시 넣어도 결과가 같다. */
@Repository
class PriceRepositoryAdapter implements PriceRepository {

	private final JdbcClient jdbc;

	private final Clock clock;

	PriceRepositoryAdapter(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Override
	public Optional<Long> findPartId(String pcode) {
		return jdbc.sql("SELECT id FROM part WHERE danawa_pcode = ?").param(pcode).query(Long.class).optional();
	}

	@Override
	public void saveRun(PriceBatch batch) {
		jdbc.sql("""
				INSERT INTO collect_run (run_date, batch_no, started_at, finished_at, ok_count, fail_count, fail_note)
				VALUES (?, ?, ?, ?, ?, ?, ?) AS new
				ON DUPLICATE KEY UPDATE finished_at = new.finished_at, ok_count = new.ok_count,
				  fail_count = new.fail_count, fail_note = new.fail_note
				""")
			.params(batch.runDate(), batch.batchNo(), korean(batch.startedAt()), korean(batch.finishedAt()), batch.okCount(),
					batch.failCount(), batch.failNote())
			.update();
	}

	@Override
	public void savePrice(long partId, PriceBatch.Item item) {
		jdbc.sql("""
				INSERT INTO part_price (part_id, price_date, unit_price, mall_count, collected_at)
				VALUES (?, ?, ?, ?, ?) AS new
				ON DUPLICATE KEY UPDATE unit_price = new.unit_price, sold_out = FALSE, mall_count = new.mall_count,
				  is_demo = FALSE, collected_at = new.collected_at
				""")
			.params(partId, item.priceDate(), item.unitPrice(), item.mallCount(), korean(item.collectedAt()))
			.update();
	}

	/** 쇼핑몰별 가격은 가장 최근 것만 둔다. 이번에 못 읽었거나 지난 파일이면 있던 것을 그대로 둔다. */
	@Override
	public void saveOffers(long partId, PriceBatch.Item item) {
		LocalDateTime collectedAt = korean(item.collectedAt());
		boolean hasNewer = jdbc.sql("SELECT EXISTS (SELECT 1 FROM mall_offer WHERE part_id = ? AND collected_at > ?)")
			.params(partId, collectedAt)
			.query(Boolean.class)
			.single();
		List<PriceBatch.Offer> offers = item.offers();
		if (offers.isEmpty() || hasNewer) {
			return;
		}
		jdbc.sql("DELETE FROM mall_offer WHERE part_id = ?").param(partId).update();
		for (PriceBatch.Offer offer : offers) {
			jdbc.sql("INSERT INTO mall_offer (part_id, mall_name, unit_price, shipping_fee, collected_at) VALUES (?, ?, ?, ?, ?)")
				.params(partId, offer.mallName(), offer.unitPrice(), offer.shippingFee(), collectedAt)
				.update();
		}
	}

	private LocalDateTime korean(OffsetDateTime time) {
		return time == null ? null : time.atZoneSameInstant(clock.getZone()).toLocalDateTime();
	}

}
