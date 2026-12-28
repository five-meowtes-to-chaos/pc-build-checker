package com.fivemeowtes.pcbuild.builds.infrastructure.persistence;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface SpringDataBuildRepository extends JpaRepository<BuildJpaEntity, Long> {

	Optional<BuildJpaEntity> findByCode(String code);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select b from BuildJpaEntity b where b.code = :code")
	Optional<BuildJpaEntity> findByCodeForUpdate(String code);

}
