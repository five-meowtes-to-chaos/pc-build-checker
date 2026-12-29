package com.fivemeowtes.pcbuild;

import static com.fivemeowtes.pcbuild.PartsAndBuildsApiTests.assertError;
import static com.fivemeowtes.pcbuild.PartsAndBuildsApiTests.read;
import static com.fivemeowtes.pcbuild.PartsAndBuildsApiTests.readMap;
import static org.assertj.core.api.Assertions.assertThat;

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

/** 부품, 가격, 프레임은 시험용으로 지어낸 값이다. 시험이 끝나면 되돌린다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecommendationApiTests {

	static final String AAA_FHD_60 = "\"game\": {\"gameGroup\": \"AAA\", \"resolution\": \"FHD\", \"targetFps\": 60, \"rayTracing\": false}";

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void 부품과_프레임을_넣는다() {
		part(1, "CPU", "시험 7500F 정품", "입문", 150_000);
		jdbc.update("INSERT INTO cpu_spec (part_id, socket, ram_types, max_power_w) VALUES (1, 'AM5', 'DDR5', 88)");
		part(2, "BOARD", "시험 보드", null, 100_000);
		jdbc.update("INSERT INTO board_spec (part_id, socket, chipset, form_factor, ram_type, ram_slots, x16_slot_pos, cpu_to_x16_mm) VALUES (2, 'AM5', 'B650', 'M-ATX', 'DDR5', 2, 2, 90)");
		part(3, "RAM", "시험 16GB", null, 150_000);
		part(4, "RAM", "시험 32GB", null, 300_000);
		part(5, "RAM", "시험 32GB 6000", null, 310_000);
		jdbc.update("INSERT INTO ram_spec (part_id, ram_type, total_gb, sticks, speed_mhz, height_mm) VALUES (3, 'DDR5', 16, 2, 5600, 32), (4, 'DDR5', 32, 2, 5600, 32), (5, 'DDR5', 32, 2, 6000, 32)");
		part(6, "STORAGE", "시험 1TB", null, 100_000);
		jdbc.update("INSERT INTO storage_spec (part_id, capacity_gb) VALUES (6, 1000)");
		part(7, "PSU", "시험 650W", null, 50_000);
		jdbc.update("INSERT INTO psu_spec (part_id, watt, efficiency, has_16pin, length_mm) VALUES (7, 650, 'BRONZE', FALSE, 140)");
		part(8, "COOLER", "시험 쿨러", null, 30_000);
		jdbc.update("INSERT INTO cooler_spec (part_id, cooler_type, tdp_w, width_mm, height_mm) VALUES (8, 'AIR', 200, 120, 155)");
		part(9, "CASE", "시험 케이스", null, 20_000);
		caseSpec(9, 400);
		jdbc.update("""
				INSERT INTO gpu_chipset (id, name, brand, tier, vram_gb, power_w) VALUES
				(1, 'RTX 5050', 'NVIDIA', '입문', 8, 130), (2, 'RTX 5060', 'NVIDIA', '보급', 8, 145),
				(3, 'RX 7600', 'AMD', '입문', 8, 165), (4, 'RX 9060 XT 16GB', 'AMD', '중급', 16, 160)
				""");
		gpu(10, 1, 300_000);
		gpu(11, 2, 500_000);
		gpu(12, 3, 290_000);
		gpu(13, 4, 600_000);
		jdbc.update("INSERT INTO bench_game (id, game_group, name, ray_tracing) VALUES (1, 'AAA', '시험 게임', FALSE)");
		for (int[] fps : new int[][] { { 1, 40 }, { 2, 70 }, { 3, 38 }, { 4, 90 } }) {
			jdbc.update("""
					INSERT INTO gpu_fps (chipset_id, bench_game_id, resolution, avg_fps, is_estimated, source_name, source_url, measured_on, settings)
					VALUES (?, 1, 'FHD', ?, FALSE, '시험', '시험', '2026-01-01', '울트라')
					""", fps[0], fps[1] + 0.9);
		}
		jdbc.update("""
				INSERT INTO cpu_fps (part_id, bench_game_id, max_fps, is_estimated, source_name, source_url, settings)
				VALUES (1, 1, 120, TRUE, '시험', '시험', '울트라')
				""");
	}

	void part(long id, String kind, String name, String tier, int price) {
		jdbc.update("INSERT INTO part (id, kind, name, tier, for_sale) VALUES (?, ?, ?, ?, TRUE)", id, kind, name, tier);
		jdbc.update("INSERT INTO part_price (part_id, price_date, unit_price, collected_at) VALUES (?, ?, ?, NOW())", id,
				LocalDate.now(ZoneId.of("Asia/Seoul")).minusDays(1), price);
	}

	void gpu(long id, int chipset, int price) {
		part(id, "GPU", "시험 그래픽카드 " + id, null, price);
		jdbc.update("INSERT INTO gpu_spec (part_id, chipset_id, model_name, length_mm, thick_mm, height_mm, recommended_psu_w, power_port) VALUES (?, ?, 'a', 250, 40, 120, 550, '8핀x1')",
				id, chipset);
	}

	void caseSpec(long id, int gpuMaxMm) {
		jdbc.update("""
				INSERT INTO case_spec (part_id, max_board, gpu_max_mm, cooler_max_mm, psu_max_mm, slot_count, front_type, has_intake_fan)
				VALUES (?, 'ATX', ?, 170, 180, 7, 'MESH', TRUE)
				""", id, gpuMaxMm);
	}

	MvcTestResult put(Object code, String kind, long partId) {
		return mvc.put().uri("/api/builds/{code}/items/{kind}", code, kind)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"items\": [{\"partId\": " + partId + "}]}")
			.exchange();
	}

	MvcTestResult recommend(int budget, String rest) {
		return post("{\"purpose\": \"GAME\", \"ownedItems\": [], \"budget\": " + budget + ", " + rest + "}");
	}

	MvcTestResult post(String body) {
		return mvc.post().uri("/api/recommendations").contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	MvcTestResult build(Object code) {
		return mvc.get().uri("/api/builds/{code}", code).exchange();
	}

	@Test
	void 예산이_넉넉하면_견적_하나를_저장하고_주소를_준다() {
		MvcTestResult result = recommend(1_500_000, AAA_FHD_60);
		assertThat(result).hasStatusOk();
		Map<String, Object> option = readMap(result, "$.options[0]");
		assertThat(readMap(result, "$")).containsOnlyKeys("result", "options", "minimumBudget").containsEntry("result", "OK")
			.containsEntry("minimumBudget", null);
		assertThat(read(result, "$.options.length()")).isEqualTo(1);
		assertThat(option).containsOnlyKeys("variant", "code", "total", "diffFromBudget", "upgrade")
			.containsEntry("variant", "ENOUGH").containsEntry("total", 1_250_000).containsEntry("diffFromBudget", -250_000)
			.containsEntry("upgrade", null);

		MvcTestResult build = build(option.get("code"));
		assertThat(read(build, "$.items[*].partId")).isEqualTo(List.of(1, 2, 4, 6, 7, 8, 9, 11));
		assertThat(readMap(build, "$")).containsEntry("total", 1_250_000).containsEntry("budget", 1_500_000)
			.containsEntry("variant", "ENOUGH").containsEntry("siblingCode", null).containsEntry("revision", 1);
		assertThat(readMap(build, "$.conditions")).isEqualTo(Map.of("purpose", "GAME", "game",
				Map.of("gameGroup", "AAA", "resolution", "FHD", "targetFps", 60, "rayTracing", false)));
	}

	@Test
	void 견적을_읽으면_예상_성능이_온다() {
		Object code = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		Map<String, Object> performance = readMap(build(code), "$.performance");
		assertThat(performance).containsOnlyKeys("purpose", "level", "target", "value", "unit", "gpuFps", "cpuFps",
				"bottleneck", "estimated", "settings", "measuredOn", "notice")
			.containsEntry("purpose", "GAME").containsEntry("level", "GOOD").containsEntry("target", 60)
			.containsEntry("value", 70).containsEntry("unit", "fps").containsEntry("gpuFps", 70).containsEntry("cpuFps", 120)
			.containsEntry("bottleneck", "GPU").containsEntry("estimated", false).containsEntry("settings", "울트라")
			.containsEntry("measuredOn", "2026-01-01").containsEntry("notice", null);
	}

	@Test
	void 다른_브랜드_견적이_서로를_가리킨다() {
		Object code = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		Map<String, Object> other = readMap(build(code), "$.otherBrand");
		assertThat(other).containsOnlyKeys("brand", "code", "total", "level", "changed").containsEntry("brand", "AMD")
			.containsEntry("total", 1_360_000).containsEntry("changed", false).containsEntry("level", "GOOD");
		assertThat(readMap(build(other.get("code")), "$.otherBrand")).containsEntry("brand", "NVIDIA").containsEntry("code", code);
	}

	@Test
	void 부품을_바꿔도_다른_브랜드_견적으로_오갈_수_있고_바꾼_견적이라고_알린다() {
		Object nvidia = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		Object amd = read(build(nvidia), "$.otherBrand.code");
		part(15, "CASE", "다른 케이스", null, 25_000);
		caseSpec(15, 400);
		assertThat(readMap(put(amd, "CASE", 15), "$.otherBrand")).containsEntry("code", nvidia).containsEntry("changed", false);
		assertThat(readMap(build(nvidia), "$.otherBrand")).containsEntry("code", amd).containsEntry("brand", "AMD")
			.containsEntry("total", 1_365_000).containsEntry("changed", true);
	}

	@Test
	void 두_견적의_그래픽카드_브랜드가_같아지면_양쪽에서_사라진다() {
		Object nvidia = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		Object amd = read(build(nvidia), "$.otherBrand.code");
		assertThat(readMap(put(amd, "GPU", 10), "$")).containsEntry("otherBrand", null);
		assertThat(readMap(build(nvidia), "$")).containsEntry("otherBrand", null);
	}

	@Test
	void 예산이_모자라면_두_견적이_서로를_가리킨다() {
		jdbc.update("UPDATE gpu_fps SET avg_fps = 50 WHERE chipset_id IN (2, 4)");
		MvcTestResult result = recommend(1_200_000, AAA_FHD_60);
		assertThat(read(result, "$.options[*].variant")).isEqualTo(List.of("IN_BUDGET", "MEET_GOAL"));
		assertThat((Integer) read(result, "$.options[0].total")).isLessThanOrEqualTo(1_200_000);
		Object first = read(result, "$.options[0].code");
		Object second = read(result, "$.options[1].code");
		assertThat(read(build(first), "$.siblingCode")).isEqualTo(second);
		assertThat(read(build(second), "$.siblingCode")).isEqualTo(first);
	}

	@Test
	void 최소_구성보다_예산이_적으면_만들_수_없다고_답한다() {
		assertThat(readMap(recommend(800_000, AAA_FHD_60), "$"))
			.isEqualTo(Map.of("result", "IMPOSSIBLE", "options", List.of(), "minimumBudget", 890_000));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM build", Integer.class)).isZero();
	}

	@Test
	void 가벼운_게임은_묶음만_보내도_된다() {
		Object code = read(recommend(1_000_000, "\"game\": {\"gameGroup\": \"LIGHT\"}"), "$.options[0].code");
		MvcTestResult build = build(code);
		assertThat(readMap(build, "$.conditions")).isEqualTo(Map.of("purpose", "GAME", "game", Map.of("gameGroup", "LIGHT")));
		assertThat(readMap(build, "$.performance")).containsEntry("level", null).containsEntry("target", null)
			.containsEntry("unit", null).containsEntry("notice", "가벼운 게임은 입문 등급으로 맞춰요");
	}

	@Test
	void 프레임_자료가_없으면_판정을_비우고_알린다() {
		jdbc.update("DELETE FROM cpu_fps");
		Object code = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		assertThat(readMap(build(code), "$.performance")).containsEntry("level", null).containsEntry("value", null)
			.containsEntry("notice", "이 조건에서 잰 자료가 없어 예상 프레임을 보여 드리지 못해요");
	}

	@Test
	void 그래픽카드가_들어가지_않는_케이스는_더_싸도_쓰지_않는다() {
		part(15, "CASE", "짧은 케이스", null, 10_000);
		caseSpec(15, 240);
		Object code = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		assertThat(read(build(code), "$.items[6].partId")).isEqualTo(9);
	}

	@Test
	void 추천한_견적은_간섭_확인을_통과한다() {
		Object code = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		assertThat(readMap(build(code), "$")).containsEntry("verdict", "PASS").containsEntry("issues", List.of());
	}

	@Test
	void 치수를_모르는_부품은_쓰지_않는다() {
		part(15, "COOLER", "높이를 모르는 쿨러", null, 10_000);
		jdbc.update("INSERT INTO cooler_spec (part_id, cooler_type, tdp_w, width_mm) VALUES (15, 'AIR', 200, 120)");
		Object code = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		assertThat(read(build(code), "$.items[5].partId")).isEqualTo(8);
	}

	@Test
	void 최상급_그래픽카드에_32GB면_64GB로_올리는_차액이_온다() {
		jdbc.update("INSERT INTO gpu_chipset (id, name, brand, tier, vram_gb, power_w) VALUES (5, 'RTX 5080', 'NVIDIA', '최상급', 16, 360)");
		gpu(16, 5, 2_000_000);
		part(17, "RAM", "시험 64GB", null, 900_000);
		part(18, "RAM", "비싼 64GB", null, 950_000);
		jdbc.update("INSERT INTO ram_spec (part_id, ram_type, total_gb, sticks, speed_mhz, height_mm) VALUES (17, 'DDR5', 64, 2, 6000, 32), (18, 'DDR5', 64, 2, 6000, 32)");
		Object code = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		assertThat(readMap(build(code), "$")).containsEntry("ramUpgrade", null);

		assertThat(readMap(put(code, "GPU", 16), "$.ramUpgrade")).isEqualTo(Map.of("totalGb", 64, "priceDiff", 600_000));
		assertThat(readMap(put(code, "RAM", 17), "$")).containsEntry("ramUpgrade", null);
	}

	@Test
	void 공랭_쿨러에_닿는_높은_64GB는_더_싸도_차액에_쓰지_않는다() {
		jdbc.update("INSERT INTO gpu_chipset (id, name, brand, tier, vram_gb, power_w) VALUES (5, 'RTX 5080', 'NVIDIA', '최상급', 16, 360)");
		gpu(16, 5, 2_000_000);
		part(17, "RAM", "높은 64GB", null, 800_000);
		part(18, "RAM", "낮은 64GB", null, 900_000);
		jdbc.update("INSERT INTO ram_spec (part_id, ram_type, total_gb, sticks, speed_mhz, height_mm) VALUES (17, 'DDR5', 64, 2, 6000, 45), (18, 'DDR5', 64, 2, 6000, 32)");
		Object code = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		assertThat(readMap(put(code, "GPU", 16), "$.ramUpgrade")).containsEntry("priceDiff", 600_000);

		part(19, "COOLER", "시험 수랭", null, 100_000);
		jdbc.update("INSERT INTO cooler_spec (part_id, cooler_type, tdp_w, rad_fans) VALUES (19, 'LIQUID', 300, 2)");
		assertThat(readMap(put(code, "COOLER", 19), "$.ramUpgrade")).containsEntry("priceDiff", 500_000);
	}

	@Test
	void 품절인_부품은_쓰지_않는다() {
		jdbc.update("INSERT INTO part_price (part_id, price_date, unit_price, sold_out, collected_at) VALUES (11, ?, NULL, TRUE, NOW())",
				LocalDate.now(ZoneId.of("Asia/Seoul")));
		gpu(14, 2, 510_000);
		Object code = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		assertThat(read(build(code), "$.items[7].partId")).isEqualTo(14);
	}

	@Test
	void 부품을_바꾸면_성능은_다시_계산한다() {
		Object code = read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
		MvcTestResult changed = mvc.put().uri("/api/builds/{code}/items/GPU", code)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"items\": [{\"partId\": 10}]}")
			.exchange();
		assertThat(readMap(changed, "$.performance")).containsEntry("level", "HARD").containsEntry("value", 40);
		MvcTestResult emptied = mvc.put().uri("/api/builds/{code}/items/GPU", code)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"items\": []}")
			.exchange();
		assertThat(readMap(emptied, "$")).containsEntry("performance", null);
	}

	@Test
	void 팔_부품이_모자라면_잠시_뒤에_다시_하라고_답한다() {
		jdbc.update("UPDATE part SET active = FALSE WHERE kind = 'PSU'");
		assertError(recommend(1_500_000, AAA_FHD_60), 503, "NO_PARTS");
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"purpose\": \"GAME\", \"budget\": 799999, " + AAA_FHD_60 + "}",
			"{\"purpose\": \"GAME\", \"budget\": null, " + AAA_FHD_60 + "}", "{\"budget\": 1500000, " + AAA_FHD_60 + "}",
			"{\"purpose\": \"GAME\", \"budget\": 1500000}", "{\"purpose\": \"GAME\", \"budget\": 1500000, \"game\": {}}",
			"{\"purpose\": \"GAME\", \"budget\": 1500000, \"game\": {\"gameGroup\": \"AAA\", \"targetFps\": 60}}",
			"{\"purpose\": \"GAME\", \"budget\": 1500000, \"game\": {\"gameGroup\": \"AAA\", \"resolution\": \"FHD\", \"targetFps\": 100}}",
			"{\"purpose\": \"GAME\", \"budget\": 1500000, \"game\": {\"gameGroup\": \"FPS\", \"resolution\": \"FHD\", \"targetFps\": 60, \"rayTracing\": true}}",
			"{\"purpose\": \"VIDEO\", \"budget\": 1500000}",
			"{\"purpose\": \"GAME\", \"budget\": 1500000, \"ownedItems\": [{\"kind\": \"PSU\", \"unknown\": true}], " + AAA_FHD_60 + "}" })
	void 값이_틀리거나_아직_만들지_않은_용도면_BAD_INPUT이다(String body) {
		assertError(post(body), 400, "BAD_INPUT");
	}

}
