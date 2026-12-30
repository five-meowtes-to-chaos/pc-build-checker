package com.fivemeowtes.pcbuild.builds.infrastructure.adapter;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.fivemeowtes.pcbuild.builds.application.port.RecommendPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Fix;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Performance;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.RamUpgrade;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView.Requirement;
import com.fivemeowtes.pcbuild.builds.application.usecase.OtherUse;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceQueryUseCase;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceQueryUseCase.CurrentParts;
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
	public Performance findPerformance(Map<String, Object> conditions, Picked picked) {
		return toPerformance(performances.findPerformance(conditions, toCurrent(picked)));
	}

	@Override
	public Performance findOtherUse(OtherUse use, Picked picked) {
		return toPerformance(performances.findOtherUse(new com.fivemeowtes.pcbuild.recommend.application.usecase.OtherUse(use.purpose(),
				use.gameGroup(), use.resolution(), use.targetFps(), Boolean.TRUE.equals(use.rayTracing()), use.work(), use.task()),
				picked == null ? null : toCurrent(picked)));
	}

	private static CurrentParts toCurrent(Picked picked) {
		Map<String, Object> gpu = picked.gpu() == null ? Map.of() : picked.gpu().spec();
		return new CurrentParts((String) gpu.get("chipset"), gpu.get("vramGb") instanceof Number gb ? (Integer) gb.intValue() : null,
				picked.gpuPrice(), picked.cpuName(), picked.ramGb());
	}

	private static Performance toPerformance(PerformanceView p) {
		return p == null ? null
				: new Performance(p.purpose(), p.level(), p.target(), p.value(), p.unit(), p.gpuFps(), p.cpuFps(),
						p.bottleneck(), p.estimated(), p.settings(), p.measuredOn(), p.notice(),
						p.requirements() == null ? null
								: p.requirements()
									.stream()
									.map(r -> new Requirement(r.name(), r.needed(), r.actual(), r.unit(), r.ok()))
									.toList(),
						p.fix() == null ? null : new Fix(p.fix().message(), p.fix().priceDiff()));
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
