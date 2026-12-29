package com.fivemeowtes.pcbuild.parts.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcUtils;
import org.springframework.stereotype.Repository;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.parts.domain.model.Part;
import com.fivemeowtes.pcbuild.parts.domain.model.PartMalls;
import com.fivemeowtes.pcbuild.parts.domain.model.Price;
import com.fivemeowtes.pcbuild.parts.domain.model.PricePoint;
import com.fivemeowtes.pcbuild.parts.domain.model.Trend;
import com.fivemeowtes.pcbuild.parts.domain.repository.PartRepository;

/** 부품과 규격, 지금 가격을 읽는다. 종류마다 규격 표가 달라서 JPA 대신 SQL로 읽는다. */
@Repository
class PartRepositoryAdapter implements PartRepository {

	// last: 마지막 기록(품절인지), priced: 마지막으로 받은 가격, year: 1년 평균. 시연용으로 채운 값은 진짜 가격이 아니라서 뺀다
	private static final String SELECT = """
			SELECT p.id, p.kind, p.name, p.for_sale AND p.active AS sellable,
			       priced.unit_price * p.pack_qty AS amount, priced.price_date, last.sold_out,
			       priced.unit_price, year.average, year.days
			FROM part p
			LEFT JOIN LATERAL (
			  SELECT sold_out FROM part_price
			  WHERE part_id = p.id AND NOT is_demo ORDER BY price_date DESC LIMIT 1
			) last ON TRUE
			LEFT JOIN LATERAL (
			  SELECT unit_price, price_date FROM part_price
			  WHERE part_id = p.id AND NOT is_demo AND unit_price IS NOT NULL ORDER BY price_date DESC LIMIT 1
			) priced ON TRUE
			LEFT JOIN LATERAL (
			  SELECT AVG(unit_price) AS average, COUNT(unit_price) AS days FROM part_price
			  WHERE part_id = p.id AND NOT is_demo AND price_date > :yearAgo
			) year ON TRUE
			""";

	private final JdbcClient jdbc;

	private final Clock clock;

	PartRepositoryAdapter(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Override
	public List<Part> findAll(Kind kind, String chipset, boolean includeOwned) {
		List<Part> parts = jdbc.sql(SELECT + """
				WHERE p.kind = :kind AND p.active
				  AND ((p.for_sale AND priced.unit_price IS NOT NULL) OR (:includeOwned AND NOT p.for_sale))
				ORDER BY amount IS NULL, amount, p.id
				""").param("yearAgo", yearAgo()).param("kind", kind.name()).param("includeOwned", includeOwned).query(this::toPart).list();
		List<Part> withSpecs = withSpecs(parts);
		return chipset == null ? withSpecs
				: withSpecs.stream().filter(part -> chipset.equalsIgnoreCase((String) part.spec().get("chipset"))).toList();
	}

	@Override
	public List<Part> findByIds(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return List.of();
		}
		return withSpecs(jdbc.sql(SELECT + "WHERE p.id IN (:ids)").param("yearAgo", yearAgo()).param("ids", ids).query(this::toPart).list());
	}

	@Override
	public List<PartMalls> findMalls(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return List.of();
		}
		Map<Long, List<PartMalls.Offer>> offers = new HashMap<>();
		jdbc.sql("""
				SELECT o.part_id, o.mall_name, o.unit_price * p.pack_qty AS amount, o.shipping_fee
				FROM mall_offer o JOIN part p ON p.id = o.part_id
				WHERE o.part_id IN (:ids) ORDER BY o.unit_price, o.id
				""")
			.param("ids", ids)
			.query((row, index) -> offers.computeIfAbsent(row.getLong("part_id"), id -> new ArrayList<>())
				.add(new PartMalls.Offer(row.getString("mall_name"), row.getInt("amount"),
						row.getObject("shipping_fee", Integer.class))))
			.list();
		return jdbc.sql("SELECT id, danawa_pcode FROM part WHERE id IN (:ids)")
			.param("ids", ids)
			.query((row, index) -> new PartMalls(row.getLong("id"), row.getString("danawa_pcode"),
					offers.getOrDefault(row.getLong("id"), List.of())))
			.list();
	}

	@Override
	public List<PricePoint> findPrices(long partId, int days) {
		return jdbc.sql("""
				SELECT pp.price_date, pp.unit_price * p.pack_qty AS amount, pp.is_demo
				FROM part_price pp JOIN part p ON p.id = pp.part_id
				WHERE pp.part_id = ? AND pp.price_date >= ? AND pp.unit_price IS NOT NULL
				ORDER BY pp.price_date
				""")
			.params(partId, LocalDate.now(clock).minusDays(days))
			.query((row, index) -> new PricePoint(row.getObject("price_date", LocalDate.class), row.getInt("amount"),
					row.getBoolean("is_demo")))
			.list();
	}

	private LocalDate yearAgo() {
		return LocalDate.now(clock).minusYears(1);
	}

	private Part toPart(ResultSet row, int index) throws SQLException {
		LocalDate date = row.getObject("price_date", LocalDate.class);
		Price price = date == null ? null
				: new Price(row.getInt("amount"), date, date.isBefore(LocalDate.now(clock)),
						Trend.of(row.getInt("unit_price"), row.getDouble("average"), row.getInt("days")), row.getBoolean("sold_out"));
		return new Part(row.getLong("id"), Kind.valueOf(row.getString("kind")), row.getString("name"),
				row.getBoolean("sellable"), price, Map.of());
	}

	private List<Part> withSpecs(List<Part> parts) {
		Map<Long, Map<String, Object>> specs = new LinkedHashMap<>();
		for (Kind kind : Kind.values()) {
			List<Long> ids = parts.stream().filter(part -> part.kind() == kind).map(Part::id).toList();
			if (!ids.isEmpty()) {
				jdbc.sql(specSql(kind)).param("ids", ids).query((row, index) -> specs.put(row.getLong("part_id"), toSpec(row))).list();
			}
		}
		return parts.stream()
			.map(part -> new Part(part.id(), part.kind(), part.name(), part.sellable(), part.price(),
					specs.getOrDefault(part.id(), Map.of())))
			.toList();
	}

	/** 규격 표는 종류마다 다르다(예: cpu_spec). 그래픽카드의 성능과 전력은 칩셋마다 같아서 칩셋 표를 함께 읽는다. */
	private static String specSql(Kind kind) {
		if (kind == Kind.GPU) {
			return """
					SELECT s.*, c.name AS chipset, c.brand, c.tier, c.vram_gb, c.power_w, c.has_422_decode
					FROM gpu_spec s JOIN gpu_chipset c ON c.id = s.chipset_id WHERE s.part_id IN (:ids)
					""";
		}
		if (kind == Kind.CPU) {
			return "SELECT s.*, p.tier FROM cpu_spec s JOIN part p ON p.id = s.part_id WHERE s.part_id IN (:ids)";
		}
		return "SELECT * FROM " + kind.name().toLowerCase() + "_spec" + " WHERE part_id IN (:ids)";
	}

	private static Map<String, Object> toSpec(ResultSet row) throws SQLException {
		Map<String, Object> spec = new LinkedHashMap<>();
		ResultSetMetaData columns = row.getMetaData();
		for (int i = 1; i <= columns.getColumnCount(); i++) {
			String column = columns.getColumnLabel(i);
			if (!column.equals("part_id") && !column.equals("chipset_id")) {
				spec.put(JdbcUtils.convertUnderscoreNameToPropertyName(column), row.getObject(i));
			}
		}
		return spec;
	}

}
