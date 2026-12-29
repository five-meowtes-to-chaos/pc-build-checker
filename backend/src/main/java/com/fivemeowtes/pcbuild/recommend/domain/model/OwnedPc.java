package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 가진 PC. 보내지 않은 부품도 쓰던 것으로 채워 둔다. 그래픽카드만은 내장 그래픽이라 없는 것이다 (API 초안 3-9). */
public final class OwnedPc {

	private static final Map<Kind, String> NAMES = Map.of(Kind.CPU, "CPU", Kind.BOARD, "메인보드", Kind.RAM, "램", Kind.STORAGE,
			"저장장치", Kind.PSU, "파워", Kind.COOLER, "쿨러");

	private final Set<Kind> sent = EnumSet.noneOf(Kind.class);

	private final List<OwnedItem> items = new ArrayList<>();

	private OwnedPc() {
	}

	public static OwnedPc of(List<OwnedItem> sent) {
		OwnedPc pc = new OwnedPc();
		sent.forEach(item -> pc.sent.add(item.kind()));
		OwnedItem cpu = sent.stream().filter(item -> item.kind() == Kind.CPU).findFirst().orElse(null);
		for (Kind kind : Kind.values()) {
			if (pc.sent.contains(kind)) sent.stream().filter(item -> item.kind() == kind).map(item -> infer(item, cpu)).forEach(pc.items::add);
			else if (kind != Kind.GPU) pc.items.add(infer(unasked(kind), cpu));
		}
		return pc;
	}

	/** 묻지 않은 부품. 케이스는 치수 없이 담을 수 없어서 모르는 부품으로 둔다 */
	private static OwnedItem unasked(Kind kind) {
		return kind == Kind.CASE ? new OwnedItem(kind, null, null, Map.of(), 1, false, false, true)
				: new OwnedItem(kind, null, "쓰던 " + NAMES.get(kind), Map.of(), 1, false, false, false);
	}

	/** 지금 같이 쓰는 부품이라, 보드 소켓은 CPU와 같고 램 종류는 CPU가 한 가지만 받으면 그것이다 (01 5-1) */
	private static OwnedItem infer(OwnedItem item, OwnedItem cpu) {
		if (cpu == null || item.partId() != null) return item;
		Map<String, Object> known = new HashMap<>();
		if (item.kind() == Kind.BOARD) known.put("socket", cpu.text("socket"));
		if (item.kind() == Kind.BOARD || item.kind() == Kind.RAM) known.put("ramType", onlyRamType(cpu));
		Map<String, Object> spec = new HashMap<>(item.spec());
		known.forEach((key, value) -> {
			if (value != null && spec.get(key) == null) spec.put(key, value);
		});
		return new OwnedItem(item.kind(), null, item.name(), spec, item.quantity(), item.assumed(), item.productAsked(), item.unknown());
	}

	private static String onlyRamType(OwnedItem cpu) {
		String types = cpu.text("ramTypes");
		return types == null || types.contains("/") ? null : types;
	}

	public List<OwnedItem> items() {
		return List.copyOf(items);
	}

	/** 사용자가 보냈나. 모른다고 답한 것도 보낸 것이다 */
	boolean isSent(Kind kind) {
		return sent.contains(kind);
	}

	/** 없으면 null. 저장장치가 여러 개면 첫 번째 */
	OwnedItem get(Kind kind) {
		return items.stream().filter(item -> item.kind() == kind).findFirst().orElse(null);
	}

}
