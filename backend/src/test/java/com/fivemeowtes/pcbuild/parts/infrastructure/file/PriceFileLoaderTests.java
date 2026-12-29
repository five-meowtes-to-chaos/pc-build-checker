package com.fivemeowtes.pcbuild.parts.infrastructure.file;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import com.fivemeowtes.pcbuild.TestcontainersConfiguration;
import com.fivemeowtes.pcbuild.parts.application.usecase.PriceCommandUseCase;
import com.jayway.jsonpath.JsonPath;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.S3Object;
import tools.jackson.databind.json.JsonMapper;

/** 상품번호와 가격은 시험용으로 지어낸 값이다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PriceFileLoaderTests {

	static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

	@TempDir
	Path folder;

	@Autowired
	PriceCommandUseCase prices;

	@Autowired
	Clock clock;

	@Autowired
	JsonMapper json;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MockMvcTester mvc;

	@BeforeEach
	void 부품을_넣는다() {
		jdbc.update("INSERT INTO part (id, kind, name, for_sale, danawa_pcode, pack_qty) VALUES (1, 'STORAGE', 'SSD', TRUE, '111', 1), (2, 'RAM', '낱개 램', TRUE, '222', 2)");
	}

	// ---------- 파일 넣기 ----------

	@Test
	void 수집기가_남긴_파일을_가격과_쇼핑몰과_수집_기록에_넣는다() throws IOException {
		write(TODAY, 1, item("111", TODAY, 1000, "05:10:00", offer("가", 1000, "0"), offer("나", 1200, "null")));
		load();
		assertThat(jdbc.queryForMap("SELECT unit_price, mall_count, sold_out, is_demo, CAST(collected_at AS CHAR) AS at FROM part_price WHERE part_id = 1"))
			.isEqualTo(Map.of("unit_price", 1000, "mall_count", 7, "sold_out", false, "is_demo", false, "at", TODAY + " 05:10:00"));
		assertThat(jdbc.queryForList("SELECT mall_name, shipping_fee FROM mall_offer ORDER BY unit_price").toString())
			.isEqualTo("[{mall_name=가, shipping_fee=0}, {mall_name=나, shipping_fee=null}]");
		Map<String, Object> run = jdbc.queryForMap("SELECT batch_no, ok_count, fail_count, fail_note, CAST(started_at AS CHAR) AS at FROM collect_run");
		assertThat(run).containsEntry("batch_no", 1).containsEntry("fail_count", 1).containsEntry("at", TODAY + " 05:00:00");
		assertThat((String) run.get("fail_note")).isEqualTo("멈춤: 5개 연속 실패\n999: HTTP 500");
	}

	@Test
	void 같은_파일을_다시_넣어도_늘지_않고_바뀐_값은_고친다() throws IOException {
		write(TODAY, 1, item("111", TODAY, 1000, "05:10:00", offer("가", 1000, "0")));
		load();
		load();
		write(TODAY, 1, item("111", TODAY, 900, "05:20:00", offer("나", 900, "0")));
		load();
		assertThat(jdbc.queryForList("SELECT unit_price FROM part_price", Integer.class)).isEqualTo(List.of(900));
		assertThat(jdbc.queryForList("SELECT mall_name FROM mall_offer", String.class)).isEqualTo(List.of("나"));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM collect_run", Integer.class)).isEqualTo(1);
	}

	@Test
	void 며칠_빠진_날을_채우고_쇼핑몰은_최근_것만_남긴다() throws IOException {
		write(TODAY, 1, item("111", TODAY, 1000, "05:10:00", offer("오늘", 1000, "0")));
		load();
		write(TODAY.minusDays(2), 1, item("111", TODAY.minusDays(2), 800, "05:10:00", offer("그제", 800, "0")));
		write(TODAY.minusDays(30), 1, item("111", TODAY.minusDays(30), 700, "05:10:00"));
		load();
		assertThat(jdbc.queryForList("SELECT unit_price FROM part_price ORDER BY price_date", Integer.class)).isEqualTo(List.of(800, 1000));
		assertThat(jdbc.queryForList("SELECT mall_name FROM mall_offer", String.class)).isEqualTo(List.of("오늘"));
	}

	@Test
	void 쇼핑몰을_못_읽은_날은_있던_것을_그대로_둔다() throws IOException {
		write(TODAY.minusDays(1), 1, item("111", TODAY.minusDays(1), 1000, "05:10:00", offer("어제", 1000, "0")));
		write(TODAY, 1, item("111", TODAY, 1100, "05:10:00"));
		load();
		assertThat(jdbc.queryForList("SELECT mall_name FROM mall_offer", String.class)).isEqualTo(List.of("어제"));
	}

	@Test
	void 모르는_상품은_건너뛰고_깨진_파일이_있어도_나머지를_넣는다() throws IOException {
		write(TODAY, 1, item("333", TODAY, 500, "05:10:00"), item("222", TODAY, 600, "05:10:00"));
		Files.writeString(folder.resolve(TODAY.toString()).resolve("batch-2.json"), "{ 쓰다 만 파일");
		write(TODAY, 3, item("111", TODAY, 1000, "05:10:00"));
		load();
		assertThat(jdbc.queryForList("SELECT part_id FROM part_price ORDER BY part_id", Long.class)).isEqualTo(List.of(1L, 2L));
	}

	@Test
	void 폴더가_없거나_비워_두어도_서버는_멈추지_않는다() {
		load();
		new PriceFileLoader(prices, json, clock, "", "").loadRecent();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM part_price", Integer.class)).isZero();
	}

	@Test
	void S3에서도_그날_파일을_모두_읽는다() throws IOException {
		write(TODAY, 1, item("111", TODAY, 1000, "05:10:00"));
		write(TODAY.minusDays(1), 3, item("111", TODAY.minusDays(1), 900, "05:10:00"));
		new PriceFileLoader(prices, json, clock, new S3PriceSource(new FakeS3(folder), "bucket")).loadRecent();
		assertThat(jdbc.queryForList("SELECT unit_price FROM part_price ORDER BY price_date", Integer.class)).isEqualTo(List.of(900, 1000));
	}

	@Test
	void S3에_접속하지_못해도_서버는_멈추지_않는다() {
		new PriceFileLoader(prices, json, clock, new S3PriceSource(new FakeS3(null), "bucket")).loadRecent();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM part_price", Integer.class)).isZero();
	}

	/** 폴더를 버킷처럼 보여 준다. 폴더가 null이면 접속이 안 되는 S3다. */
	record FakeS3(Path folder) implements S3Client {

		@Override
		public ListObjectsV2Response listObjectsV2(ListObjectsV2Request request) {
			if (folder == null) {
				throw SdkClientException.create("접속 실패");
			}
			try (Stream<Path> files = Files.walk(folder)) {
				return ListObjectsV2Response.builder()
					.contents(files.filter(Files::isRegularFile)
						.map(file -> "prices/" + folder.relativize(file).toString().replace('\\', '/'))
						.filter(key -> key.startsWith(request.prefix()))
						.map(key -> S3Object.builder().key(key).build())
						.toList())
					.build();
			}
			catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}

		@Override
		public ResponseBytes<GetObjectResponse> getObjectAsBytes(GetObjectRequest request) {
			try {
				byte[] body = Files.readAllBytes(folder.resolve(request.key().substring("prices/".length())));
				return ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), body);
			}
			catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}

		@Override
		public String serviceName() {
			return "s3";
		}

		@Override
		public void close() {
		}

	}

	// ---------- 가격 흐름 ----------

	@Test
	void 오늘_가격을_못_받으면_마지막으로_받은_날짜가_나온다() throws IOException {
		write(TODAY.minusDays(1), 1, item("111", TODAY.minusDays(1), 1000, "05:10:00"));
		load();
		assertThat(read(get("/api/parts?kind=STORAGE"), "$.parts[0].price").toString())
			.contains("amount=1000", "date=" + TODAY.minusDays(1), "stale=true");
	}

	@Test
	void 날짜_순서로_오고_낱개_램은_한_세트_값이다() {
		price(2, 1, 500);
		price(2, 0, 600);
		price(2, 400, 1);
		assertThat(read(get("/api/parts/2/prices?days=365"), "$")).isEqualTo(Map.of("partId", 2, "trend", "NORMAL", "points",
				List.of(Map.of("date", TODAY.minusDays(1).toString(), "amount", 1000, "demo", false),
						Map.of("date", TODAY.toString(), "amount", 1200, "demo", false))));
		assertThat(read(get("/api/parts/2/prices?days=1"), "$.points.length()")).isEqualTo(2);
		assertThat(read(get("/api/parts/1/prices"), "$.points.length()")).isEqualTo(0);
	}

	@Test
	void 평균보다_5퍼센트_넘게_싸면_싼_편_비싸면_비싼_편이다() {
		for (int ago = 1; ago <= 6; ago++) {
			price(1, ago, 1000);
		}
		price(1, 0, 900);
		assertThat(trend()).isEqualTo("LOW");
		assertThat(read(get("/api/parts?kind=STORAGE"), "$.parts[0].price.trend")).isEqualTo("LOW");
		jdbc.update("UPDATE part_price SET unit_price = 1100 WHERE price_date = ?", TODAY);
		assertThat(trend()).isEqualTo("HIGH");
		jdbc.update("UPDATE part_price SET unit_price = 1010 WHERE price_date = ?", TODAY);
		assertThat(trend()).isEqualTo("NORMAL");
	}

	@Test
	void 시연용_값만_많고_진짜_가격이_적으면_보통이다() {
		for (int ago = 1; ago <= 5; ago++) {
			price(1, ago, 1000);
		}
		price(1, 0, 500);
		demo();
		assertThat(trend()).isEqualTo("NORMAL");
	}

	@Test
	void 시연용_값은_처음_받은_가격보다_앞의_1년만_채우고_구분된다() {
		price(1, 3, 1000);
		price(1, 0, 1000);
		demo();
		demo();
		MvcTestResult result = get("/api/parts/1/prices?days=366");
		assertThat((List<?>) read(result, "$.points[?(@.demo == false)]")).hasSize(2);
		assertThat((List<?>) read(result, "$.points[?(@.demo == true)]")).hasSize(363);
		assertThat((List<?>) read(result, "$.points[?(@.amount < 850 || @.amount > 1150)]")).isEmpty();
		assertThat(read(get("/api/parts?kind=STORAGE"), "$.parts[0].price.date")).isEqualTo(TODAY.toString());
	}

	@Test
	void 시연용_값이_있던_날에_진짜_가격을_받으면_바뀐다() throws IOException {
		price(1, 0, 1000);
		demo();
		write(TODAY.minusDays(1), 1, item("111", TODAY.minusDays(1), 777, "05:10:00"));
		load();
		assertThat(jdbc.queryForMap("SELECT unit_price, is_demo FROM part_price WHERE price_date = ?", TODAY.minusDays(1)))
			.isEqualTo(Map.of("unit_price", 777, "is_demo", false));
	}

	@Test
	void 없는_부품이나_잘못된_기간은_오류다() {
		assertThat(get("/api/parts/999/prices")).hasStatus(404);
		assertThat(get("/api/parts/1/prices?days=0")).hasStatus(400);
		assertThat(get("/api/parts/1/prices?days=9999")).hasStatus(400);
	}

	// ---------- 도우미 ----------

	void load() {
		new PriceFileLoader(prices, json, clock, folder.toString(), "").loadRecent();
	}

	/** 수집기(collect.py)가 쓰는 모양 그대로 */
	void write(LocalDate day, int batchNo, String... items) throws IOException {
		Path file = Files.createDirectories(folder.resolve(day.toString())).resolve("batch-" + batchNo + ".json");
		Files.writeString(file, """
				{"runDate": "%s", "batchNo": %d, "startedAt": "%sT05:00:00+09:00", "finishedAt": "%sT05:17:00+09:00",
				 "okCount": %d, "failCount": 1, "skipCount": 0, "stopReason": "5개 연속 실패",
				 "failures": [{"pcode": "999", "reason": "HTTP 500"}], "prices": [%s]}
				""".formatted(day, batchNo, day, day, items.length, String.join(",", items)));
	}

	static String item(String pcode, LocalDate day, int price, String time, String... offers) {
		return """
				{"pcode": "%s", "name": "이름", "priceDate": "%s", "unitPrice": %d, "mallCount": 7, "offers": [%s],
				 "productUrl": "https://example.com", "collectedAt": "%sT%s+09:00"}
				""".formatted(pcode, day, price, String.join(",", offers), day, time);
	}

	static String offer(String mall, int price, String shippingFee) {
		return "{\"mallName\": \"%s\", \"unitPrice\": %d, \"shippingFee\": %s}".formatted(mall, price, shippingFee);
	}

	void price(long partId, int daysAgo, int unitPrice) {
		jdbc.update("INSERT INTO part_price (part_id, price_date, unit_price, collected_at) VALUES (?, ?, ?, NOW())", partId,
				TODAY.minusDays(daysAgo), unitPrice);
	}

	void demo() {
		try {
			jdbc.execute(Files.readString(Path.of("demo-prices.sql")));
		}
		catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	Object trend() {
		return read(get("/api/parts/1/prices"), "$.trend");
	}

	MvcTestResult get(String uri) {
		return mvc.get().uri(uri).exchange();
	}

	static Object read(MvcTestResult result, String path) {
		return JsonPath.read(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8), path);
	}

}
