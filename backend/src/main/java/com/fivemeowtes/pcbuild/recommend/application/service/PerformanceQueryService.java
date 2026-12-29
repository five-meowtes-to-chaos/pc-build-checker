package com.fivemeowtes.pcbuild.recommend.application.service;

import java.util.Map;

import org.springframework.stereotype.Service;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.application.port.PartPort;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceQueryUseCase;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceView;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.Performance;
import com.fivemeowtes.pcbuild.recommend.domain.model.Purpose;
import com.fivemeowtes.pcbuild.recommend.domain.model.RamUpgrade;
import com.fivemeowtes.pcbuild.recommend.domain.repository.FrameRepository;

@Service
class PerformanceQueryService implements PerformanceQueryUseCase {

	private final FrameRepository frames;

	private final PartPort parts;

	PerformanceQueryService(FrameRepository frames, PartPort parts) {
		this.frames = frames;
		this.parts = parts;
	}

	@Override
	public PerformanceView findPerformance(Map<String, Object> conditions, String chipset, String cpuName) {
		GameGoal goal = GameGoal.from(conditions);
		if (goal == null) return null;
		Performance p = Performance.judge(goal, chipset, cpuName, frames.findAll());
		return new PerformanceView(Purpose.GAME.name(), p.level() == null ? null : p.level().name(), p.target(), p.value(),
				p.target() == null ? null : "fps", p.gpuFps(), p.cpuFps(), p.bottleneck(), p.estimated(), p.settings(),
				p.measuredOn(), p.notice());
	}

	@Override
	public RamUpgradeView findRamUpgrade(Map<String, Object> conditions, CurrentRam ram) {
		GameGoal goal = GameGoal.from(conditions);
		if (goal == null) return null;
		RamUpgrade upgrade = RamUpgrade.find(goal, ram.gpuTier(), ram.totalGb(), ram.ramType(), ram.price(),
				parts.findSellable(Kind.RAM));
		return upgrade == null ? null : new RamUpgradeView(upgrade.totalGb(), upgrade.priceDiff());
	}

}
