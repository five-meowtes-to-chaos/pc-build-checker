package com.fivemeowtes.pcbuild.builds.application.port;

import java.util.Optional;

import com.fivemeowtes.pcbuild.builds.domain.model.LastCheck;

/** 견적이 간섭 확인에 묻는 것 */
public interface CheckPort {

	Optional<LastCheck> findLast(long buildId);

}
