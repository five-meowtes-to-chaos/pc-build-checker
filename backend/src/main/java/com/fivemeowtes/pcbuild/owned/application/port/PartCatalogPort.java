package com.fivemeowtes.pcbuild.owned.application.port;

import java.util.List;

import com.fivemeowtes.pcbuild.owned.domain.model.KnownPart;

/** 가진 부품 읽기가 부품에 묻는 것: 맞출 목록. 구현은 infrastructure.adapter.PartCatalogAdapter. */
public interface PartCatalogPort {

	/** 판매 목록과 가진 부품용 목록의 CPU와 그래픽카드 */
	List<KnownPart> findCpusAndGpus();

}
