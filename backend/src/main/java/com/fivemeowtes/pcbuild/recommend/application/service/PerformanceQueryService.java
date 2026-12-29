package com.fivemeowtes.pcbuild.recommend.application.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.application.port.CompatPort;
import com.fivemeowtes.pcbuild.recommend.application.port.PartPort;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceQueryUseCase;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceView;
import com.fivemeowtes.pcbuild.recommend.domain.model.Compatibility;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;
import com.fivemeowtes.pcbuild.recommend.domain.model.Performance;
import com.fivemeowtes.pcbuild.recommend.domain.model.Purpose;
import com.fivemeowtes.pcbuild.recommend.domain.model.RamUpgrade;
import com.fivemeowtes.pcbuild.recommend.domain.repository.FrameRepository;

@Service
class PerformanceQueryService implements PerformanceQueryUseCase {

	private final FrameRepository frames;

	private final PartPort parts;

	private final CompatPort compat;

	PerformanceQueryService(FrameRepository frames, PartPort parts, CompatPort compat) {
		this.frames = frames;
		this.parts = parts;
		this.compat = compat;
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
				ramsFitting(ram.coolerSpec()));
		return upgrade == null ? null : new RamUpgradeView(upgrade.totalGb(), upgrade.priceDiff());
	}

	/** 쿨러에 닿을 수 있는 높은 램은 뺀다. 램 종류는 지금 램과 같은 것만 보므로 다른 부품과는 새로 걸릴 것이 없다 */
	private List<Item> ramsFitting(Map<String, Object> coolerSpec) {
		List<Item> rams = parts.findSellable(Kind.RAM);
		if (coolerSpec == null) return rams;
		Item cooler = new Item(0, Kind.COOLER, "쿨러", 0, coolerSpec);
		List<Item> all = new ArrayList<>(rams);
		all.add(cooler);
		Compatibility compatibility = compat.prepare(all);
		return rams.stream().filter(ram -> compatibility.passes(List.of(cooler, ram), false)).toList();
	}

}
