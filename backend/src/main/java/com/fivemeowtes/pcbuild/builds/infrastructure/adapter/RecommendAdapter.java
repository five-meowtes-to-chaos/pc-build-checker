package com.fivemeowtes.pcbuild.builds.infrastructure.adapter;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.builds.application.port.RecommendPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Performance;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.RamUpgrade;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceQueryUseCase;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceQueryUseCase.CurrentRam;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceQueryUseCase.RamUpgradeView;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceView;

/** 추천 컨텍스트의 말을 견적의 말로 바꾼다. */
@Component
class RecommendAdapter implements RecommendPort {

	private final PerformanceQueryUseCase performances;

	RecommendAdapter(PerformanceQueryUseCase performances) {
		this.performances = performances;
	}

	@Override
	public Performance findPerformance(Map<String, Object> conditions, ListedPart gpu, ListedPart cpu) {
		PerformanceView p = performances.findPerformance(conditions, gpu == null ? null : (String) gpu.spec().get("chipset"),
				cpu == null ? null : cpu.name());
		return p == null ? null
				: new Performance(p.purpose(), p.level(), p.target(), p.value(), p.unit(), p.gpuFps(), p.cpuFps(),
						p.bottleneck(), p.estimated(), p.settings(), p.measuredOn(), p.notice());
	}

	@Override
	public RamUpgrade findRamUpgrade(Map<String, Object> conditions, ListedPart gpu, ListedPart ram, ListedPart cooler) {
		Number totalGb = (Number) ram.spec().get("totalGb");
		RamUpgradeView upgrade = performances.findRamUpgrade(conditions, new CurrentRam((String) gpu.spec().get("tier"),
				totalGb == null ? null : totalGb.intValue(), (String) ram.spec().get("ramType"), ram.price().amount(),
				cooler == null ? null : cooler.spec()));
		return upgrade == null ? null : new RamUpgrade(upgrade.totalGb(), upgrade.priceDiff());
	}

}
