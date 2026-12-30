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
			"{\"purpose\": \"VIDEO\", \"budget\": 1500000}", "{\"purpose\": \"LOCAL_AI\", \"budget\": 1500000}",
			"{\"purpose\": \"VIDEO\", \"budget\": 1500000, \"video\": {\"resolution\": \"FHD\"}}",
			"{\"purpose\": \"VIDEO\", \"budget\": 1500000, \"video\": {\"resolution\": \"QHD\", \"work\": \"CUT\"}}",
			"{\"purpose\": \"LOCAL_AI\", \"budget\": 1500000, \"localAi\": {\"runsLocally\": true}}",
			"{\"purpose\": \"LOCAL_AI\", \"budget\": 1500000, \"localAi\": {\"task\": \"CHAT\"}}" })
	void 값이_틀리면_BAD_INPUT이다(String body) {
		assertError(post(body), 400, "BAD_INPUT");
	}

	// ---------- 영상 편집, 로컬 AI (#84) ----------

	MvcTestResult video(String resolution, String work) {
		return post("{\"purpose\": \"VIDEO\", \"budget\": 9000000, \"video\": {\"resolution\": \"%s\", \"work\": \"%s\"}}".formatted(resolution,
				work));
	}

	MvcTestResult localAi(String task) {
		return post("{\"purpose\": \"LOCAL_AI\", \"budget\": 9000000, \"localAi\": {\"runsLocally\": true, \"task\": \"%s\"}}".formatted(task));
	}

	void 저장장치_2TB를_넣는다() {
		part(40, "STORAGE", "시험 2TB", null, 180_000);
		jdbc.update("INSERT INTO storage_spec (part_id, capacity_gb) VALUES (40, 2000)");
	}

	@Test
	void 영상_편집_견적을_저장하고_근거를_보여_준다() {
		저장장치_2TB를_넣는다();
		Map<String, Object> option = readMap(video("FHD", "CUT"), "$.options[0]");
		assertThat(option).containsEntry("variant", "ENOUGH").containsEntry("total", 980_000);

		MvcTestResult build = build(option.get("code"));
		assertThat(read(build, "$.items[*].partId")).isEqualTo(List.of(1, 2, 3, 40, 7, 8, 9, 10));
		assertThat(readMap(build, "$")).containsEntry("verdict", "PASS").containsEntry("ramUpgrade", null);
		assertThat(readMap(build, "$.conditions"))
			.isEqualTo(Map.of("purpose", "VIDEO", "video", Map.of("resolution", "FHD", "work", "CUT")));
		assertThat(readMap(build, "$.otherBrand")).containsEntry("brand", "AMD").containsEntry("level", "GOOD");
		assertThat(readMap(build, "$.performance")).containsOnlyKeys("purpose", "level", "target", "value", "unit", "gpuFps", "cpuFps",
				"bottleneck", "estimated", "settings", "measuredOn", "notice", "requirements")
			.containsEntry("purpose", "VIDEO").containsEntry("level", "GOOD").containsEntry("target", null).containsEntry("unit", null)
			.containsEntry("notice", null);
		assertThat(readMap(build, "$.performance.requirements[0]"))
			.isEqualTo(Map.of("name", "RAM", "needed", 16, "actual", 16, "unit", "GB", "ok", true));
		assertThat(readMap(build, "$.performance.requirements[1]"))
			.isEqualTo(Map.of("name", "VRAM", "needed", 4, "actual", 8, "unit", "GB", "ok", true));
		assertThat(readMap(build, "$.performance.requirements[2]")).containsEntry("name", "DECODER").containsEntry("needed", null)
			.containsEntry("ok", true);
	}

	@Test
	void 색보정에_디코더가_없으면_RTX_50으로_바꿀_차액을_알린다() {
		저장장치_2TB를_넣는다();
		Object code = read(video("FHD", "COLOR"), "$.options[0].code");
		assertThat(readMap(put(code, "GPU", 12), "$.performance")).containsEntry("level", "OK").containsEntry("fix",
				Map.of("message", "RTX 50 그래픽카드로 바꾸면 예상 성능이 올라가요", "priceDiff", 10_000));
	}

	@Test
	void 직접_적은_CPU도_이름으로_디코더를_찾는다() {
		저장장치_2TB를_넣는다();
		Object code = read(video("FHD", "COLOR"), "$.options[0].code");
		put(code, "GPU", 12);
		MvcTestResult mine = mvc.put().uri("/api/builds/{code}/items/CPU", code)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"items\": [{\"owned\": true, \"customName\": \"인텔 i7-12700K\"}]}")
			.exchange();
		assertThat(readMap(mine, "$.performance")).containsEntry("level", "GOOD").containsEntry("notice",
				"카메라로 찍은 H.264 4:2:2 영상은 재생이 끊길 수 있어요");
	}

	@Test
	void 램을_비우면_용량을_몰라_계산하지_못했다고_알린다() {
		저장장치_2TB를_넣는다();
		Object code = read(video("FHD", "CUT"), "$.options[0].code");
		MvcTestResult emptied = mvc.put().uri("/api/builds/{code}/items/RAM", code)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"items\": []}")
			.exchange();
		assertThat(readMap(emptied, "$.performance")).containsEntry("level", null).containsEntry("notice",
				"램 용량을 몰라 영상 편집 예상 성능을 계산하지 못했어요");
	}

	@Test
	void 로컬_AI_견적은_그래픽카드_메모리로_예상_성능을_준다() {
		저장장치_2TB를_넣는다();
		MvcTestResult build = build(read(localAi("CHAT"), "$.options[0].code"));
		assertThat(readMap(build, "$.conditions"))
			.isEqualTo(Map.of("purpose", "LOCAL_AI", "localAi", Map.of("runsLocally", true, "task", "CHAT")));
		assertThat(readMap(build, "$.performance")).containsOnlyKeys("purpose", "level", "target", "value", "unit", "gpuFps", "cpuFps",
				"bottleneck", "estimated", "settings", "measuredOn", "notice")
			.containsEntry("purpose", "LOCAL_AI").containsEntry("level", "GOOD").containsEntry("target", 8).containsEntry("value", 8)
			.containsEntry("unit", "GB").containsEntry("notice", null);
	}

	@Test
	void 로컬_AI가_쾌적하지_않으면_쾌적한_그래픽카드와_차액을_알린다() {
		저장장치_2TB를_넣는다();
		Object code = read(localAi("CODING"), "$.options[0].code");
		assertThat(readMap(build(code), "$.performance")).containsEntry("level", "OK").containsEntry("target", 12).containsEntry("fix",
				Map.of("message", "쾌적하려면 RX 9060 XT 16GB", "priceDiff", 300_000));
	}

	@Test
	void 저장장치_3TB는_SSD_두_개로_담고_간섭_확인을_통과한다() {
		저장장치_2TB를_넣는다();
		jdbc.update("INSERT INTO gpu_chipset (id, name, brand, tier, vram_gb, power_w) VALUES (5, 'RTX 5090', 'NVIDIA', '최상급', 32, 575)");
		gpu(41, 5, 5_000_000);
		part(42, "RAM", "시험 64GB", null, 900_000);
		jdbc.update("INSERT INTO ram_spec (part_id, ram_type, total_gb, sticks, speed_mhz, height_mm) VALUES (42, 'DDR5', 64, 2, 6000, 32)");
		part(43, "PSU", "시험 1000W", null, 150_000);
		jdbc.update("INSERT INTO psu_spec (part_id, watt, efficiency, has_16pin, length_mm) VALUES (43, 1000, 'GOLD', TRUE, 140)");
		part(44, "BOARD", "슬롯이 두 개인 보드", null, 120_000);
		jdbc.update("INSERT INTO board_spec (part_id, socket, chipset, form_factor, ram_type, ram_slots, x16_slot_pos, cpu_to_x16_mm, m2_slots) VALUES (44, 'AM5', 'B650', 'M-ATX', 'DDR5', 2, 2, 90, 2)");
		MvcTestResult build = build(read(localAi("ADVANCED"), "$.options[0].code"));
		assertThat(read(build, "$.items[*].partId")).isEqualTo(List.of(1, 44, 42, 40, 6, 43, 8, 9, 41));
		assertThat(readMap(build, "$")).containsEntry("verdict", "PASS").containsEntry("issues", List.of());
	}

	@Test
	void 작업_용도도_최소_구성보다_예산이_적으면_만들_수_없다고_답한다() {
		저장장치_2TB를_넣는다();
		assertThat(readMap(post("{\"purpose\": \"VIDEO\", \"budget\": 800000, \"video\": {\"resolution\": \"FHD\", \"work\": \"CUT\"}}"), "$"))
			.isEqualTo(Map.of("result", "IMPOSSIBLE", "options", List.of(), "minimumBudget", 970_000));
	}

	@Test
	void AI_서비스만_쓰면_다른_용도를_고르라고_답한다() {
		MvcTestResult result = post("{\"purpose\": \"LOCAL_AI\", \"budget\": 1500000, \"localAi\": {\"runsLocally\": false}}");
		assertError(result, 400, "BAD_INPUT");
		assertThat(result).bodyText().contains("다른 용도를 골라 주세요");
	}

	@Test
	void 작업_용도_업그레이드는_아직_받지_않는다() {
		옛_PC를_목록에_넣는다(40, 100);
		assertError(post("{\"purpose\": \"VIDEO\", \"budget\": null, \"ownedItems\": [" + MY_PC + "], \"video\": {\"resolution\": \"FHD\", \"work\": \"CUT\"}}"),
				400, "BAD_INPUT");
	}

	// ---------- 다른 용도 확인 (#85) ----------

	MvcTestResult otherUse(Object code, String query) {
		return mvc.get().uri("/api/builds/" + code + "/performance?" + query).exchange();
	}

	Object 게임_견적() {
		return read(recommend(1_500_000, AAA_FHD_60), "$.options[0].code");
	}

	@Test
	void 게임_견적을_영상_편집과_로컬_AI로_쓰면_어떤지_알려_준다() {
		Object code = 게임_견적();
		put(code, "GPU", 12);
		MvcTestResult video = otherUse(code, "purpose=VIDEO&resolution=FHD&work=CUT");
		assertThat(video).hasStatusOk();
		assertThat(readMap(video, "$")).containsOnlyKeys("purpose", "level", "target", "value", "unit", "gpuFps", "cpuFps", "bottleneck",
				"estimated", "settings", "measuredOn", "notice", "requirements")
			.containsEntry("purpose", "VIDEO").containsEntry("level", "GOOD")
			.containsEntry("notice", "카메라로 찍은 10비트 4:2:2 영상은 재생이 끊길 수 있어요");
		assertThat(readMap(video, "$.requirements[1]")).isEqualTo(Map.of("name", "VRAM", "needed", 4, "actual", 8, "unit", "GB", "ok", true));
		assertThat(readMap(otherUse(code, "purpose=LOCAL_AI&task=CHAT"), "$")).containsEntry("purpose", "LOCAL_AI")
			.containsEntry("level", "GOOD").containsEntry("target", 8).containsEntry("value", 8).containsEntry("unit", "GB");
	}

	@Test
	void 다른_게임_목표로도_묻고_견적의_조건은_그대로_둔다() {
		Object code = 게임_견적();
		Object before = read(build(code), "$.conditions");
		assertThat(readMap(otherUse(code, "purpose=GAME&gameGroup=AAA&resolution=FHD&targetFps=144"), "$")).containsEntry("purpose", "GAME")
			.containsEntry("level", "HARD").containsEntry("target", 144).containsEntry("value", 70).containsEntry("unit", "fps");
		assertThat(read(build(code), "$.conditions")).isEqualTo(before);
	}

	@Test
	void 견적의_목표와_같게_물으면_견적의_예상_성능과_같다() {
		Object code = 게임_견적();
		assertThat(readMap(otherUse(code, "purpose=GAME&gameGroup=AAA&resolution=FHD&targetFps=60&rayTracing=false"), "$"))
			.isEqualTo(readMap(build(code), "$.performance"));
	}

	@Test
	void 버거워도_바꿀_부품은_추천하지_않는다() {
		Object code = 게임_견적();
		put(code, "GPU", 12);
		assertThat(readMap(otherUse(code, "purpose=VIDEO&resolution=UHD&work=COLOR"), "$")).containsEntry("level", "HARD")
			.doesNotContainKey("fix");
		assertThat(readMap(otherUse(code, "purpose=LOCAL_AI&task=ADVANCED"), "$")).doesNotContainKey("fix");
	}

	@Test
	void 프레임_자료가_없는_목표는_안내_문구를_준다() {
		assertThat(readMap(otherUse(게임_견적(), "purpose=GAME&gameGroup=AAA&resolution=UHD&targetFps=60"), "$")).containsEntry("level", null)
			.containsEntry("notice", "이 조건에서 잰 자료가 없어 예상 프레임을 보여 드리지 못해요");
	}

	@Test
	void 가벼운_게임으로_쓰는_것을_물으면_입문_등급이면_충분하다고_한다() {
		assertThat(readMap(otherUse(게임_견적(), "purpose=GAME&gameGroup=LIGHT"), "$")).containsEntry("purpose", "GAME")
			.containsEntry("level", null)
			.containsEntry("notice", "가벼운 게임은 입문 등급 그래픽카드면 충분해요");
	}

	@Test
	void 직접_고른_견적도_묻고_그래픽카드와_CPU가_없으면_골라_달라고_한다() {
		Object code = read(mvc.post().uri("/api/builds").exchange(), "$.code");
		assertThat(readMap(otherUse(code, "purpose=LOCAL_AI&task=CHAT"), "$")).containsEntry("purpose", "LOCAL_AI").containsEntry("level", null)
			.containsEntry("notice", "그래픽카드와 CPU를 고르면 예상 성능을 볼 수 있어요");
		assertThat(readMap(otherUse(code, "purpose=GAME&gameGroup=LIGHT"), "$")).containsEntry("notice",
				"가벼운 게임은 입문 등급 그래픽카드면 충분해요");
		put(code, "GPU", 10);
		put(code, "CPU", 1);
		put(code, "RAM", 3);
		assertThat(readMap(otherUse(code, "purpose=LOCAL_AI&task=CHAT"), "$")).containsEntry("level", "GOOD");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "purpose=OFFICE", "purpose=VIDEO", "purpose=VIDEO&resolution=QHD&work=CUT", "purpose=LOCAL_AI",
			"purpose=GAME&gameGroup=AAA&resolution=FHD", "purpose=GAME&gameGroup=AAA&resolution=FHD&targetFps=many",
			"purpose=GAME&gameGroup=FPS&resolution=FHD&targetFps=60&rayTracing=true" })
	void 다른_용도의_값이_틀리면_BAD_INPUT이다(String query) {
		assertError(otherUse(게임_견적(), query), 400, "BAD_INPUT");
	}

	@Test
	void 없는_견적의_다른_용도는_NOT_FOUND다() {
		assertError(otherUse("nothing000", "purpose=LOCAL_AI&task=CHAT"), 404, "NOT_FOUND");
	}

	// ---------- 업그레이드 (#35) ----------

	static final String MY_CPU = "{\"kind\": \"CPU\", \"partId\": 31, \"quantity\": 1, \"owned\": true, \"assumed\": false}";

	static final String MY_GPU = "{\"kind\": \"GPU\", \"partId\": 30, \"quantity\": 1, \"owned\": true, \"assumed\": true}";

	static final String MY_BOARD = "{\"kind\": \"BOARD\", \"quantity\": 1, \"owned\": true, \"customName\": \"B360M\", \"customSpec\": {\"socket\": \"LGA1151v2\", \"ramType\": \"DDR4\", \"formFactor\": null}}";

	static final String MY_RAM = "{\"kind\": \"RAM\", \"quantity\": 1, \"owned\": true, \"customName\": \"16.0GB\", \"customSpec\": {\"ramType\": \"DDR4\", \"totalGb\": 16}}";

	static final String MY_PC = MY_CPU + ", " + MY_GPU + ", " + MY_BOARD + ", " + MY_RAM;

	static final String UNKNOWN_PSU_AND_CASE = ", {\"kind\": \"PSU\", \"unknown\": true}, {\"kind\": \"CASE\", \"unknown\": true}";

	void 옛_PC를_목록에_넣는다(double gpuFps, double cpuFps) {
		jdbc.update("INSERT INTO gpu_chipset (id, name, brand, tier, vram_gb, power_w) VALUES (20, 'GTX 1660', 'NVIDIA', NULL, 6, 120)");
		jdbc.update("INSERT INTO part (id, kind, name, for_sale) VALUES (30, 'GPU', 'GTX 1660', FALSE), (31, 'CPU', '인텔 코어i5-9400F', FALSE)");
		jdbc.update("INSERT INTO gpu_spec (part_id, chipset_id, model_name, length_mm) VALUES (30, 20, 'GTX 1660', 280)");
		jdbc.update("INSERT INTO cpu_spec (part_id, socket, ram_types, max_power_w) VALUES (31, 'LGA1151v2', 'DDR4', 65)");
		jdbc.update("""
				INSERT INTO gpu_fps (chipset_id, bench_game_id, resolution, avg_fps, is_estimated, source_name, source_url)
				VALUES (20, 1, 'FHD', ?, TRUE, '시험', '시험')
				""", gpuFps);
		jdbc.update("""
				INSERT INTO cpu_fps (part_id, bench_game_id, max_fps, is_estimated, source_name, source_url)
				VALUES (31, 1, ?, FALSE, '시험', '시험')
				""", cpuFps);
	}

	MvcTestResult upgrade(Integer budget, String ownedItems) {
		return post("{\"purpose\": \"GAME\", \"budget\": " + budget + ", \"ownedItems\": [" + ownedItems + "], " + AAA_FHD_60 + "}");
	}

	@Test
	void 업그레이드는_바꿀_부품만_사고_쓰던_부품과_함께_저장한다() {
		옛_PC를_목록에_넣는다(40, 100);
		MvcTestResult result = upgrade(null, MY_PC + UNKNOWN_PSU_AND_CASE);
		assertThat(result).hasStatusOk();
		Map<String, Object> option = readMap(result, "$.options[0]");
		assertThat(readMap(result, "$")).containsOnlyKeys("result", "options", "minimumBudget").containsEntry("result", "OK");
		assertThat(option).containsEntry("variant", "ENOUGH").containsEntry("total", 500_000).containsEntry("diffFromBudget", null);
		Map<String, Object> upgrade = readMap(result, "$.options[0].upgrade");
		assertThat(upgrade).isEqualTo(Map.of("keep", List.of("CPU", "BOARD", "RAM", "STORAGE", "PSU", "COOLER", "CASE"), "replace",
				List.of(Map.of("kind", "GPU", "ownedName", "GTX 1660", "reason", "PERFORMANCE", "message", "목표 60프레임에 모자라요",
						"partId", 11, "name", "시험 그래픽카드 11", "amount", 500_000, "alternatives", List.of())),
				"unknown", List.of("PSU", "CASE"), "uncertain",
				List.of(Map.of("kind", "GPU", "message", "기준 근처라 확실하지 않아요"))));

		MvcTestResult build = build(option.get("code"));
		assertThat(readMap(build, "$")).containsEntry("total", 500_000).containsEntry("budget", null).containsEntry("verdict", "WARN");
		assertThat(readMap(build, "$.upgrade")).isEqualTo(upgrade);
		assertThat(read(build, "$.items[*].owned")).isEqualTo(List.of(true, true, true, true, true, true, true, false));
		assertThat(readMap(build, "$.items[1]")).containsEntry("customName", "B360M");
		assertThat(readMap(build, "$.items[3]")).containsEntry("customName", "쓰던 저장장치");
		assertThat(readMap(build, "$.items[4]")).containsEntry("unknown", true);
		assertThat(readMap(build, "$.performance")).containsEntry("value", 70).containsEntry("cpuFps", 100);
		assertThat(readMap(build, "$.otherBrand")).containsEntry("brand", "AMD").containsEntry("total", 600_000);
	}

	@Test
	void 업그레이드_견적의_부품을_바꾸면_바꾼_것도_지금_부품으로_보여_준다() {
		옛_PC를_목록에_넣는다(40, 100);
		Object code = read(upgrade(null, MY_PC + UNKNOWN_PSU_AND_CASE), "$.options[0].code");
		assertThat(readMap(put(code, "GPU", 10), "$.upgrade.replace[0]")).containsEntry("name", "시험 그래픽카드 10")
			.containsEntry("amount", 300_000).containsEntry("ownedName", "GTX 1660");
		assertThat(read(put(code, "PSU", 7), "$.upgrade.keep")).isEqualTo(List.of("CPU", "BOARD", "RAM", "STORAGE", "COOLER", "CASE"));
		assertThat(read(build(code), "$.upgrade.unknown")).isEqualTo(List.of("CASE"));
	}

	@Test
	void 공유하거나_새로_시작한_견적에도_바꾼_이유가_남는다() {
		옛_PC를_목록에_넣는다(40, 100);
		Object code = read(upgrade(null, MY_PC + UNKNOWN_PSU_AND_CASE), "$.options[0].code");
		Object upgrade = readMap(build(code), "$.upgrade");
		Object shared = read(mvc.post().uri("/api/builds/{code}/share", code).exchange(), "$.code");
		assertThat(readMap(build(shared), "$.upgrade")).isEqualTo(upgrade);
		assertThat(readMap(mvc.post().uri("/api/builds/{code}/copy", shared).exchange(), "$.upgrade")).isEqualTo(upgrade);
	}

	@Test
	void 케이스까지_바꾸면_길이를_확인할_싼_케이스를_함께_준다() {
		옛_PC를_목록에_넣는다(100, 40);
		part(15, "CASE", "짧은 케이스", null, 10_000);
		caseSpec(15, 270);
		String rest = ", {\"kind\": \"COOLER\", \"unknown\": true}, {\"kind\": \"CASE\", \"owned\": true, \"customName\": \"내 케이스\", \"customSpec\": {\"maxBoard\": \"M-ITX\", \"gpuMaxMm\": 300, \"coolerMaxMm\": 160, \"psuMaxMm\": 180}}";
		MvcTestResult result = upgrade(null, MY_PC + rest);
		assertThat(read(result, "$.options[0].upgrade.replace[*].kind")).isEqualTo(List.of("CPU", "BOARD", "RAM", "CASE"));
		Map<String, Object> alternative = readMap(result, "$.options[0].upgrade.replace[3].alternatives[0]");
		assertThat(alternative).isEqualTo(Map.of("partId", 15, "name", "짧은 케이스", "amount", 10_000, "priceDiff", -10_000, "verdictAfter",
				"WARN", "message", "제품에 따라 안 들어갈 수 있어요. 그래픽카드 길이를 확인하세요"));
		Object code = read(result, "$.options[0].code");
		assertThat(readMap(build(code), "$.upgrade.replace[3].alternatives[0]")).isEqualTo(alternative);
		assertThat(read(put(code, "CASE", 15), "$.upgrade.replace[3].alternatives")).isEqualTo(List.of());
	}

	@Test
	void 더_물을_것이_있으면_저장하지_않고_질문만_준다() {
		옛_PC를_목록에_넣는다(40, 100);
		MvcTestResult result = upgrade(null, MY_PC);
		assertThat(readMap(result, "$")).containsOnlyKeys("result", "options", "minimumBudget", "questions")
			.containsEntry("result", "NEED_INFO").containsEntry("options", List.of());
		assertThat(readMap(result, "$.questions[0]")).isEqualTo(Map.of("code", "NOT_IN_SCREENSHOT", "kind", "PSU", "message",
				"파워는 스크린샷에 나오지 않아요. 알면 골라 주세요", "next", "PICK_PART"));
		assertThat(read(result, "$.questions[*].kind")).isEqualTo(List.of("PSU", "CASE"));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM build", Integer.class)).isZero();
	}

	@Test
	void 바꿀_것이_없으면_없다고_하고_기준_근처면_알린다() {
		옛_PC를_목록에_넣는다(50, 100);
		assertThat(readMap(upgrade(null, MY_PC), "$")).containsOnlyKeys("result", "options", "minimumBudget", "uncertain")
			.containsEntry("result", "NO_CHANGE").containsEntry("options", List.of())
			.containsEntry("uncertain", List.of(Map.of("kind", "GPU", "message", "기준 근처라 확실하지 않아요")));
	}

	@Test
	void 목록에_없는_CPU면_성능_자료가_없다고_답한다() {
		옛_PC를_목록에_넣는다(40, 100);
		String cpu = "{\"kind\": \"CPU\", \"owned\": true, \"customName\": \"내 CPU\", \"customSpec\": {\"socket\": 1151}}";
		assertThat(readMap(upgrade(null, cpu + ", " + MY_GPU), "$")).containsEntry("result", "NO_PERFORMANCE_DATA")
			.containsEntry("options", List.of());
	}

	@Test
	void 제품을_모른다고_답한_그래픽카드도_칩셋으로_판정한다() {
		옛_PC를_목록에_넣는다(40, 100);
		String gpu = "{\"kind\": \"GPU\", \"partId\": 30, \"quantity\": 1, \"owned\": true, \"assumed\": true, \"unknown\": true}";
		assertThat(readMap(upgrade(null, MY_CPU + ", " + gpu + UNKNOWN_PSU_AND_CASE), "$")).containsEntry("result", "OK");
	}

	@Test
	void 업그레이드는_적은_예산도_받고_모자라면_급_표_부품만_준다() {
		옛_PC를_목록에_넣는다(40, 100);
		MvcTestResult result = upgrade(200_000, MY_PC + UNKNOWN_PSU_AND_CASE);
		assertThat(read(result, "$.options[*].variant")).isEqualTo(List.of("MEET_GOAL"));
		assertThat(read(result, "$.options[0].diffFromBudget")).isEqualTo(300_000);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"kind\": \"CPU\", \"partId\": 999}", "{\"kind\": \"GPU\", \"partId\": 31}",
			"{\"kind\": \"FAN\", \"unknown\": true}", "{\"unknown\": true}", "{\"kind\": \"PSU\"}", "null",
			"{\"kind\": \"PSU\", \"partId\": 7, \"unknown\": true}",
			"{\"kind\": \"PSU\", \"unknown\": true}, {\"kind\": \"PSU\", \"unknown\": true}", MY_PC + ", "
					+ "{\"kind\": \"COOLER\", \"customName\": \"내 쿨러\", \"customSpec\": {\"tdpW\": -1}}" + UNKNOWN_PSU_AND_CASE })
	void 가진_부품의_모양이_틀리면_BAD_INPUT이다(String ownedItems) {
		옛_PC를_목록에_넣는다(40, 100);
		assertError(upgrade(null, ownedItems), 400, "BAD_INPUT");
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, -1 })
	void 가진_부품의_개수가_1보다_적으면_BAD_INPUT이다(int quantity) {
		옛_PC를_목록에_넣는다(40, 100);
		String storage = ", {\"kind\": \"STORAGE\", \"customName\": \"내 SSD\", \"customSpec\": {\"capacityGb\": 500}, \"quantity\": %d}".formatted(quantity);
		assertError(upgrade(null, MY_PC + UNKNOWN_PSU_AND_CASE + storage), 400, "BAD_INPUT");
	}

	@Test
	void 업그레이드_예산이_0원이면_BAD_INPUT이다() {
		옛_PC를_목록에_넣는다(40, 100);
		assertError(upgrade(0, MY_PC), 400, "BAD_INPUT");
	}

}
