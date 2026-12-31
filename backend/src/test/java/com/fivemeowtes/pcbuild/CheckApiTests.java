package com.fivemeowtes.pcbuild;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import jakarta.persistence.EntityManager;

/** 간섭 확인 (#42), 구매 (#43), 공유 (#39). 부품과 가격은 시험용으로 지어낸 값이다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CheckApiTests {

	static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManager entities;

	/** 모두 통과하는 견적 하나와, 그래픽카드와 케이스를 바꿔 볼 후보 */
	@BeforeEach
	void 부품을_넣는다() {
		part(1, "CPU", 200_000);
		jdbc.update("UPDATE part SET tier = '보급' WHERE id = 1");
		jdbc.update("INSERT INTO cpu_spec (part_id, socket, ram_types, max_power_w) VALUES (1, 'AM5', 'DDR5', 88)");
		part(2, "BOARD", 100_000);
		jdbc.update("INSERT INTO board_spec (part_id, socket, chipset, form_factor, ram_type, ram_slots, x16_slot_pos, cpu_to_x16_mm) VALUES (2, 'AM5', 'B650', 'M-ATX', 'DDR5', 2, 2, 90)");
		part(3, "RAM", 100_000);
		jdbc.update("INSERT INTO ram_spec (part_id, ram_type, total_gb, sticks, speed_mhz, height_mm) VALUES (3, 'DDR5', 16, 2, 5600, 32)");
		part(4, "STORAGE", 90_000);
		jdbc.update("INSERT INTO storage_spec (part_id, capacity_gb) VALUES (4, 1000)");
		part(5, "PSU", 80_000);
		jdbc.update("INSERT INTO psu_spec (part_id, watt, efficiency, length_mm, has_16pin) VALUES (5, 750, 'GOLD', 150, TRUE)");
		part(6, "COOLER", 20_000);
		jdbc.update("INSERT INTO cooler_spec (part_id, cooler_type, tdp_w, width_mm, depth_mm, height_mm) VALUES (6, 'AIR', 200, 120, 92, 154.5)");
		part(7, "CASE", 40_000);
		part(8, "CASE", 70_000);
		jdbc.update("""
				INSERT INTO case_spec (part_id, max_board, gpu_max_mm, cooler_max_mm, psu_max_mm, slot_count, front_type, has_intake_fan, width_mm)
				VALUES (7, 'ATX', 300, 170, 180, 7, 'MESH', TRUE, 195), (8, 'ATX', 400, 170, 180, 7, 'MESH', TRUE, 220)
				""");
		jdbc.update("INSERT INTO gpu_chipset (id, name, brand, tier, vram_gb, power_w) VALUES (1, 'RTX 5070', 'NVIDIA', '중급', 12, 250), (2, 'GTX 1080', 'NVIDIA', NULL, 8, 180)");
		part(9, "GPU", 900_000);
		part(10, "GPU", 950_000);
		part(11, "GPU", 800_000);
		jdbc.update("UPDATE part_price SET unit_price = NULL, sold_out = TRUE WHERE part_id = 11");
		part(12, "GPU", 0);
		jdbc.update("UPDATE part SET for_sale = FALSE WHERE id = 12");
		jdbc.update("DELETE FROM part_price WHERE part_id = 12");
		jdbc.update("""
				INSERT INTO gpu_spec (part_id, chipset_id, model_name, length_mm, thick_mm, height_mm, recommended_psu_w)
				VALUES (9, 1, 'a', 250, 40, 120, 650), (10, 1, 'b', 338, 50, 130, 650), (11, 1, 'c', 240, 40, 120, 650), (12, 2, 'd', 320, 40, 120, 500)
				""");
		part(13, "COOLER", 90_000);
		jdbc.update("INSERT INTO cooler_spec (part_id, cooler_type, tdp_w, rad_fans) VALUES (13, 'LIQUID', 250, 2)");
	}

	@Test
	void 불가가_없으면_멈추지_않고_모두_맞으면_구매가_열린다() {
		String code = buildWith(9);
		MvcTestResult result = check(code);
		assertThat(result).hasStatusOk();
		assertThat(readMap(result, "$").keySet()).containsExactlyInAnyOrder("code", "revision", "verdict", "stopAt", "issues", "dimensions");
		assertThat(readMap(result, "$")).containsEntry("verdict", "WARN").containsEntry("stopAt", null);
		// 중급 그래픽카드에는 램 32GB를 권한다
		assertThat(read(result, "$.issues[*].check")).isEqualTo(List.of("BALANCE_RAM"));
		put(code, "RAM", "{\"partId\": 3, \"quantity\": 2}");
		assertThat(readMap(check(code), "$")).containsEntry("verdict", "PASS").containsEntry("issues", List.of());
		assertThat(read(get("/api/builds/" + code), "$.purchase.open")).isEqualTo(true);
	}

	@Test
	void 안_들어가면_멈출_곳과_mm와_고칠_부품을_준다() {
		String code = buildWith(10);
		MvcTestResult result = check(code);
		assertThat(readMap(result, "$")).containsEntry("verdict", "FAIL").containsEntry("stopAt", "GPU");
		Map<String, Object> issue = readMap(result, "$.issues[0]");
		assertThat(issue).containsEntry("check", "GPU_LENGTH").containsEntry("step", "GPU").containsEntry("over", 38.0)
			.containsEntry("unit", "mm").containsEntry("message", "그래픽카드가 케이스보다 38mm 길어요");
		// 품절인 11번은 권하지 않는다
		assertThat(read(result, "$.issues[0].fixes[*].partId")).isEqualTo(List.of(9, 8));
		assertThat(read(result, "$.issues[0].fixes[*].priceDiff")).isEqualTo(List.of(-50_000, 30_000));
		assertThat(readMap(result, "$.dimensions.GPU")).containsEntry("lengthMm", 338.0).containsEntry("thickMm", 50.0)
			.containsEntry("heightMm", 130.0);
		assertThat(readMap(result, "$.dimensions.COOLER")).containsEntry("type", "AIR").containsEntry("heightMm", 154.5);
		assertThat(read(result, "$.dimensions.RAM.sticks")).isEqualTo(2);

		assertThat(read(get("/api/builds/" + code), "$.issues")).isEqualTo(read(result, "$.issues"));
		assertThat(read(get("/api/builds/" + code), "$.purchase.reason")).isEqualTo("FAIL");
	}

	@Test
	void 확인한_기록을_남긴다() {
		String code = buildWith(10);
		int revision = (int) read(check(code), "$.revision");
		Map<String, Object> run = jdbc.queryForMap("SELECT revision, verdict, JSON_EXTRACT(issues, '$[0].check') AS first_check FROM check_run");
		assertThat(run).containsEntry("revision", revision).containsEntry("verdict", "FAIL").containsEntry("first_check", "\"GPU_LENGTH\"");
	}

	@Test
	void 덜_골랐으면_INCOMPLETE이고_기록하지_않는다() {
		String code = buildWith(9);
		put(code, "CASE", "");
		MvcTestResult result = check(code);
		assertThat(result).hasStatus(409);
		assertThat(read(result, "$.error")).isEqualTo("INCOMPLETE");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM check_run", Integer.class)).isZero();
		assertThat(check("nothing123")).hasStatus(404);
	}

	@Test
	void 모르는_부품은_통과가_아니라_주의다() {
		String code = buildWith(9);
		put(code, "PSU", "{\"unknown\": true, \"owned\": true}");
		MvcTestResult result = check(code);
		assertThat(read(result, "$.verdict")).isEqualTo("WARN");
		assertThat((List<String>) read(result, "$.issues[*].message")).contains("파워 용량을 몰라 확인하지 못했어요",
				"파워 치수를 몰라 파워 길이를 확인하지 못했어요");
	}

	@Test
	void 케이스를_모르면_수랭_쿨러도_불가가_아니라_주의다() {
		String code = buildWith(9);
		put(code, "CASE", "{\"unknown\": true, \"owned\": true}");
		put(code, "COOLER", "{\"partId\": 13}");
		assertThat(readMap(check(code), "$")).containsEntry("verdict", "WARN").containsEntry("stopAt", null);
		put(code, "CASE", "{\"partId\": 7}");
		assertThat(readMap(check(code), "$")).containsEntry("verdict", "FAIL").containsEntry("stopAt", "RADIATOR");
	}

	@Test
	void 구형_그래픽카드는_가장_긴_제품이_안_들어가도_불가가_아니라_주의다() {
		String code = buildWith(9);
		put(code, "GPU", "{\"partId\": 12, \"owned\": true}");
		MvcTestResult result = check(code);
		assertThat(read(result, "$.stopAt")).isNull();
		assertThat((List<String>) read(result, "$.issues[*].check")).contains("GPU_ASSUMED").doesNotContain("GPU_LENGTH");
	}

	@Test
	void 케이스의_모양과_앞면과_색을_3D로_보낸다() {
		jdbc.update("UPDATE case_spec SET shape = 'DUAL', front_type = 'GLASS', color = '화이트' WHERE part_id = 8");
		String code = buildWith(9);
		assertThat(read(check(code), "$.dimensions.CASE.shape")).isEqualTo("TOWER");
		put(code, "CASE", "{\"partId\": 8}");
		MvcTestResult result = check(code);
		assertThat(read(result, "$.dimensions.CASE.shape")).isEqualTo("DUAL");
		assertThat(read(result, "$.dimensions.CASE.frontType")).isEqualTo("GLASS");
		assertThat(read(result, "$.dimensions.CASE.color")).isEqualTo("화이트");
	}

	@Test
	void 쿨러의_모양과_열_수와_색을_3D로_보낸다() {
		jdbc.update("UPDATE cooler_spec SET shape = 'DUAL', color = '화이트' WHERE part_id = 6");
		String code = buildWith(9);
		MvcTestResult air = check(code);
		assertThat(read(air, "$.dimensions.COOLER.shape")).isEqualTo("DUAL");
		assertThat(read(air, "$.dimensions.COOLER.color")).isEqualTo("화이트");
		put(code, "COOLER", "{\"partId\": 13}");
		assertThat(read(check(code), "$.dimensions.COOLER.radFans")).isEqualTo(2);
	}

	@Test
	void 보드와_램의_모양과_색을_3D로_보낸다() {
		jdbc.update("UPDATE board_spec SET shape = 'COVERED', color = '화이트'");
		jdbc.update("UPDATE ram_spec SET shape = 'RGB', color = '화이트'");
		MvcTestResult result = check(buildWith(9));
		assertThat(read(result, "$.dimensions.BOARD.shape")).isEqualTo("COVERED");
		assertThat(read(result, "$.dimensions.BOARD.color")).isEqualTo("화이트");
		assertThat(read(result, "$.dimensions.RAM.shape")).isEqualTo("RGB");
		assertThat(read(result, "$.dimensions.RAM.color")).isEqualTo("화이트");
	}

	@Test
	void 그래픽카드의_모양과_색을_3D로_보낸다() {
		jdbc.update("UPDATE gpu_spec SET shape = 'AERO', color = '화이트'");
		MvcTestResult result = check(buildWith(9));
		assertThat(read(result, "$.dimensions.GPU.shape")).isEqualTo("AERO");
		assertThat(read(result, "$.dimensions.GPU.color")).isEqualTo("화이트");
	}

	@Test
	void 직접_넣은_케이스와_쓰던_부품도_판정한다() {
		String code = buildWith(10);
		put(code, "CASE", "{\"customName\": \"내 케이스\", \"owned\": true, \"customSpec\": {\"maxBoard\": \"ATX\", \"gpuMaxMm\": 330, \"coolerMaxMm\": 170, \"psuMaxMm\": 180}}");
		assertThat(read(check(code), "$.issues[0].over")).isEqualTo(8.0);
		assertThat(read(check(code), "$.dimensions.CASE.gpuMaxMm")).isEqualTo(330);

		for (int id = 1; id <= 6; id++) {
			put(code, List.of("CPU", "BOARD", "RAM", "STORAGE", "PSU", "COOLER").get(id - 1), "{\"partId\": %d, \"owned\": true}".formatted(id));
		}
		put(code, "GPU", "{\"partId\": 10, \"owned\": true}");
		assertThat(read(check(code), "$.verdict")).isEqualTo("PASS");
	}

	@Test
	void 부품_목록은_견적에_넣었을_때의_판정을_준다() {
		String code = buildWith(9);
		put(code, "RAM", "{\"partId\": 3, \"quantity\": 2}");
		assertThat(read(get("/api/parts?kind=GPU&build=" + code), "$.parts[*].verdictInBuild")).isEqualTo(List.of("PASS", "FAIL"));
		assertThat(read(get("/api/parts?kind=GPU"), "$.parts[0].verdictInBuild")).isNull();
		assertThat(get("/api/parts?kind=GPU&build=nothing123")).hasStatus(404);
	}

	@Test
	void 다_고르지_않아도_고른_부품의_크기를_기록_없이_준다() {
		String code = buildWith(9);
		assertThat(read(get("/api/builds/" + code + "/dimensions"), "$")).isEqualTo(read(check(code), "$.dimensions"));

		String partial = (String) read(mvc.post().uri("/api/builds").exchange(), "$.code");
		assertThat(readMap(get("/api/builds/" + partial + "/dimensions"), "$")).isEmpty();
		put(partial, "CPU", "{\"partId\": 1}");
		put(partial, "CASE", "{\"partId\": 7}");
		put(partial, "PSU", "{\"unknown\": true, \"owned\": true}");
		Map<String, Object> sizes = readMap(get("/api/builds/" + partial + "/dimensions"), "$");
		assertThat(sizes).containsOnlyKeys("CASE", "PSU").containsEntry("PSU", Collections.singletonMap("lengthMm", null));
		assertThat(read(get("/api/builds/" + partial + "/dimensions"), "$.CASE.gpuMaxMm")).isEqualTo(300.0);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM check_run", Integer.class)).isEqualTo(1);
		assertThat(get("/api/builds/nothing123/dimensions")).hasStatus(404);
	}

	// ---------- 구매 (#43) ----------

	@Test
	void 부품만_사면_싼_쇼핑몰부터_주고_수수료는_판매액의_3퍼센트다() {
		String code = checkedBuild();
		jdbc.update("UPDATE part SET danawa_pcode = '123', pack_qty = 2 WHERE id = 3");
		jdbc.update("UPDATE part_price SET unit_price = NULL, sold_out = TRUE WHERE part_id = 7");
		jdbc.update("INSERT INTO part_price (part_id, price_date, unit_price, collected_at) VALUES (7, ?, 39999, NOW())", TODAY.minusDays(1));
		jdbc.update("INSERT INTO mall_offer (part_id, mall_name, unit_price, shipping_fee, collected_at) VALUES (3, '비싼 곳', 52000, 0, NOW()), (3, '싼 곳', 50000, NULL, NOW())");

		MvcTestResult result = purchase(code, "{\"route\": \"PARTS\"}");
		// 램은 낱개 2개 × 2세트다: 200,000 + 100,000 + 400,000 + 90,000 + 80,000 + 20,000 + 39,999 + 900,000
		assertThat(readMap(result, "$")).containsEntry("partsTotal", 1_829_999).containsEntry("fee", 54_899)
			.containsEntry("feeBasis", "판매액의 3%").doesNotContainKey("check");
		assertThat(read(result, "$.malls[2]")).isEqualTo(JsonPath.read("""
				{"partId": 3, "productUrl": "https://prod.danawa.com/info/?pcode=123", "offers": [
				  {"mallName": "싼 곳", "amount": 200000, "shippingFee": null},
				  {"mallName": "비싼 곳", "amount": 208000, "shippingFee": 0}]}
				""", "$"));
		// 품절이면 살 수 있는 곳을 주지 않는다
		assertThat(readMap(result, "$.malls[6]")).containsEntry("partId", 7).containsEntry("productUrl", null).containsEntry("offers", List.of());
		assertThat(jdbc.queryForMap("SELECT route, fee, check_run_id = (SELECT MAX(id) FROM check_run) AS same_check FROM purchase_demo"))
			.containsEntry("route", "PARTS").containsEntry("fee", 54_899).containsEntry("same_check", 1L);
	}

	@Test
	void 조립을_맡기면_간섭_확인_결과가_함께_넘어간다() {
		String code = checkedBuild();
		put(code, "PSU", "{\"unknown\": true, \"owned\": true}");
		MvcTestResult check = check(code);
		MvcTestResult result = purchase(code, "{\"route\": \"ASSEMBLY\"}");
		assertThat(readMap(result, "$")).containsEntry("fee", 5000).containsEntry("feeBasis", "조립 확정 건당 5,000원").doesNotContainKey("malls");
		assertThat(read(result, "$.check")).isEqualTo(read(check, "$"));
		// 몰라서 확인하지 못한 항목은 구매 직전에 다시 보여 준다
		assertThat((List<String>) read(get("/api/builds/" + code), "$.purchase.unchecked")).contains("파워 용량을 몰라 확인하지 못했어요");
	}

	@Test
	void 확인하지_않았거나_바꿨거나_불가면_구매가_열리지_않는다() {
		String code = buildWith(9);
		assertClosed(code, "간섭 확인을 먼저 해 주세요");
		check(code);
		put(code, "GPU", "{\"partId\": 10}");
		assertClosed(code, "부품이 바뀌었어요. 간섭 확인을 다시 해 주세요");
		check(code);
		assertClosed(code, "안 맞는 부품이 있어서 구매할 수 없어요");
		put(code, "GPU", "");
		assertClosed(code, "부품 8종을 모두 골라 주세요");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM purchase_demo", Integer.class)).isZero();
	}

	@Test
	void 공유된_견적은_간섭_확인을_통과했어도_구매가_열리지_않는다() {
		String code = checkedBuild();
		assertThat(read(get("/api/builds/" + code), "$.purchase.open")).isEqualTo(true);
		jdbc.update("UPDATE build SET shared_at = NOW() WHERE code = ?", code);
		entities.clear(); // jdbc로 바꾼 값을 다시 읽게 한다
		assertThat(readMap(get("/api/builds/" + code), "$.purchase")).containsEntry("open", false).containsEntry("reason", "SHARED");
		assertClosed(code, "공유된 견적은 구매할 수 없어요. 견적으로 돌아가서 ‘이 견적으로 시작하기’를 눌러 주세요");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM purchase_demo", Integer.class)).isZero();
	}

	@Test
	void 없는_갈래나_없는_견적은_받지_않는다() {
		String code = checkedBuild();
		for (String body : List.of("{}", "{\"route\": \"GIFT\"}", "")) {
			assertThat(read(purchase(code, body), "$.error")).isEqualTo("BAD_INPUT");
		}
		assertThat(purchase("nothing123", "{\"route\": \"PARTS\"}")).hasStatus(404);
	}

	// ---------- 공유 (#39) ----------

	@Test
	void 공유하면_읽기_전용_사본이_생기고_원래_견적을_고쳐도_그대로다() {
		String code = checkedBuild();
		String shared = share(code);
		assertThat(shared).isNotEqualTo(code).matches("[A-Za-z0-9]{10}");
		put(code, "GPU", "{\"partId\": 10}");

		MvcTestResult build = get("/api/builds/" + shared);
		assertThat(readMap(build, "$")).containsEntry("readOnly", true).containsEntry("verdict", "PASS");
		assertThat(read(build, "$.items[7].partId")).isEqualTo(9);
		assertThat(readMap(build, "$.shared")).isEqualTo(Map.of("date", TODAY.toString(), "total", 1_630_000, "checked", true));
		assertThat(readMap(build, "$.purchase")).containsEntry("reason", "SHARED");
		assertThat(read(get("/api/builds/" + code), "$.shared")).isNull();
		assertThat(share(shared)).isEqualTo(shared);
		assertThat(mvc.post().uri("/api/builds/nothing123/share").exchange()).hasStatus(404);
	}

	@Test
	void 공유한_뒤_가격이_바뀌면_공유한_날_총액과_달라진다() {
		String shared = share(buildWith(9));
		jdbc.update("UPDATE part_price SET unit_price = 930000 WHERE part_id = 9");
		MvcTestResult build = get("/api/builds/" + shared);
		assertThat((int) read(build, "$.total") - (int) read(build, "$.shared.total")).isEqualTo(30_000);
	}

	@Test
	void 간섭_확인_기록은_원래_값_그대로_옮기고_새로_기록하지_못한다() {
		String code = buildWith(10);
		assertThat(checkedOf(share(code))).isEqualTo(false);
		check(code);
		String failed = share(code);
		// 불가가 나왔어도 확인은 한 것이다
		assertThat(checkedOf(failed)).isEqualTo(true);
		assertThat(read(get("/api/builds/" + failed), "$.verdict")).isEqualTo("FAIL");
		put(code, "GPU", "{\"partId\": 9}");
		assertThat(checkedOf(share(code))).isEqualTo(false);

		assertThat(jdbc.queryForObject("""
				SELECT COUNT(*) FROM check_run copied JOIN build b ON b.id = copied.build_id AND b.code = ?
				JOIN check_run origin ON origin.build_id = b.origin_build_id
				WHERE copied.revision = origin.revision AND copied.verdict = origin.verdict AND copied.created_at = origin.created_at
				  AND copied.issues = origin.issues AND copied.revision = b.revision
				""", Integer.class, failed)).isEqualTo(1);
		MvcTestResult again = check(failed);
		assertThat(again).hasStatus(409);
		assertThat(read(again, "$.error")).isEqualTo("READ_ONLY");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM check_run r JOIN build b ON b.id = r.build_id WHERE b.code = ?", Integer.class, failed)).isEqualTo(1);
	}

	@Test
	void 이_견적으로_시작하면_고칠_수_있고_확인_전인_새_견적이_생긴다() {
		String shared = share(checkedBuild());
		MvcTestResult started = mvc.post().uri("/api/builds/{code}/copy", shared).exchange();
		String code = (String) read(started, "$.code");
		assertThat(code).isNotEqualTo(shared);
		assertThat(readMap(started, "$")).containsEntry("readOnly", false).containsEntry("revision", 1).containsEntry("shared", null);
		assertThat(read(started, "$.purchase.reason")).isEqualTo("NOT_CHECKED");
		assertThat(read(started, "$.items[*].partId")).isEqualTo(read(get("/api/builds/" + shared), "$.items[*].partId"));
		put(code, "GPU", "{\"partId\": 10}");
		check(code);
		assertThat(read(get("/api/builds/" + shared), "$.items[7].partId")).isEqualTo(9);
		assertThat(mvc.post().uri("/api/builds/nothing123/copy").exchange()).hasStatus(404);
	}

	@Test
	void 품절이면_판정이_나빠지지_않는_가장_싼_대체품을_준다() {
		String shared = share(checkedBuild());
		assertThat(readMap(get("/api/builds/" + shared), "$.items[7]")).doesNotContainKey("substitute");
		soldOut(9, 900_000);
		// 10번은 케이스에 안 들어가고, 14번은 들어가지만 다른 칩셋이다
		part(14, "GPU", 500_000);
		jdbc.update("INSERT INTO gpu_spec (part_id, chipset_id, model_name, length_mm, thick_mm, height_mm, recommended_psu_w) VALUES (14, 2, 'e', 240, 40, 120, 500)");
		assertThat(readMap(get("/api/builds/" + shared), "$.items[7]")).containsEntry("substitute", null);
		part(15, "GPU", 980_000);
		jdbc.update("INSERT INTO gpu_spec (part_id, chipset_id, model_name, length_mm, thick_mm, height_mm, recommended_psu_w) VALUES (15, 1, 'f', 240, 40, 120, 650)");
		MvcTestResult build = get("/api/builds/" + shared);
		assertThat(read(build, "$.items[7].price.soldOut")).isEqualTo(true);
		assertThat(readMap(build, "$.items[7].substitute")).isEqualTo(Map.of("partId", 15, "name", "시험 15", "amount", 980_000,
				"priceDiff", 80_000, "verdictAfter", "PASS"));
	}

	@Test
	void 대체품은_개수를_그대로_두고_그_부품_하나만_바꿔_본다() {
		String code = checkedBuild();
		put(code, "STORAGE", "{\"partId\": 4}, {\"partId\": 4, \"owned\": true}");
		part(16, "RAM", 110_000);
		jdbc.update("INSERT INTO ram_spec (part_id, ram_type, total_gb, sticks, speed_mhz, height_mm) VALUES (16, 'DDR5', 16, 2, 5600, 32)");
		soldOut(3, 100_000);
		// 16GB 두 세트라서 하나로 세면 램이 모자라 주의가 된다
		assertThat(readMap(get("/api/builds/" + code), "$.items[2].substitute")).containsEntry("partId", 16)
			.containsEntry("amount", 220_000).containsEntry("priceDiff", 20_000).containsEntry("verdictAfter", "PASS");
	}

	String share(String code) {
		return (String) read(mvc.post().uri("/api/builds/{code}/share", code).exchange(), "$.code");
	}

	Object checkedOf(String shared) {
		return read(get("/api/builds/" + shared), "$.shared.checked");
	}

	void soldOut(long partId, int lastPrice) {
		jdbc.update("UPDATE part_price SET unit_price = NULL, sold_out = TRUE WHERE part_id = ?", partId);
		jdbc.update("INSERT INTO part_price (part_id, price_date, unit_price, collected_at) VALUES (?, ?, ?, NOW())", partId, TODAY.minusDays(1), lastPrice);
	}

	String checkedBuild() {
		String code = buildWith(9);
		put(code, "RAM", "{\"partId\": 3, \"quantity\": 2}");
		assertThat(read(check(code), "$.verdict")).isEqualTo("PASS");
		return code;
	}

	void assertClosed(String code, String message) {
		MvcTestResult result = purchase(code, "{\"route\": \"PARTS\"}");
		assertThat(result).hasStatus(409);
		assertThat(readMap(result, "$")).isEqualTo(Map.of("error", "PURCHASE_CLOSED", "message", message));
	}

	MvcTestResult purchase(String code, String body) {
		return mvc.post().uri("/api/builds/{code}/purchases", code).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	// ---------- 도우미 ----------

	void part(long id, String kind, int price) {
		jdbc.update("INSERT INTO part (id, kind, name, for_sale) VALUES (?, ?, ?, TRUE)", id, kind, "시험 " + id);
		jdbc.update("INSERT INTO part_price (part_id, price_date, unit_price, sold_out, collected_at) VALUES (?, ?, ?, FALSE, NOW())", id, TODAY, price);
	}

	String buildWith(long gpuId) {
		String code = (String) read(mvc.post().uri("/api/builds").exchange(), "$.code");
		List<String> kinds = List.of("CPU", "BOARD", "RAM", "STORAGE", "PSU", "COOLER", "CASE");
		for (int i = 0; i < kinds.size(); i++) {
			put(code, kinds.get(i), "{\"partId\": %d}".formatted(i + 1));
		}
		put(code, "GPU", "{\"partId\": %d}".formatted(gpuId));
		return code;
	}

	MvcTestResult check(String code) {
		return mvc.post().uri("/api/builds/{code}/check", code).exchange();
	}

	MvcTestResult get(String uri) {
		return mvc.get().uri(uri).exchange();
	}

	void put(String code, String kind, String items) {
		assertThat(mvc.put().uri("/api/builds/{code}/items/{kind}", code, kind)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"items\": [" + items + "]}")
			.exchange()).hasStatusOk();
	}

	static Object read(MvcTestResult result, String path) {
		return JsonPath.read(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8), path);
	}

	@SuppressWarnings("unchecked")
	static Map<String, Object> readMap(MvcTestResult result, String path) {
		return (Map<String, Object>) read(result, path);
	}

}
