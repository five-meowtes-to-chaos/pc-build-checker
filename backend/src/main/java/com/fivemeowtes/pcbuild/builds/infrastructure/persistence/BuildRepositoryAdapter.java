package com.fivemeowtes.pcbuild.builds.infrastructure.persistence;

import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;

@Repository
class BuildRepositoryAdapter implements BuildRepository {

	private final SpringDataBuildRepository builds;

	BuildRepositoryAdapter(SpringDataBuildRepository builds) {
		this.builds = builds;
	}

	@Override
	public Build save(Build build) {
		BuildJpaEntity entity = build.getId() == null ? new BuildJpaEntity() : builds.findById(build.getId()).orElseThrow();
		entity.apply(build);
		return builds.saveAndFlush(entity).toDomain();
	}

	@Override
	public Optional<Build> findById(long id) {
		return builds.findById(id).map(BuildJpaEntity::toDomain);
	}

	@Override
	public Optional<Build> findByCode(String code) {
		return builds.findByCode(code).map(BuildJpaEntity::toDomain);
	}

	@Override
	public Optional<Build> findByCodeForUpdate(String code) {
		return builds.findByCodeForUpdate(code).map(BuildJpaEntity::toDomain);
	}

}
