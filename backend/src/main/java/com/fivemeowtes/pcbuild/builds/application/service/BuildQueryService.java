package com.fivemeowtes.pcbuild.builds.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fivemeowtes.pcbuild.builds.application.usecase.BuildQueryUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.common.domain.DomainException;

@Service
@Transactional(readOnly = true)
class BuildQueryService implements BuildQueryUseCase {

	private final BuildRepository builds;

	private final BuildViewAssembler views;

	BuildQueryService(BuildRepository builds, BuildViewAssembler views) {
		this.builds = builds;
		this.views = views;
	}

	@Override
	public BuildView findBuild(String code) {
		return views.toView(builds.findByCode(code).orElseThrow(() -> DomainException.notFound("없는 견적이에요")));
	}

}
