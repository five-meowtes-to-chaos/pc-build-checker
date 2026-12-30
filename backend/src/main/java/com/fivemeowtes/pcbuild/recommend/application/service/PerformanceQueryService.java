package com.fivemeowtes.pcbuild.recommend.application.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.recommend.application.command.RecommendCommand.Game;
import com.fivemeowtes.pcbuild.recommend.application.command.RecommendCommand.LocalAi;
import com.fivemeowtes.pcbuild.recommend.application.command.RecommendCommand.Video;
import com.fivemeowtes.pcbuild.recommend.application.port.CompatPort;
import com.fivemeowtes.pcbuild.recommend.application.port.PartPort;
import com.fivemeowtes.pcbuild.recommend.application.usecase.OtherUse;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceQueryUseCase;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceView;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceView.Fix;
import com.fivemeowtes.pcbuild.recommend.application.usecase.PerformanceView.Requirement;
import com.fivemeowtes.pcbuild.recommend.domain.model.AiGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.AiPerformance;
import com.fivemeowtes.pcbuild.recommend.domain.model.AiPerformance.Card;
import com.fivemeowtes.pcbuild.recommend.domain.model.Compatibility;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.GameGroup;
import com.fivemeowtes.pcbuild.recommend.domain.model.Goal;
import com.fivemeowtes.pcbuild.recommend.domain.model.GpuFix;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;
import com.fivemeowtes.pcbuild.recommend.domain.model.Level;
import com.fivemeowtes.pcbuild.recommend.domain.model.Performance;
import com.fivemeowtes.pcbuild.recommend.domain.model.Purpose;
import com.fivemeowtes.pcbuild.recommend.domain.model.RamUpgrade;
import com.fivemeowtes.pcbuild.recommend.domain.model.VideoGoal;
import com.fivemeowtes.pcbuild.recommend.domain.model.VideoPerformance;
import com.fivemeowtes.pcbuild.recommend.domain.model.WorkGoal;
import com.fivemeowtes.pcbuild.recommend.domain.repository.FrameRepository;

@Service
class PerformanceQueryService implements PerformanceQueryUseCase {

	private static final String PICK_PARTS = "그래픽카드와 CPU를 고르면 예상 성능을 볼 수 있어요";

	private static final String LIGHT = "가벼운 게임은 입문 등급 그래픽카드면 충분해요";

	private final FrameRepository frames;

	private final PartPort parts;

	private final CompatPort compat;

	PerformanceQueryService(FrameRepository frames, PartPort parts, CompatPort compat) {
		this.frames = frames;
		this.parts = parts;
		this.compat = compat;
	}

	@Override
	public PerformanceView findPerformance(Map<String, Object> conditions, CurrentParts now) {
		GameGoal goal = GameGoal.from(conditions);
		return goal == null ? workPerformance(WorkGoal.from(conditions), now, parts.findSellable(Kind.GPU)) : gamePerformance(goal, now);
	}

	@Override
	public PerformanceView findOtherUse(OtherUse use, CurrentParts now) {
		Goal goal = GoalReader.read(GoalReader.purpose(use.purpose()),
				new Game(use.gameGroup(), use.resolution(), use.targetFps(), use.rayTracing()), new Video(use.resolution(), use.work()),
				new LocalAi(true, use.task()));
		// 가벼운 게임은 부품을 고르지 않아도 답이 같다
		if (goal instanceof GameGoal game && game.group() == GameGroup.LIGHT) return unjudged(goal, LIGHT);
		if (now == null) return unjudged(goal, PICK_PARTS);
		return switch (goal) {
			case GameGoal game -> gamePerformance(game, now);
			// 파는 카드를 넘기지 않으면 바꿀 부품을 찾지 않는다
			case WorkGoal work -> workPerformance(work, now, List.of());
		};
	}

	private static PerformanceView unjudged(Goal goal, String notice) {
		return new PerformanceView(goal.purpose().name(), null, null, null, null, null, null, null, false, null, null, notice,
				goal instanceof VideoGoal ? List.of() : null, null);
	}

	private PerformanceView gamePerformance(GameGoal goal, CurrentParts now) {
		Performance p = Performance.judge(goal, now.chipset(), now.cpuName(), frames.findAll());
		return new PerformanceView(Purpose.GAME.name(), p.level() == null ? null : p.level().name(), p.target(), p.value(),
				p.target() == null ? null : "fps", p.gpuFps(), p.cpuFps(), p.bottleneck(), p.estimated(), p.settings(),
				p.measuredOn(), p.notice(), null, null);
	}

	private static PerformanceView workPerformance(WorkGoal goal, CurrentParts now, List<Item> gpus) {
		if (goal == null) return null;
		List<Card> selling = Card.of(gpus);
		return switch (goal) {
			case VideoGoal video -> {
				VideoPerformance p = VideoPerformance.judge(video.resolution(), video.work(), now.ramGb(), now.vramGb(), now.cpuName(),
						now.chipset(), selling);
				List<Requirement> requirements = p.requirements()
					.stream()
					.map(r -> new Requirement(r.name(), r.needed(), r.actual(), r.unit(), r.ok()))
					.toList();
				yield view(goal, p.level(), null, null, null, p.notice(), requirements, toFix(p.fix(), now.gpuPrice(), gpus));
			}
			case AiGoal ai -> {
				AiPerformance p = AiPerformance.judge(ai.task(), true, now.vramGb(), now.ramGb(), selling);
				yield view(goal, p.level(), p.target(), p.value(), "GB", p.notice(), null, toFix(p.fix(), now.gpuPrice(), gpus));
			}
		};
	}

	private static PerformanceView view(WorkGoal goal, Level level, Integer target, Integer value, String unit, String notice,
			List<Requirement> requirements, Fix fix) {
		return new PerformanceView(goal.purpose().name(), level == null ? null : level.name(), target, value, unit, null, null, null, false,
				null, null, notice, requirements, fix);
	}

	/** 권하는 칩셋은 파는 것에서 골라서 가격이 늘 있다 */
	private static Fix toFix(GpuFix fix, int gpuPrice, List<Item> gpus) {
		return fix == null ? null
				: new Fix(fix.message(), gpus.stream()
					.filter(gpu -> fix.chipsets().contains(gpu.text("chipset")))
					.mapToInt(Item::price)
					.min()
					.orElseThrow() - gpuPrice);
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
		Compatibility compatibility = compat.prepare(Purpose.GAME, all);
		return rams.stream().filter(ram -> compatibility.passes(List.of(cooler, ram), false)).toList();
	}

}
