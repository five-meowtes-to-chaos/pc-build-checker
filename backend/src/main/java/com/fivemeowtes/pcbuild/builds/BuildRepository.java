package com.fivemeowtes.pcbuild.builds;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface BuildRepository extends JpaRepository<Build, Long> {

	Optional<Build> findByCode(String code);

	/** 두 곳에서 동시에 바꿔도 revision이 겹치지 않게 한 번에 하나씩 고친다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select b from Build b where b.code = :code")
	Optional<Build> findByCodeForUpdate(String code);

}
