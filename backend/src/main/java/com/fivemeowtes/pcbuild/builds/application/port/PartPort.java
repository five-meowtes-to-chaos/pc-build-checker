package com.fivemeowtes.pcbuild.builds.application.port;

import java.util.Collection;
import java.util.Map;

import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;

/** 견적이 부품에 묻는 것 */
public interface PartPort {

	/** 부품 번호로 찾는다. 없는 번호는 빠진다. */
	Map<Long, ListedPart> findParts(Collection<Long> partIds);

}
