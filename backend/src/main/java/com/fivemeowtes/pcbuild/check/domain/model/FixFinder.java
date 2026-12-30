package com.fivemeowtes.pcbuild.check.domain.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 걸린 검사마다 부품 하나만 바꾸거나 SSD를 하나 더해 풀 수 있는 후보를 찾는다. */
public final class FixFinder {

	private static final Comparator<Fix> BEST_FIRST = Comparator.comparing(Fix::verdictAfter)
		.thenComparing(Fix::priceDiff);

	private FixFinder() {
	}

	/**
	 * 통과가 되는 것을 먼저, 그 안에서 싼 순서로 준다. 부품 종류마다 가장 싼 것만 남기고, 판정이 더 나쁜 것은 더 쌀 때만 함께 준다.
	 *
	 * @param candidates 오늘 살 수 있는 부품. 품절은 빼고 넘긴다
	 * @param rules 견적 전체를 다시 볼 판정 규칙
	 */
	public static List<Fix> find(PcBuild build, CheckResult issue, List<Part> candidates,
			Function<PcBuild, List<CheckResult>> rules) {
		Set<CheckName> failedBefore = failed(rules.apply(build));
		List<Fix> fixes = new ArrayList<>();
		for (Part candidate : candidates) {
			List<Part> now = build.all(candidate.kind());
			if (!issue.kinds().contains(candidate.kind()) || now.isEmpty() || !isSameUse(now.getFirst(), candidate))
				continue;
			int paid = now.stream().filter(part -> !part.owned()).mapToInt(Part::price).sum();
			addIfSolved(fixes, candidate, candidate.price() - paid, false, issue, failedBefore,
					rules.apply(build.with(candidate)));
			if (candidate.kind() == Kind.STORAGE && now.size() < m2Slots(build)) {
				addIfSolved(fixes, candidate, candidate.price(), true, issue, failedBefore,
						rules.apply(build.plus(candidate)));
			}
		}
		fixes.sort(BEST_FIRST);
		List<Fix> best = new ArrayList<>();
		for (Fix fix : fixes) {
			boolean isCheapest = best.stream()
				.noneMatch(other -> other.kind() == fix.kind() && other.priceDiff() <= fix.priceDiff());
			if (isCheapest) best.add(fix);
		}
		return best;
	}

	/** 모르면 0. 꽂을 자리를 모르는데 하나 더 사라고 하지 않는다 */
	private static int m2Slots(PcBuild build) {
		Spec.Board board = build.spec(Kind.BOARD, Spec.Board.class);
		return board == null || board.m2Slots() == null ? 0 : board.m2Slots();
	}

	/** 견적의 성능과 용량을 떨어뜨려 푸는 부품은 권하지 않는다 */
	private static boolean isSameUse(Part now, Part candidate) {
		return switch (candidate.spec()) {
			case Spec.Cpu cpu -> false;
			case Spec.Gpu gpu -> !now.owned() && now.spec() instanceof Spec.Gpu current
					&& gpu.chipset().equals(current.chipset());
			case Spec.Ram ram -> !(now.spec() instanceof Spec.Ram current) || current.totalGb() == null
					|| ram.totalGb() >= current.totalGb();
			default -> true;
		};
	}

	/** 그 검사가 통과로 바뀌고, 없던 불가가 생기지 않을 때만 넣는다 */
	private static void addIfSolved(List<Fix> fixes, Part candidate, int priceDiff, boolean isAdded, CheckResult issue,
			Set<CheckName> failedBefore, List<CheckResult> after) {
		boolean isSolved = after.stream()
			.anyMatch(result -> result.check() == issue.check() && result.verdict() == Verdict.PASS);
		if (!isSolved || !failedBefore.containsAll(failed(after))) return;
		fixes.add(new Fix(candidate.kind(), candidate.id(), candidate.name(), priceDiff, worst(after), isAdded));
	}

	private static Set<CheckName> failed(List<CheckResult> results) {
		Set<CheckName> names = EnumSet.noneOf(CheckName.class);
		results.stream().filter(result -> result.verdict() == Verdict.FAIL).map(CheckResult::check).forEach(names::add);
		return names;
	}

	private static Verdict worst(List<CheckResult> results) {
		return results.stream().map(CheckResult::verdict).max(Comparator.naturalOrder()).orElse(Verdict.PASS);
	}

}
