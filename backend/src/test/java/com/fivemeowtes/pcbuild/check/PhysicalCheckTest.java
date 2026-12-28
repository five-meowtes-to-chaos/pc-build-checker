package com.fivemeowtes.pcbuild.check;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.check.PhysicalParts.Board;
import com.fivemeowtes.pcbuild.check.PhysicalParts.Case;
import com.fivemeowtes.pcbuild.check.PhysicalParts.Cooler;
import com.fivemeowtes.pcbuild.check.PhysicalParts.Gpu;
import com.fivemeowtes.pcbuild.check.PhysicalParts.Psu;
import com.fivemeowtes.pcbuild.check.PhysicalParts.Ram;

/** 01 5-1과 API 초안 v0.3 3-5의 예·기준값으로 만든 시험 (이슈 #31 완료 조건). DB 없이 돈다. */
class PhysicalCheckTest {

    // API 3-5 dimensions 예시와 같은 케이스: gpuMax 300, coolerMax 160, psuMax 160
    static final Case CASE = new Case(300.0, 160.0, 160.0, 7, "ATX", 360, false);
    static final Gpu GPU_OK = new Gpu(280.0, 120.0, 50.0, false, false, false);
    static final Cooler AIR = new Cooler(false, 154.5, 125.0, null, false, false);
    static final Ram RAM_33 = new Ram(33.0, false);
    static final Psu PSU = new Psu(150.0, false);
    static final Board BOARD = new Board("M-ATX", 2, 90.0, false);

    static PhysicalParts parts(Gpu g, Case c, Cooler co, Ram r, Psu p, Board b) {
        return new PhysicalParts(g, c, co, r, p, b);
    }

    static CheckIssue only(List<CheckIssue> issues, String check) {
        List<CheckIssue> hit = issues.stream().filter(i -> i.check().equals(check)).toList();
        assertEquals(1, hit.size(), check + " " + issues);
        return hit.get(0);
    }

    static boolean none(List<CheckIssue> issues, String check) {
        return issues.stream().noneMatch(i -> i.check().equals(check) || check.equals(i.about()));
    }

    @Test
    void 모두_들어가면_걸린_항목이_없다() {
        List<CheckIssue> r = PhysicalCheck.run(parts(GPU_OK, CASE, AIR, RAM_33, PSU, BOARD));
        assertTrue(r.isEmpty(), r.toString());
        assertEquals(Verdict.PASS, PhysicalCheck.verdict(r));
        assertNull(PhysicalCheck.stopAt(r));
    }

    @Test
    void API_예시_그래픽카드_338mm는_불가_38mm_높이는_주의_15mm() {
        Gpu gpu = new Gpu(338.0, 140.0, 50.0, false, false, false);
        List<CheckIssue> r = PhysicalCheck.run(parts(gpu, CASE, AIR, RAM_33, PSU, BOARD));
        CheckIssue len = only(r, "GPU_LENGTH");
        assertEquals(Verdict.FAIL, len.verdict());
        assertEquals(38.0, len.over());
        assertEquals("그래픽카드가 케이스보다 38mm 길어요", len.message());
        CheckIssue h = only(r, "GPU_HEIGHT");
        assertEquals(Verdict.WARN, h.verdict());
        assertEquals("SIDE_PANEL", h.step());
        assertEquals(175.0, h.actual());
        assertEquals("전원 케이블이 옆판에 눌릴 수 있어요. 케이블 자리까지 15mm 모자라요", h.message());
        assertEquals(Verdict.FAIL, PhysicalCheck.verdict(r));
        assertEquals("GPU", PhysicalCheck.stopAt(r));
    }

    @Test
    void 여유_5mm_미만은_주의_5mm면_통과() {
        List<CheckIssue> r = PhysicalCheck.run(parts(new Gpu(297.0, 120.0, 50.0, false, false, false), CASE, null, null, null, null));
        assertEquals(Verdict.WARN, only(r, "GPU_LENGTH").verdict());
        r = PhysicalCheck.run(parts(new Gpu(295.0, 120.0, 50.0, false, false, false), CASE, null, null, null, null));
        assertTrue(none(r, "GPU_LENGTH"), r.toString());
    }

    @Test
    void 모르는_치수는_통과가_아니라_주의다_P9() {
        Gpu unknown = new Gpu(null, null, null, false, false, true);
        List<CheckIssue> r = PhysicalCheck.run(parts(unknown, CASE, null, null, null, null));
        assertTrue(r.stream().allMatch(i -> i.check().equals("DATA_MISSING") && i.verdict() == Verdict.WARN), r.toString());
        assertEquals(java.util.Set.of("GPU_LENGTH", "GPU_HEIGHT", "GPU_THICKNESS"),
                r.stream().map(CheckIssue::about).collect(java.util.stream.Collectors.toSet()));
        assertEquals("그래픽카드 치수를 몰라 그래픽카드 길이를 확인하지 못했어요",
                r.stream().filter(i -> "GPU_LENGTH".equals(i.about())).findFirst().orElseThrow().message());
    }

    @Test
    void 모르는_치수가_있어도_아는_쪽_값은_남긴다() {
        Gpu g = new Gpu(280.0, null, 50.0, false, false, false);
        Case c = new Case(null, 160.0, 160.0, 7, "ATX", null, false);
        List<CheckIssue> r = PhysicalCheck.run(parts(g, c, null, null, null, null));
        CheckIssue len = r.stream().filter(i -> "GPU_LENGTH".equals(i.about())).findFirst().orElseThrow();
        assertEquals(280.0, len.actual());
        assertNull(len.limit());
        assertNull(len.over());
        assertEquals("케이스 치수를 몰라 그래픽카드 길이를 확인하지 못했어요", len.message());
        CheckIssue h = r.stream().filter(i -> "GPU_HEIGHT".equals(i.about())).findFirst().orElseThrow();
        assertNull(h.actual());
        assertEquals(160.0, h.limit());
    }

    @Test
    void 소수_치수로_여유가_정확히_5mm면_통과() {
        Cooler c1232 = new Cooler(false, 123.2, 120.0, null, false, false);
        Case c1282 = new Case(300.0, 128.2, 160.0, 7, "ATX", null, false);
        assertTrue(none(PhysicalCheck.run(parts(null, c1282, c1232, null, null, null)), "COOLER_HEIGHT"));
        Gpu g = new Gpu(295.3, 120.0, 50.0, false, false, false);
        Case c3003 = new Case(300.3, 165.0, 160.0, 7, "ATX", null, false);
        assertTrue(none(PhysicalCheck.run(parts(g, c3003, null, null, null, null)), "GPU_LENGTH"));
        Psu p = new Psu(150.1, false);
        Case c1551 = new Case(300.0, 165.0, 155.1, 7, "ATX", null, false);
        assertTrue(none(PhysicalCheck.run(parts(null, c1551, null, null, p, null)), "PSU_LENGTH"));
    }

    @Test
    void 구형_그래픽카드는_가장_긴_제품이_들어가면_통과_아니면_불가_대신_주의() {
        Case c = new Case(330.0, 170.0, 180.0, 7, "ATX", null, false);
        Gpu fits = new Gpu(320.0, 120.0, 50.0, true, true, true);
        assertTrue(none(PhysicalCheck.run(parts(fits, c, null, null, null, null)), "GPU_ASSUMED"));
        Gpu tight = new Gpu(328.0, 120.0, 50.0, true, true, true);
        assertEquals(Verdict.WARN, only(PhysicalCheck.run(parts(tight, c, null, null, null, null)), "GPU_ASSUMED").verdict());
        Gpu tooLong = new Gpu(340.0, 120.0, 50.0, true, true, true);
        List<CheckIssue> r = PhysicalCheck.run(parts(tooLong, c, null, null, null, null));
        CheckIssue a = only(r, "GPU_ASSUMED");
        assertEquals(Verdict.WARN, a.verdict());
        assertEquals("제품에 따라 안 들어갈 수 있어요. 그래픽카드 길이를 확인하세요", a.message());
        assertTrue(none(r, "GPU_LENGTH"));
    }

    @Test
    void 판매_칩셋인데_제품을_모르면_통과_대신_주의_P10() {
        Gpu assumed = new Gpu(280.0, 120.0, 50.0, true, false, true);
        assertEquals(Verdict.WARN, only(PhysicalCheck.run(parts(assumed, CASE, null, null, null, null)), "GPU_ASSUMED").verdict());
    }

    @Test
    void 걸리는_부품이_모두_가진_부품이면_검사하지_않는다() {
        Gpu ownedLong = new Gpu(338.0, 140.0, 50.0, false, false, true);
        Case ownedCase = new Case(300.0, 160.0, 160.0, 7, "ATX", null, true);
        List<CheckIssue> r = PhysicalCheck.run(parts(ownedLong, ownedCase, null, null, null, null));
        assertTrue(r.isEmpty(), r.toString());
    }

    @Test
    void 고르지_않은_부품이_낀_검사는_하지_않는다_P26() {
        List<CheckIssue> r = PhysicalCheck.run(parts(new Gpu(338.0, 140.0, 50.0, false, false, false), null, AIR, null, null, null));
        assertTrue(none(r, "GPU_LENGTH") && none(r, "COOLER_HEIGHT") && none(r, "COOLER_RAM"), r.toString());
    }

    @Test
    void 그래픽카드_두께는_슬롯_여유로_5mm_미만이면_주의() {
        // 직접 넣은 M-ATX 케이스는 4칸, 보드를 모르면 두 번째 칸 → (4 − 2 + 1) × 20.3 = 60.9mm
        Case custom = new Case(320.0, 165.0, 180.0, null, "M-ATX", null, false);
        Gpu thick = new Gpu(300.0, 120.0, 58.0, false, false, false);
        CheckIssue t = only(PhysicalCheck.run(parts(thick, custom, null, null, null, null)), "GPU_THICKNESS");
        assertEquals(Verdict.WARN, t.verdict());
        assertEquals(60.9, t.limit());
        Gpu slim = new Gpu(300.0, 120.0, 40.0, false, false, false);
        assertTrue(none(PhysicalCheck.run(parts(slim, custom, null, null, null, null)), "GPU_THICKNESS"));
    }

    @Test
    void 쿨러_폭은_보드를_모르면_80mm로_보고_M_ITX면_판정하지_못한다() {
        Gpu g = GPU_OK;
        // 80 − 150/2 − 5 = 0 → 주의
        Cooler wide = new Cooler(false, 150.0, 150.0, null, false, false);
        assertEquals(Verdict.WARN, only(PhysicalCheck.run(parts(g, null, wide, null, null, null)), "COOLER_GPU").verdict());
        // 80 − 130/2 − 5 = 10 → 통과
        Cooler narrow = new Cooler(false, 150.0, 130.0, null, false, false);
        assertTrue(none(PhysicalCheck.run(parts(g, null, narrow, null, null, null)), "COOLER_GPU"));
        Board itx = new Board("M-ITX", null, null, true);
        List<CheckIssue> r = PhysicalCheck.run(parts(g, null, narrow, null, null, itx));
        assertEquals("COOLER_GPU", only(r, "DATA_MISSING").about());
    }

    @Test
    void 공랭에_40mm_이상_램이면_주의_모르면_정해진_문구_수랭이면_안_본다() {
        Ram viper = new Ram(43.0, false); // 01 5-1: VIPER Elite 5 43mm
        CheckIssue w = only(PhysicalCheck.run(parts(null, null, AIR, viper, null, null)), "COOLER_RAM");
        assertEquals("쿨러와 램이 닿을 수 있으니 확인하세요", w.message());
        assertTrue(none(PhysicalCheck.run(parts(null, null, AIR, RAM_33, null, null)), "COOLER_RAM"));
        Ram readFromScreenshot = new Ram(null, true);
        CheckIssue m = only(PhysicalCheck.run(parts(null, null, AIR, readFromScreenshot, null, null)), "DATA_MISSING");
        assertEquals("램 높이를 몰라 쿨러에 닿는지 확인하지 못했어요", m.message());
        Cooler liquid = new Cooler(true, null, null, 240, false, false);
        assertTrue(none(PhysicalCheck.run(parts(null, null, liquid, viper, null, null)), "COOLER_RAM"));
    }

    @Test
    void 수랭은_윗면_자리가_확인된_케이스에만_들어간다() {
        Cooler r360 = new Cooler(true, null, null, 360, false, false);
        Case top240 = new Case(330.0, 165.0, 180.0, 7, "ATX", 240, false);
        Case airOnly = new Case(330.0, 165.0, 180.0, 7, "ATX", null, false);
        assertEquals(Verdict.FAIL, only(PhysicalCheck.run(parts(null, top240, r360, null, null, null)), "RADIATOR_MOUNT").verdict());
        assertEquals(Verdict.FAIL, only(PhysicalCheck.run(parts(null, airOnly, r360, null, null, null)), "RADIATOR_MOUNT").verdict());
        assertTrue(PhysicalCheck.run(parts(null, CASE, r360, null, null, null)).isEmpty());
        // 라디에이터 크기를 몰라도 윗면 자리가 확인 안 된 케이스면 불가
        Cooler unknownSize = new Cooler(true, null, null, null, false, false);
        List<CheckIssue> r = PhysicalCheck.run(parts(null, airOnly, unknownSize, null, null, null));
        assertEquals(Verdict.FAIL, only(r, "RADIATOR_MOUNT").verdict());
        assertEquals("RADIATOR", PhysicalCheck.stopAt(r));
        // 윗면 자리가 확인된 케이스인데 크기를 모르면 주의
        assertEquals("RADIATOR_MOUNT", only(PhysicalCheck.run(parts(null, CASE, unknownSize, null, null, null)), "DATA_MISSING").about());
        Cooler front = new Cooler(true, null, null, 360, true, false);
        assertEquals("앞면 장착은 아직 확인할 수 없어요", only(PhysicalCheck.run(parts(null, CASE, front, null, null, null)), "DATA_MISSING").message());
    }

    @Test
    void 쿨러_높이와_파워_길이가_넘으면_불가() {
        Cooler tall = new Cooler(false, 165.0, 120.0, null, false, false);
        assertEquals(Verdict.FAIL, only(PhysicalCheck.run(parts(null, CASE, tall, null, null, null)), "COOLER_HEIGHT").verdict());
        Psu longPsu = new Psu(170.0, false);
        CheckIssue p = only(PhysicalCheck.run(parts(null, CASE, null, null, longPsu, null)), "PSU_LENGTH");
        assertEquals(Verdict.FAIL, p.verdict());
        assertEquals(10.0, p.over());
    }

    @Test
    void 멈추는_곳은_불가_중_조립_순서가_가장_앞인_단계() {
        Gpu longGpu = new Gpu(338.0, 120.0, 50.0, false, false, false);
        Cooler r360 = new Cooler(true, null, null, 360, false, false);
        Case top240 = new Case(300.0, 165.0, 160.0, 7, "ATX", 240, false);
        List<CheckIssue> r = PhysicalCheck.run(parts(longGpu, top240, r360, null, null, null));
        assertEquals("RADIATOR", PhysicalCheck.stopAt(r)); // RADIATOR가 GPU보다 먼저
    }

    @Test
    void 조사와_mm_표기() {
        assertEquals("을", PhysicalCheck.objectParticle("케이스 윗면 장착"));
        assertEquals("를", PhysicalCheck.objectParticle("파워 길이"));
        assertEquals("2.3mm", PhysicalCheck.mm(2.3));
        assertEquals("38mm", PhysicalCheck.mm(38.0));
    }
}
