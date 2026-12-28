package com.fivemeowtes.pcbuild.check;

import java.util.ArrayList;
import java.util.List;

import com.fivemeowtes.pcbuild.check.PhysicalParts.Board;
import com.fivemeowtes.pcbuild.check.PhysicalParts.Case;
import com.fivemeowtes.pcbuild.check.PhysicalParts.Cooler;
import com.fivemeowtes.pcbuild.check.PhysicalParts.Gpu;
import com.fivemeowtes.pcbuild.check.PhysicalParts.Psu;
import com.fivemeowtes.pcbuild.check.PhysicalParts.Ram;

/**
 * 물리 간섭 판정 (이슈 #31). 그래픽카드·쿨러·파워의 길이와 높이, 그래픽카드 두께, 쿨러↔그래픽카드, 쿨러↔램, 수랭 윗면 장착.
 * 규격 호환·전력·발열·부품 균형은 #30, 두 규칙을 합쳐 응답을 만드는 건 간섭 확인 API #42가 한다.
 *
 * <p>근거: 01 5-1 (v2.31 수랭, v2.33 쿨러↔램, v2.38 두께·쿨러 폭·구형 그래픽카드, v1.11 그래픽카드 높이),
 * 05 P9·P10·P23·P26, API 초안 v0.3 3-5 검사 이름 표.
 *
 * <p>판정 숫자는 이 파일의 상수에만 둔다 (API 초안 1절 "판정 기준 숫자는 코드 한 파일에"). 바꾸면 테스트도 같이 고친다.
 * 화면 문구 중 기획 문서에 정해진 것은 그대로 썼고, 정해지지 않은 것은 주석에 [제안]이라고 적었다.
 */
public final class PhysicalCheck {

    /** 여유가 이것보다 작으면 주의 (01 5-1 "여유 5mm 미만"). 차이는 0.1mm로 반올림해서 비교한다 (소수 오차로 5.0이 4.999…가 되지 않게). */
    static final double WARN_MARGIN_MM = 5.0;
    /** 그래픽카드 전원 케이블 자리 (16핀·8핀 같음, 01 0-2·5-1 v2.38). */
    static final double GPU_CABLE_MM = 35.0;
    /** 확장 슬롯 한 칸 (01 5-1 v2.38). */
    static final double SLOT_PITCH_MM = 20.3;
    /** 그래픽카드 뒤판 두께 [제안] (01 5-1 v2.38에서도 제안). */
    static final double GPU_BACKPLATE_MM = 5.0;
    /** 보드를 모를 때 그래픽카드 슬롯 위치 (01 5-1 v2.38). */
    static final int DEFAULT_X16_SLOT = 2;
    /** 보드를 모를 때 CPU에서 그래픽카드 슬롯까지 거리. 잰 보드 9개 중 가장 좁은 값 (01 5-1 v2.38). */
    static final double DEFAULT_CPU_TO_X16_MM = 80.0;
    /** 직접 넣은 케이스의 슬롯 수 (01 5-1 v2.38). M-ITX는 정해지지 않아 null. */
    static final int CUSTOM_SLOTS_ATX = 7;
    static final int CUSTOM_SLOTS_MATX = 4;
    /** 공랭 쿨러에 이 높이 이상 램이면 주의 (01 5-1 v2.33, PM이 정한 값). */
    static final double TALL_RAM_MM = 40.0;

    /** 3D 조립 순서 (API 3-1 `step`). stopAt은 불가 중 가장 앞 단계. */
    static final List<String> STEP_ORDER =
            List.of("BOARD", "CPU", "RAM", "RADIATOR", "COOLER", "GPU", "PSU", "SIDE_PANEL", "POWER_ON");

    private PhysicalCheck() {
    }

    /** 걸린 항목을 전부 돌려준다. 통과한 검사는 넣지 않는다. 고르지 않은 부품(null)이 낀 검사는 하지 않는다 (P26). */
    public static List<CheckIssue> run(PhysicalParts p) {
        List<CheckIssue> out = new ArrayList<>();
        gpuLength(p.gpu(), p.pcCase(), out);
        gpuHeight(p.gpu(), p.pcCase(), out);
        gpuThickness(p.gpu(), p.pcCase(), p.board(), out);
        radiatorMount(p.cooler(), p.pcCase(), out);
        coolerHeight(p.cooler(), p.pcCase(), out);
        coolerGpu(p.cooler(), p.gpu(), p.board(), out);
        coolerRam(p.cooler(), p.ram(), out);
        psuLength(p.psu(), p.pcCase(), out);
        return out;
    }

    /** 걸린 항목 중 가장 나쁜 판정. 없으면 PASS. */
    public static Verdict verdict(List<CheckIssue> issues) {
        Verdict v = Verdict.PASS;
        for (CheckIssue i : issues) {
            v = v.worse(i.verdict());
        }
        return v;
    }

    /** 3D가 멈출 단계: 불가 중 조립 순서가 가장 앞인 것. 불가가 없으면 null (API 3-5). */
    public static String stopAt(List<CheckIssue> issues) {
        return issues.stream()
                .filter(i -> i.verdict() == Verdict.FAIL)
                .map(CheckIssue::step)
                .min((a, b) -> Integer.compare(STEP_ORDER.indexOf(a), STEP_ORDER.indexOf(b)))
                .orElse(null);
    }

    // ---------- 그래픽카드 ----------

    static void gpuLength(Gpu gpu, Case c, List<CheckIssue> out) {
        if (gpu == null || c == null || (gpu.owned() && c.owned())) {
            return;
        }
        if (gpu.lengthMm() == null || c.gpuMaxMm() == null) {
            out.add(missing("GPU_LENGTH", "GPU", List.of("GPU", "CASE"),
                    gpu.lengthMm() == null ? "그래픽카드" : "케이스", "그래픽카드 길이",
                    gpu.lengthMm(), c.gpuMaxMm()));
            return;
        }
        double over = round1(gpu.lengthMm() - c.gpuMaxMm());
        if (gpu.assumed() && gpu.legacy()) {
            // 구형 그래픽카드를 두고 케이스만 바꿀 때: 가장 긴 제품도 여유 5mm 이상이면 통과, 아니면 불가 대신 주의 (01 5-1 v2.38)
            if (-over < WARN_MARGIN_MM) {
                out.add(issue("GPU_ASSUMED", Verdict.WARN, "GPU", List.of("GPU", "CASE"), gpu.lengthMm(), c.gpuMaxMm(),
                        "제품에 따라 안 들어갈 수 있어요. 그래픽카드 길이를 확인하세요")); // API 3-2 alternatives 문구
            }
            return;
        }
        if (over > 0) {
            out.add(issue("GPU_LENGTH", Verdict.FAIL, "GPU", List.of("GPU", "CASE"), gpu.lengthMm(), c.gpuMaxMm(),
                    "그래픽카드가 케이스보다 " + mm(over) + " 길어요")); // API 3-5 예시 문구
        } else if (-over < WARN_MARGIN_MM) {
            out.add(issue("GPU_LENGTH", Verdict.WARN, "GPU", List.of("GPU", "CASE"), gpu.lengthMm(), c.gpuMaxMm(),
                    "그래픽카드와 케이스 사이 여유가 " + mm(-over) + "뿐이에요")); // [제안]
        } else if (gpu.assumed()) {
            // 판매 칩셋인데 제품을 모름: 가장 긴 제품으로 판정하고 통과 대신 주의 (05 P10)
            out.add(issue("GPU_ASSUMED", Verdict.WARN, "GPU", List.of("GPU", "CASE"), gpu.lengthMm(), c.gpuMaxMm(),
                    "제품을 몰라 가장 긴 제품으로 확인했어요. 내 제품을 고르면 정확해요")); // [제안]
        }
    }

    static void gpuHeight(Gpu gpu, Case c, List<CheckIssue> out) {
        if (gpu == null || c == null || (gpu.owned() && c.owned())) {
            return;
        }
        if (gpu.heightMm() == null || c.coolerMaxMm() == null) {
            out.add(missing("GPU_HEIGHT", "SIDE_PANEL", List.of("GPU", "CASE"),
                    gpu.heightMm() == null ? "그래픽카드" : "케이스", "전원 케이블 자리",
                    gpu.heightMm() == null ? null : gpu.heightMm() + GPU_CABLE_MM, c.coolerMaxMm()));
            return;
        }
        // 그래픽카드 높이 + 케이블 35mm > 케이스 쿨러 최대 높이면 주의. 주의까지만 (01 5-1 v1.11)
        double need = gpu.heightMm() + GPU_CABLE_MM;
        double over = round1(need - c.coolerMaxMm());
        if (over > 0) {
            out.add(issue("GPU_HEIGHT", Verdict.WARN, "SIDE_PANEL", List.of("GPU", "CASE"), need, c.coolerMaxMm(),
                    "전원 케이블이 옆판에 눌릴 수 있어요. 케이블 자리까지 " + mm(over) + " 모자라요")); // API 3-5 예시 문구
        }
    }

    static void gpuThickness(Gpu gpu, Case c, Board board, List<CheckIssue> out) {
        if (gpu == null || c == null || (gpu.owned() && c.owned())) {
            return;
        }
        Integer slots = c.slotCount() != null ? c.slotCount() : customSlots(c.maxBoard());
        int pos = board != null && board.x16SlotPos() != null ? board.x16SlotPos() : DEFAULT_X16_SLOT;
        if (gpu.thickMm() == null || slots == null) {
            out.add(missing("GPU_THICKNESS", "GPU", List.of("GPU", "CASE"),
                    gpu.thickMm() == null ? "그래픽카드" : "케이스", "그래픽카드 아래쪽 여유",
                    gpu.thickMm(), slots == null ? null : round1((slots - pos + 1) * SLOT_PITCH_MM)));
            return;
        }
        // 남는 자리 = (슬롯 수 − 그래픽카드 슬롯 위치 + 1) × 20.3 − 두께. 5mm 미만이면 주의, 불가는 없음 (01 5-1 v2.38)
        double room = round1((slots - pos + 1) * SLOT_PITCH_MM - gpu.thickMm());
        if (room < WARN_MARGIN_MM) {
            double limit = (slots - pos + 1) * SLOT_PITCH_MM;
            out.add(issue("GPU_THICKNESS", Verdict.WARN, "GPU", List.of("GPU", "CASE"), gpu.thickMm(), round1(limit),
                    room < 0
                            ? "그래픽카드가 케이스 아래쪽 자리보다 " + mm(-room) + " 두꺼워요. 아래쪽 공간을 확인하세요" // [제안]
                            : "그래픽카드 아래쪽 여유가 " + mm(room) + "뿐이에요")); // [제안]
        }
    }

    // ---------- 쿨러 ----------

    static void radiatorMount(Cooler cooler, Case c, List<CheckIssue> out) {
        if (cooler == null || c == null || !cooler.liquid() || (cooler.owned() && c.owned())) {
            return;
        }
        List<String> kinds = List.of("COOLER", "CASE");
        if (cooler.frontMount()) {
            // 앞면 장착은 1차 범위 밖: 안내만 (01 5-1 v2.31)
            out.add(new CheckIssue("DATA_MISSING", "RADIATOR_MOUNT", Verdict.WARN, "RADIATOR", kinds,
                    null, null, null, null, "앞면 장착은 아직 확인할 수 없어요"));
            return;
        }
        if (c.radTopMaxMm() == null) {
            // 윗면에 들어가는 크기가 확인되지 않은 케이스는 라디에이터 크기와 상관없이 불가 (01 5-1 v2.31)
            out.add(new CheckIssue("RADIATOR_MOUNT", null, Verdict.FAIL, "RADIATOR", kinds,
                    cooler.radiatorMm() == null ? null : cooler.radiatorMm().doubleValue(), null, null, "mm",
                    "이 케이스는 윗면에 라디에이터를 달 수 있는지 확인되지 않았어요")); // [제안]
        } else if (cooler.radiatorMm() == null) {
            out.add(missing("RADIATOR_MOUNT", "RADIATOR", kinds, "라디에이터", "케이스 윗면 장착",
                    null, c.radTopMaxMm().doubleValue()));
        } else if (cooler.radiatorMm() > c.radTopMaxMm()) {
            out.add(new CheckIssue("RADIATOR_MOUNT", null, Verdict.FAIL, "RADIATOR", kinds,
                    cooler.radiatorMm().doubleValue(), c.radTopMaxMm().doubleValue(),
                    (double) (cooler.radiatorMm() - c.radTopMaxMm()), "mm",
                    "라디에이터(" + cooler.radiatorMm() + "mm)가 케이스 윗면 자리(" + c.radTopMaxMm() + "mm)보다 커요")); // [제안]
        }
    }

    static void coolerHeight(Cooler cooler, Case c, List<CheckIssue> out) {
        if (cooler == null || c == null || cooler.liquid() || (cooler.owned() && c.owned())) {
            return;
        }
        if (cooler.heightMm() == null || c.coolerMaxMm() == null) {
            out.add(missing("COOLER_HEIGHT", "SIDE_PANEL", List.of("COOLER", "CASE"),
                    cooler.heightMm() == null ? "쿨러" : "케이스", "쿨러 높이",
                    cooler.heightMm(), c.coolerMaxMm()));
            return;
        }
        double over = round1(cooler.heightMm() - c.coolerMaxMm());
        // step은 옆판을 닫을 때 걸리므로 SIDE_PANEL [제안]
        if (over > 0) {
            out.add(issue("COOLER_HEIGHT", Verdict.FAIL, "SIDE_PANEL", List.of("COOLER", "CASE"), cooler.heightMm(),
                    c.coolerMaxMm(), "쿨러가 케이스보다 " + mm(over) + " 높아요")); // [제안]
        } else if (-over < WARN_MARGIN_MM) {
            out.add(issue("COOLER_HEIGHT", Verdict.WARN, "SIDE_PANEL", List.of("COOLER", "CASE"), cooler.heightMm(),
                    c.coolerMaxMm(), "쿨러와 옆판 사이 여유가 " + mm(-over) + "뿐이에요")); // [제안]
        }
    }

    static void coolerGpu(Cooler cooler, Gpu gpu, Board board, List<CheckIssue> out) {
        if (cooler == null || gpu == null || cooler.liquid() || (cooler.owned() && gpu.owned())) {
            return;
        }
        List<String> kinds = List.of("COOLER", "GPU");
        if (board != null && "M-ITX".equals(board.formFactor()) && board.cpuToX16Mm() == null) {
            // M-ITX는 거리를 잰 보드가 없어 쿨러 폭만 주의 (01 5-1 v2.38, API 3-9)
            out.add(new CheckIssue("DATA_MISSING", "COOLER_GPU", Verdict.WARN, "GPU", kinds, null, null, null, null,
                    "M-ITX 보드는 쿨러와 그래픽카드 사이를 확인하지 못했어요")); // [제안]
            return;
        }
        if (cooler.widthMm() == null) {
            out.add(missing("COOLER_GPU", "GPU", kinds, "쿨러", "쿨러와 그래픽카드 사이", null, null));
            return;
        }
        double dist = board != null && board.cpuToX16Mm() != null ? board.cpuToX16Mm() : DEFAULT_CPU_TO_X16_MM;
        // 여유 = CPU에서 슬롯까지 거리 − 쿨러 폭 ÷ 2 − 뒤판 5mm. 5mm 미만이면 주의, 불가는 없음 (01 5-1 v2.38)
        double margin = round1(dist - cooler.widthMm() / 2 - GPU_BACKPLATE_MM);
        if (margin < WARN_MARGIN_MM) {
            out.add(issue("COOLER_GPU", Verdict.WARN, "GPU", kinds, round1(cooler.widthMm() / 2 + GPU_BACKPLATE_MM),
                    dist, margin < 0
                            ? "쿨러가 그래픽카드 자리에 " + mm(-margin) + " 걸칠 수 있어요" // [제안]
                            : "쿨러와 그래픽카드 사이 여유가 " + mm(margin) + "뿐이에요")); // [제안]
        }
    }

    static void coolerRam(Cooler cooler, Ram ram, List<CheckIssue> out) {
        if (cooler == null || ram == null || cooler.liquid() || (cooler.owned() && ram.owned())) {
            return; // 수랭이면 보지 않는다 (01 5-1 v2.33)
        }
        if (ram.heightMm() == null) {
            // 스크린샷으로 읽은 램은 높이를 모름 (01 5-1 v2.41, API 3-9)
            out.add(new CheckIssue("DATA_MISSING", "COOLER_RAM", Verdict.WARN, "COOLER", List.of("COOLER", "RAM"),
                    null, TALL_RAM_MM, null, "mm", "램 높이를 몰라 쿨러에 닿는지 확인하지 못했어요"));
        } else if (ram.heightMm() >= TALL_RAM_MM) {
            out.add(new CheckIssue("COOLER_RAM", null, Verdict.WARN, "COOLER", List.of("COOLER", "RAM"),
                    ram.heightMm(), TALL_RAM_MM, round1(ram.heightMm() - TALL_RAM_MM), "mm",
                    "쿨러와 램이 닿을 수 있으니 확인하세요")); // 01 5-1 v2.33 문구
        }
    }

    // ---------- 파워 ----------

    static void psuLength(Psu psu, Case c, List<CheckIssue> out) {
        if (psu == null || c == null || (psu.owned() && c.owned())) {
            return;
        }
        if (psu.lengthMm() == null || c.psuMaxMm() == null) {
            out.add(missing("PSU_LENGTH", "PSU", List.of("PSU", "CASE"),
                    psu.lengthMm() == null ? "파워" : "케이스", "파워 길이",
                    psu.lengthMm(), c.psuMaxMm()));
            return;
        }
        double over = round1(psu.lengthMm() - c.psuMaxMm());
        if (over > 0) {
            out.add(issue("PSU_LENGTH", Verdict.FAIL, "PSU", List.of("PSU", "CASE"), psu.lengthMm(), c.psuMaxMm(),
                    "파워가 케이스 자리보다 " + mm(over) + " 길어요")); // [제안]
        } else if (-over < WARN_MARGIN_MM) {
            out.add(issue("PSU_LENGTH", Verdict.WARN, "PSU", List.of("PSU", "CASE"), psu.lengthMm(), c.psuMaxMm(),
                    "파워 자리 여유가 " + mm(-over) + "뿐이에요")); // [제안]
        }
    }

    // ---------- 도우미 ----------

    static Integer customSlots(String maxBoard) {
        if ("ATX".equals(maxBoard)) {
            return CUSTOM_SLOTS_ATX;
        }
        if ("M-ATX".equals(maxBoard)) {
            return CUSTOM_SLOTS_MATX;
        }
        return null; // M-ITX 직접 입력 슬롯 수는 정해지지 않음 [?]
    }

    private static CheckIssue issue(String check, Verdict v, String step, List<String> kinds,
                                    double actual, double limit, String message) {
        return new CheckIssue(check, null, v, step, kinds, actual, limit, round1(actual - limit), "mm", message);
    }

    /** 값이 없어 검사를 못 함 → 통과가 아니라 주의 (05 P9, API 2절 DATA_MISSING). 아는 쪽 값은 남기고 over는 null. 문구는 3-3 예시 꼴 [제안]. */
    private static CheckIssue missing(String about, String step, List<String> kinds, String part, String what,
                                      Double actual, Double limit) {
        return new CheckIssue("DATA_MISSING", about, Verdict.WARN, step, kinds, actual, limit, null, "mm",
                part + " 치수를 몰라 " + what + objectParticle(what) + " 확인하지 못했어요");
    }

    /** 받침이 있으면 "을", 없으면 "를". */
    static String objectParticle(String word) {
        char last = word.charAt(word.length() - 1);
        if (last < 0xAC00 || last > 0xD7A3) {
            return "를";
        }
        return (last - 0xAC00) % 28 == 0 ? "를" : "을";
    }

    static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    /** 38.0 → "38mm", 2.3 → "2.3mm" */
    static String mm(double v) {
        double r = round1(v);
        return (r == Math.rint(r) ? String.valueOf((long) r) : String.valueOf(r)) + "mm";
    }
}
