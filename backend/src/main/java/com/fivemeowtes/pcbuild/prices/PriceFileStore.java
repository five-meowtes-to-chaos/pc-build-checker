package com.fivemeowtes.pcbuild.prices;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 수집 파일을 DB에 넣는다. 같은 파일을 다시 넣어도 결과가 같다. */
@Repository
class PriceFileStore {

	private static final Logger log = LoggerFactory.getLogger(PriceFileStore.class);

	private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

	private final JdbcClient jdbc;

	PriceFileStore(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** 넣은 가격 수를 돌려준다. 하나라도 잘못되면 이 파일은 하나도 넣지 않는다. */
	@Transactional
	int save(PriceFile file) {
		saveRun(file);
		int saved = 0;
		for (PriceFile.Item item : file.prices()) {
			Optional<Long> partId = jdbc.sql("SELECT id FROM part WHERE danawa_pcode = ?")
				.param(item.pcode())
				.query(Long.class)
				.optional();
			if (partId.isEmpty() || item.unitPrice() <= 0) {
				log.warn("가격을 넣지 않음: 상품번호 {}, {}원", item.pcode(), item.unitPrice());
				continue;
			}
			savePrice(partId.get(), item);
			saveOffers(partId.get(), item);
			saved++;
		}
		return saved;
	}

	private void saveRun(PriceFile file) {
		String failures = file.failures().stream().map(f -> f.pcode() + ": " + f.reason()).collect(Collectors.joining("\n"));
		String note = file.stopReason() == null ? failures : "멈춤: " + file.stopReason() + "\n" + failures;
		jdbc.sql("""
				INSERT INTO collect_run (run_date, batch_no, started_at, finished_at, ok_count, fail_count, fail_note)
				VALUES (?, ?, ?, ?, ?, ?, ?) AS new
				ON DUPLICATE KEY UPDATE finished_at = new.finished_at, ok_count = new.ok_count,
				  fail_count = new.fail_count, fail_note = new.fail_note
				""")
			.params(file.runDate(), file.batchNo(), korean(file.startedAt()), korean(file.finishedAt()), file.okCount(),
					file.failCount(), note.isBlank() ? null : note)
			.update();
	}

	/** 같은 날 시연용 값이 있으면 진짜 가격으로 바꾼다. */
	private void savePrice(long partId, PriceFile.Item item) {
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
	private void saveOffers(long partId, PriceFile.Item item) {
		LocalDateTime collectedAt = korean(item.collectedAt());
		boolean hasNewer = jdbc.sql("SELECT EXISTS (SELECT 1 FROM mall_offer WHERE part_id = ? AND collected_at > ?)")
			.params(partId, collectedAt)
			.query(Boolean.class)
			.single();
		List<PriceFile.Offer> offers = item.offers();
		if (offers.isEmpty() || hasNewer) {
			return;
		}
		jdbc.sql("DELETE FROM mall_offer WHERE part_id = ?").param(partId).update();
		for (PriceFile.Offer offer : offers) {
			jdbc.sql("INSERT INTO mall_offer (part_id, mall_name, unit_price, shipping_fee, collected_at) VALUES (?, ?, ?, ?, ?)")
				.params(partId, offer.mallName(), offer.unitPrice(), offer.shippingFee(), collectedAt)
				.update();
		}
	}

	private static LocalDateTime korean(OffsetDateTime time) {
		return time == null ? null : time.atZoneSameInstant(KOREA).toLocalDateTime();
	}

}
