package com.fivemeowtes.pcbuild.builds.application.service;

import java.util.Collection;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fivemeowtes.pcbuild.builds.application.port.CheckPort;
import com.fivemeowtes.pcbuild.builds.application.port.PartPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildQueryUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.application.usecase.OtherUse;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.common.domain.Kind;

@Service
@Transactional(readOnly = true)
class BuildQueryService implements BuildQueryUseCase {

	private final BuildRepository builds;

	private final BuildViewAssembler views;

	private final PartPort parts;

	private final CheckPort checks;

	BuildQueryService(BuildRepository builds, PartPort parts, CheckPort checks, BuildViewAssembler views) {
		this.builds = builds;
		this.parts = parts;
		this.checks = checks;
		this.views = views;
	}

	@Override
	public BuildView findBuild(String code) {
		return views.toView(find(code));
	}

	@Override
	public Map<Kind, Map<String, Object>> findDimensions(String code) {
		Build build = find(code);
		return BuildCommandService.dimensions(build, parts.findParts(build.partIds()));
	}

	@Override
	public BuildView.Performance findOtherUse(String code, OtherUse use) {
		return views.otherUseOf(find(code), use);
	}

	@Override
	public Map<Long, String> findVerdictsWith(String code, Collection<Long> partIds) {
		Build build = find(code);
		return checks.verdictsWith(build, parts.findParts(build.partIds()), parts.findParts(partIds).values());
	}

	private Build find(String code) {
		return builds.findByCode(code).orElseThrow(() -> DomainException.notFound("없는 견적이에요"));
	}

}
