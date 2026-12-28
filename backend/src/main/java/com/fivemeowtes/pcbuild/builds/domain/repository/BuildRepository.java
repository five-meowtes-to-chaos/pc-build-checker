package com.fivemeowtes.pcbuild.builds.domain.repository;

import java.util.Optional;

import com.fivemeowtes.pcbuild.builds.domain.model.Build;

public interface BuildRepository {

	/** 저장한 뒤의 견적(번호가 붙은 것)을 돌려준다. */
	Build save(Build build);

	Optional<Build> findById(long id);

	Optional<Build> findByCode(String code);

	/** 두 곳에서 동시에 바꿔도 revision이 겹치지 않게 한 번에 하나씩 고친다. */
	Optional<Build> findByCodeForUpdate(String code);

}
