package com.fivemeowtes.pcbuild;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/** 부품과 가격은 시험용으로 지어낸 값이다. 시험이 끝나면 되돌린다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PartsAndBuildsApiTests {

	static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void 부품을_넣는다() {
		part(1, "CPU", "시험 CPU", true, 1);
		jdbc.update("INSERT INTO cpu_spec (part_id, socket, ram_types, max_power_w) VALUES (1, 'AM5', 'DDR5', 88)");
		part(2, "CPU", "가진 CPU", false, 1);
		jdbc.update("INSERT INTO cpu_spec (part_id, socket, ram_types, max_power_w) VALUES (2, 'AM4', 'DDR4', 88)");
		part(3, "BOARD", "시험 보드", true, 1);
		jdbc.update("INSERT INTO board_spec (part_id, socket, chipset, form_factor, ram_type, ram_slots) VALUES (3, 'AM5', 'B650', 'M-ATX', 'DDR5', 2)");
		part(4, "RAM", "낱개 램", true, 2);
		jdbc.update("INSERT INTO ram_spec (part_id, ram_type, total_gb, sticks, speed_mhz) VALUES (4, 'DDR5', 16, 2, 5600)");
		part(5, "STORAGE", "시험 SSD", true, 1);
		jdbc.update("INSERT INTO storage_spec (part_id, capacity_gb) VALUES (5, 1000)");
		part(6, "COOLER", "시험 수랭", true, 1);
		jdbc.update("INSERT INTO cooler_spec (part_id, cooler_type, tdp_w, rad_fans) VALUES (6, 'LIQUID', 250, 2)");
		part(7, "CASE", "품절 케이스", true, 1);
		jdbc.update("INSERT INTO case_spec (part_id, max_board, gpu_max_mm, cooler_max_mm, psu_max_mm, front_type) VALUES (7, 'ATX', 400, 170, 180, 'MESH')");
		jdbc.update("INSERT INTO gpu_chipset (id, name, brand, vram_gb) VALUES (1, 'RTX 5070', 'NVIDIA', 12), (2, 'RTX 5060', 'NVIDIA', 8)");
		part(8, "GPU", "비싼 5070", true, 1);
		part(9, "GPU", "싼 5070", true, 1);
		part(10, "GPU", "시험 5060", true, 1);
		part(11, "GPU", "가격을 받은 적 없는 5060", true, 1);
		jdbc.update("""
				INSERT INTO gpu_spec (part_id, chipset_id, model_name, length_mm)
				VALUES (8, 1, 'a', 300.5), (9, 1, 'b', NULL), (10, 2, 'c', 250), (11, 2, 'd', 250)
				""");
		price(1, TODAY, 200_000, false);
		price(3, TODAY.minusDays(1), 100_000, false);
		price(4, TODAY, 50_000, false);
		price(5, TODAY, 90_000, false);
		price(6, TODAY, 60_000, false);
		price(7, TODAY.minusDays(3), 40_000, false);
		price(7, TODAY, null, true);
		price(8, TODAY, 900_000, false);
		price(9, TODAY, 800_000, false);
		price(10, TODAY, 500_000, false);
		jdbc.update("INSERT INTO part_price (part_id, price_date, unit_price, is_demo, collected_at) VALUES (11, ?, 1, TRUE, NOW())", TODAY);
	}

	void part(long id, String kind, String name, boolean forSale, int packQty) {
		jdbc.update("INSERT INTO part (id, kind, name, for_sale, pack_qty) VALUES (?, ?, ?, ?, ?)", id, kind, name, forSale, packQty);
	}

	void price(long partId, LocalDate date, Integer unitPrice, boolean soldOut) {
		jdbc.update("INSERT INTO part_price (part_id, price_date, unit_price, sold_out, collected_at) VALUES (?, ?, ?, ?, NOW())",
				partId, date, unitPrice, soldOut);
	}

	// ---------- 부품 목록 ----------

	@Test
	void 부품은_싼_것부터_오고_가격을_받은_적_없으면_빠진다() {
		assertThat(read(get("/api/parts?kind=GPU&sort=price"), "$.parts[*].partId")).isEqualTo(List.of(10, 9, 8));
		assertThat(read(get("/api/parts?kind=GPU&chipset=RTX 5070"), "$.parts[*].partId")).isEqualTo(List.of(9, 8));
	}

	@Test
	void 가진_부품용은_owned를_넣을_때만_가격_없이_맨_뒤에_온다() {
		assertThat(read(get("/api/parts?kind=CPU"), "$.parts[*].partId")).isEqualTo(List.of(1));
		MvcTestResult owned = get("/api/parts?kind=CPU&owned=true");
		assertThat(read(owned, "$.parts[*].partId")).isEqualTo(List.of(1, 2));
		assertThat(read(owned, "$.parts[1].price")).isNull();
	}

	@Test
	void 규격은_낙타_표기로_오고_모르는_값은_null이다() {
		Map<String, Object> spec = readMap(get("/api/parts?kind=GPU"), "$.parts[1].spec");
		assertThat(spec).containsEntry("chipset", "RTX 5070").containsEntry("vramGb", 12).containsEntry("lengthMm", null);
		assertThat(read(get("/api/parts?kind=GPU"), "$.parts[2].spec.lengthMm")).isEqualTo(300.5);
	}

	@Test
	void 품절이면_마지막_가격과_날짜를_준다() {
		assertThat(read(get("/api/parts?kind=CASE"), "$.parts[0].price")).isEqualTo(Map.of("amount", 40_000, "date",
				TODAY.minusDays(3).toString(), "stale", true, "trend", "NORMAL", "soldOut", true));
	}

	@Test
	void 없는_종류를_물으면_BAD_INPUT이다() {
		assertError(get("/api/parts?kind=MOUSE"), 400, "BAD_INPUT");
		assertError(get("/api/parts"), 400, "BAD_INPUT");
	}

	// ---------- 견적 ----------

	@Test
	void 빈_견적은_직접_고르기_모양이다() {
		MvcTestResult build = mvc.post().uri("/api/builds").exchange();
		assertThat(build).hasStatusOk();
		String code = (String) read(build, "$.code");
		assertThat(code).matches("[A-Za-z0-9]{10}");
		Map<String, Object> body = readMap(get("/api/builds/" + code), "$");
		assertThat(body.keySet()).containsExactlyInAnyOrder("code", "name", "revision", "readOnly", "variant", "siblingCode",
				"otherBrand", "conditions", "budget", "total", "items", "verdict", "issues", "performance", "ramUpgrade", "upgrade",
				"explanation", "purchase", "shared");
		assertThat(body).containsEntry("revision", 1).containsEntry("readOnly", false).containsEntry("total", 0)
			.containsEntry("items", List.of()).containsEntry("variant", null).containsEntry("conditions", null);
		assertThat(body.get("purchase")).isEqualTo(Map.of("open", false, "reason", "INCOMPLETE", "missing",
				List.of("CPU", "BOARD", "RAM", "STORAGE", "PSU", "COOLER", "CASE", "GPU"), "unchecked", List.of()));
	}

	@Test
	void 부품을_넣으면_정해진_순서로_오고_총액과_번호가_바뀐다() {
		String code = newBuild();
		put(code, "GPU", "{\"partId\": 9}");
		put(code, "RAM", "{\"partId\": 4, \"quantity\": 1, \"owned\": false, \"assumed\": false}");
		MvcTestResult build = put(code, "CPU", "{\"partId\": 1}");
		assertThat(read(build, "$.items[*].kind")).isEqualTo(List.of("CPU", "RAM", "GPU"));
		// 낱개 램은 2개 값이다: 200,000 + 50,000 × 2 + 800,000
		assertThat(read(build, "$.total")).isEqualTo(1_100_000);
		assertThat(read(build, "$.revision")).isEqualTo(4);
		assertThat(read(build, "$.items[0]")).isEqualTo(Map.of("kind", "CPU", "partId", 1, "name", "시험 CPU", "quantity", 1,
				"owned", false, "assumed", false, "price",
				Map.of("amount", 200_000, "date", TODAY.toString(), "stale", false, "trend", "NORMAL", "soldOut", false)));
	}

	@Test
	void 같은_종류를_다시_넣으면_바뀌고_빈_목록이면_비운다() {
		String code = newBuild();
		put(code, "GPU", "{\"partId\": 9}");
		assertThat(read(put(code, "GPU", "{\"partId\": 10}"), "$.items[*].partId")).isEqualTo(List.of(10));
		assertThat(read(put(code, "GPU", ""), "$.items")).isEqualTo(List.of());
	}

	@Test
	void 저장장치는_여러_개_넣을_수_있고_개수만큼_더한다() {
		String code = newBuild();
		MvcTestResult build = put(code, "STORAGE", "{\"partId\": 5, \"quantity\": 2}, {\"partId\": 5, \"owned\": true}");
		assertThat(read(build, "$.total")).isEqualTo(180_000);
		assertThat(read(build, "$.items[*].quantity")).isEqualTo(List.of(2, 1));
		assertThat(read(build, "$.items[1].price")).isNull();
	}

	@Test
	void 가진_부품과_모르는_부품은_총액에서_빠지고_고른_것으로_친다() {
		String code = newBuild();
		put(code, "CPU", "{\"partId\": 2, \"owned\": true}");
		MvcTestResult build = put(code, "PSU", "{\"unknown\": true, \"owned\": true}");
		assertThat(read(build, "$.total")).isEqualTo(0);
		assertThat(read(build, "$.items[1].unknown")).isEqualTo(true);
		assertThat((List<String>) read(build, "$.purchase.missing")).doesNotContain("CPU", "PSU");
	}

	@Test
	void 쿨러에만_coolerType이_붙는다() {
		String code = newBuild();
		put(code, "CPU", "{\"partId\": 1}");
		MvcTestResult build = put(code, "COOLER", "{\"partId\": 6}");
		assertThat(read(build, "$.items[1].coolerType")).isEqualTo("LIQUID");
		assertThat(readMap(build, "$.items[0]")).doesNotContainKeys("coolerType", "customName", "unknown");
		MvcTestResult unknown = put(code, "COOLER", "{\"unknown\": true, \"owned\": true}");
		assertThat(readMap(unknown, "$.items[1]")).containsEntry("coolerType", null);
	}

	// ---------- 직접 넣은 케이스 (P23) ----------

	static final String CASE = "{\"customName\": \"내 케이스\", \"owned\": true, \"customSpec\": %s}";

	@Test
	void 직접_넣은_케이스는_이름과_치수가_그대로_온다() {
		MvcTestResult build = put(newBuild(), "CASE",
				CASE.formatted("{\"maxBoard\": \"ATX\", \"gpuMaxMm\": 330.5, \"coolerMaxMm\": 165, \"psuMaxMm\": 180, \"radTopFans\": null}"));
		assertThat(build).hasStatusOk();
		Map<String, Object> item = readMap(build, "$.items[0]");
		assertThat(item).containsEntry("partId", null).containsEntry("name", null).containsEntry("customName", "내 케이스").containsEntry("price", null);
		assertThat((Map<String, Object>) item.get("customSpec")).containsEntry("gpuMaxMm", 330.5).containsEntry("radTopFans", null);
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{\"maxBoard\": \"ATX\", \"gpuMaxMm\": 330, \"coolerMaxMm\": 165}",
			"{\"maxBoard\": \"ATX\", \"gpuMaxMm\": null, \"coolerMaxMm\": 165, \"psuMaxMm\": 180}",
			"{\"gpuMaxMm\": 330, \"coolerMaxMm\": 165, \"psuMaxMm\": 180}",
			"{\"maxBoard\": \"ATX\", \"gpuMaxMm\": 33, \"coolerMaxMm\": 165, \"psuMaxMm\": 180}",
			"{\"maxBoard\": \"ATX\", \"gpuMaxMm\": 330, \"coolerMaxMm\": 301, \"psuMaxMm\": 180}",
			"{\"maxBoard\": \"ATX\", \"gpuMaxMm\": 330, \"coolerMaxMm\": 165, \"psuMaxMm\": \"180\"}",
			"{\"maxBoard\": \"ATX\", \"gpuMaxMm\": 330, \"coolerMaxMm\": 165, \"psuMaxMm\": 180, \"price\": 1}" })
	void 케이스_치수가_비었거나_범위를_벗어나면_받지_않는다(String spec) {
		String code = newBuild();
		assertError(put(code, "CASE", CASE.formatted(spec)), 400, "BAD_INPUT");
		assertThat(read(get("/api/builds/" + code), "$.revision")).isEqualTo(1);
	}

	// ---------- 잘못된 부품 ----------

	@ParameterizedTest
	@ValueSource(strings = { "{\"partId\": 1}", "{\"partId\": 999}", "{\"partId\": 11}", "{}", "null",
			"{\"partId\": 9, \"unknown\": true}", "{\"unknown\": true}", "{\"customName\": \"내 카드\"}",
			"{\"partId\": 9, \"quantity\": 2}", "{\"partId\": 9, \"quantity\": 0}", "{\"partId\": 9, \"assumed\": true}",
			"{\"partId\": 9}, {\"partId\": 8}", "{\"partId\": \"글자\"}" })
	void 그래픽카드_자리에_맞지_않는_값은_받지_않는다(String items) {
		assertError(put(newBuild(), "GPU", items), 400, "BAD_INPUT");
	}

	@Test
	void 가진_그래픽카드의_제품을_모르면_assumed로_저장한다() {
		assertThat(read(put(newBuild(), "GPU", "{\"partId\": 8, \"owned\": true, \"assumed\": true}"), "$.items[0].assumed")).isEqualTo(true);
	}

	@Test
	void 없는_견적은_NOT_FOUND다() {
		assertError(get("/api/builds/nothing123"), 404, "NOT_FOUND");
		assertError(put("nothing123", "CPU", "{\"partId\": 1}"), 404, "NOT_FOUND");
	}

	@Test
	void 공유된_견적은_고칠_수_없다() {
		jdbc.update("""
				INSERT INTO build (code, entry, conditions, shared_at, created_at, updated_at)
				VALUES ('shared0001', 'PURPOSE', '{"purpose": "GAME", "game": {"targetFps": 60}}', NOW(), NOW(), NOW())
				""");
		MvcTestResult build = get("/api/builds/shared0001");
		assertThat(read(build, "$.readOnly")).isEqualTo(true);
		assertThat(read(build, "$.conditions.game.targetFps")).isEqualTo(60);
		assertError(put("shared0001", "CPU", "{\"partId\": 1}"), 409, "READ_ONLY");
	}

	// ---------- 구매가 열리는 조건 (P1, P2) ----------

	@Test
	void 부품을_바꾸면_간섭_확인이_확인_전으로_돌아간다() {
		String code = newBuild();
		for (String kind : List.of("BOARD", "RAM", "STORAGE", "PSU", "COOLER", "CASE", "GPU")) {
			put(code, kind, "{\"unknown\": true, \"owned\": true}");
		}
		assertThat(reason(put(code, "CPU", "{\"partId\": 1}"))).isEqualTo("NOT_CHECKED");

		check(code, "WARN");
		assertThat(read(get("/api/builds/" + code), "$.purchase.open")).isEqualTo(true);
		assertThat(reason(get("/api/builds/" + code))).isNull();

		MvcTestResult changed = put(code, "GPU", "{\"partId\": 9}");
		assertThat(read(changed, "$.purchase.open")).isEqualTo(false);
		assertThat(reason(changed)).isEqualTo("CHANGED");

		check(code, "FAIL");
		assertThat(reason(get("/api/builds/" + code))).isEqualTo("FAIL");
	}

	void check(String code, String verdict) {
		jdbc.update("INSERT INTO check_run (build_id, revision, verdict, issues, created_at) SELECT id, revision, ?, '[]', NOW() FROM build WHERE code = ?", verdict, code);
	}

	// ---------- 도우미 ----------

	String newBuild() {
		return (String) read(mvc.post().uri("/api/builds").exchange(), "$.code");
	}

	MvcTestResult get(String uri) {
		return mvc.get().uri(uri).exchange();
	}

	MvcTestResult put(String code, String kind, String items) {
		return mvc.put().uri("/api/builds/{code}/items/{kind}", code, kind)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"items\": [" + items + "]}")
			.exchange();
	}

	static String reason(MvcTestResult build) {
		return (String) read(build, "$.purchase.reason");
	}

	static void assertError(MvcTestResult result, int status, String error) {
		assertThat(result).hasStatus(status);
		assertThat(read(result, "$.error")).isEqualTo(error);
	}

	static Object read(MvcTestResult result, String path) {
		return JsonPath.read(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8), path);
	}

	@SuppressWarnings("unchecked")
	static Map<String, Object> readMap(MvcTestResult result, String path) {
		return (Map<String, Object>) read(result, path);
	}

}
