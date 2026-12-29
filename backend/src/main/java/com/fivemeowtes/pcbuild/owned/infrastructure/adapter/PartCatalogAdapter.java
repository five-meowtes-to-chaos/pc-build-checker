package com.fivemeowtes.pcbuild.owned.infrastructure.adapter;

import java.util.List;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.owned.application.port.PartCatalogPort;
import com.fivemeowtes.pcbuild.owned.domain.model.KnownPart;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartQueryUseCase;
import com.fivemeowtes.pcbuild.parts.application.usecase.PartView;

/** 부품 컨텍스트의 말을 가진 부품 읽기의 말로 바꾼다. */
@Component
class PartCatalogAdapter implements PartCatalogPort {

	private final PartQueryUseCase parts;

	PartCatalogAdapter(PartQueryUseCase parts) {
		this.parts = parts;
	}

	@Override
	public List<KnownPart> findCpusAndGpus() {
		return Stream.of(Kind.CPU, Kind.GPU)
			.flatMap(kind -> parts.findParts(kind, null, true).stream())
			.map(PartCatalogAdapter::toKnown)
			.toList();
	}

	private static KnownPart toKnown(PartView part) {
		Object length = part.spec().get("lengthMm");
		return new KnownPart(part.partId(), part.kind(), part.name(), part.sellable(), text(part.spec().get("socket")),
				text(part.spec().get("chipset")), length instanceof Number number ? number.doubleValue() : null);
	}

	private static String text(Object value) {
		return value == null ? null : value.toString();
	}

}
