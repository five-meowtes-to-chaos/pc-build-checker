package com.fivemeowtes.pcbuild.parts;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcUtils;
import org.springframework.stereotype.Repository;

/** 부품과 규격, 지금 가격을 읽는다. 종류마다 규격 표가 달라서 JPA 대신 SQL로 읽는다. */
@Repository
public class PartRepository {

	private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

	// last: 마지막 기록(품절인지), priced: 마지막으로 받은 가격. 시연용으로 채운 값은 지금 가격이 아니라서 뺀다
	private static final String SELECT = """
			SELECT p.id, p.kind, p.name, p.for_sale AND p.active AS sellable,
			       priced.unit_price * p.pack_qty AS amount, priced.price_date, last.sold_out
			FROM part p
			LEFT JOIN LATERAL (
			  SELECT sold_out FROM part_price
			  WHERE part_id = p.id AND NOT is_demo ORDER BY price_date DESC LIMIT 1
			) last ON TRUE
			LEFT JOIN LATERAL (
			  SELECT unit_price, price_date FROM part_price
			  WHERE part_id = p.id AND NOT is_demo AND unit_price IS NOT NULL ORDER BY price_date DESC LIMIT 1
			) priced ON TRUE
			""";

	private final JdbcClient jdbc;

	PartRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** 싼 것부터. 가진 부품용은 가격이 없어서 맨 뒤에 온다. */
	List<Part> findAll(Kind kind, String chipset, boolean includeOwned) {
		List<Part> parts = jdbc.sql(SELECT + """
				WHERE p.kind = :kind AND p.active
				  AND ((p.for_sale AND priced.unit_price IS NOT NULL) OR (:includeOwned AND NOT p.for_sale))
				ORDER BY amount IS NULL, amount, p.id
				""").param("kind", kind.name()).param("includeOwned", includeOwned).query(this::toPart).list();
		List<Part> withSpecs = withSpecs(parts);
		return chipset == null ? withSpecs
				: withSpecs.stream().filter(part -> chipset.equalsIgnoreCase((String) part.spec().get("chipset"))).toList();
	}

	public List<Part> findByIds(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return List.of();
		}
		return withSpecs(jdbc.sql(SELECT + "WHERE p.id IN (:ids)").param("ids", ids).query(this::toPart).list());
	}

	private Part toPart(ResultSet row, int index) throws SQLException {
		LocalDate date = row.getObject("price_date", LocalDate.class);
		Price price = date == null ? null
				: new Price(row.getInt("amount"), date, date.isBefore(LocalDate.now(KOREA)), "NORMAL",
						row.getBoolean("sold_out"));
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

	/** 그래픽카드의 성능과 전력은 칩셋마다 같아서 칩셋 표를 함께 읽는다. */
	private static String specSql(Kind kind) {
		if (kind == Kind.GPU) {
			return """
					SELECT s.*, c.name AS chipset, c.brand, c.tier, c.vram_gb, c.power_w, c.has_422_decode
					FROM gpu_spec s JOIN gpu_chipset c ON c.id = s.chipset_id WHERE s.part_id IN (:ids)
					""";
		}
		return "SELECT * FROM " + kind.specTable() + " WHERE part_id IN (:ids)";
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
