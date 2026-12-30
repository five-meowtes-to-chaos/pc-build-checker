package com.fivemeowtes.pcbuild.check.domain.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/**
 * 판정할 견적. 아직 고르지 않은 부품은 parts에 없다. SSD만 여러 개일 수 있고, 같은 것 두 개면 두 번 넣는다.
 *
 * @param purpose 직접 고른 견적이면 null
 */
public record PcBuild(Purpose purpose, Map<Kind, List<Part>> parts) {

	public static PcBuild of(Purpose purpose, List<Part> parts) {
		Map<Kind, List<Part>> map = new EnumMap<>(Kind.class);
		parts.forEach(part -> map.computeIfAbsent(part.kind(), kind -> new ArrayList<>()).add(part));
		return new PcBuild(purpose, map);
	}

	/** 그 종류의 부품을 이것 하나로 바꾼 견적 */
	public PcBuild with(Part part) {
		return with(part.kind(), List.of(part));
	}

	/** 쓰던 것을 두고 하나 더한 견적 */
	public PcBuild plus(Part part) {
		List<Part> more = new ArrayList<>(all(part.kind()));
		more.add(part);
		return with(part.kind(), more);
	}

	private PcBuild with(Kind kind, List<Part> changed) {
		Map<Kind, List<Part>> map = new EnumMap<>(Kind.class);
		map.putAll(parts);
		map.put(kind, changed);
		return new PcBuild(purpose, map);
	}

	/** 고르지 않았으면 빈 목록 */
	public List<Part> all(Kind kind) {
		return parts.getOrDefault(kind, List.of());
	}

	/** 고르지 않았거나 "모름"이면 null */
	public <S extends Spec> S spec(Kind kind, Class<S> type) {
		List<Part> all = all(kind);
		return all.isEmpty() ? null : type.cast(all.getFirst().spec());
	}

}
