package com.fivemeowtes.pcbuild.builds.application.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fivemeowtes.pcbuild.builds.application.port.CheckPort;
import com.fivemeowtes.pcbuild.builds.application.port.PartPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.CheckView;
import com.fivemeowtes.pcbuild.builds.application.usecase.PurchaseUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.PurchaseView;
import com.fivemeowtes.pcbuild.builds.application.usecase.PurchaseView.Mall;
import com.fivemeowtes.pcbuild.builds.application.usecase.PurchaseView.Offer;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.LastCheck;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.builds.domain.model.PurchaseRoute;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.builds.domain.repository.PurchaseRepository;
import com.fivemeowtes.pcbuild.common.domain.DomainException;

@Service
@Transactional
class PurchaseService implements PurchaseUseCase {

	/** 구매가 잠긴 까닭({@link Build#purchaseClosedReason})마다 보여 줄 문구 */
	private static final Map<String, String> CLOSED_MESSAGES = Map.of("INCOMPLETE", BuildCommandService.INCOMPLETE_MESSAGE,
			"NOT_CHECKED", "간섭 확인을 먼저 해 주세요", "CHANGED", "부품이 바뀌었어요. 간섭 확인을 다시 해 주세요", "FAIL", "안 맞는 부품이 있어서 구매할 수 없어요",
			"SHARED", "공유된 견적은 구매할 수 없어요. 견적으로 돌아가서 ‘이 견적으로 시작하기’를 눌러 주세요");

	private final BuildRepository builds;

	private final PurchaseRepository purchases;

	private final PartPort parts;

	private final CheckPort checks;

	private final Clock clock;

	PurchaseService(BuildRepository builds, PurchaseRepository purchases, PartPort parts, CheckPort checks, Clock clock) {
		this.builds = builds;
		this.purchases = purchases;
		this.parts = parts;
		this.checks = checks;
		this.clock = clock;
	}

	@Override
	public PurchaseView purchase(String code, String routeName) {
		PurchaseRoute route = Arrays.stream(PurchaseRoute.values())
			.filter(value -> value.name().equals(routeName))
			.findFirst()
			.orElseThrow(() -> DomainException.badInput("route에 PARTS나 ASSEMBLY를 넣어 주세요"));
		Build build = builds.findByCodeForUpdate(code).orElseThrow(() -> DomainException.notFound("없는 견적이에요"));
		Optional<LastCheck> last = checks.findLast(build.getId());
		String reason = build.purchaseClosedReason(last);
		if (reason != null) {
			throw DomainException.conflict("PURCHASE_CLOSED", CLOSED_MESSAGES.get(reason));
		}
		long checkId = last.orElseThrow().id();
		Map<Long, ListedPart> found = parts.findParts(build.partIds());
		int total = build.totalFrom(found);
		purchases.save(build.getId(), checkId, route, total, LocalDateTime.now(clock));
		return new PurchaseView(route.name(), total, route.feeOf(total), route.feeBasis(),
				route == PurchaseRoute.PARTS ? malls(build, found) : null,
				route == PurchaseRoute.ASSEMBLY ? recordedCheck(build, checkId, found) : null);
	}

	/** 새로 사는 부품마다 파는 곳. 수수료율은 순서에 쓰지 않는다 (05 P4). */
	private List<Mall> malls(Build build, Map<Long, ListedPart> found) {
		List<BuildItem> bought = build.getItems().stream().filter(item -> item.priceFrom(found.get(item.partId())) != null).toList();
		Map<Long, Mall> malls = parts.findMalls(bought.stream().map(BuildItem::partId).distinct().toList());
		return bought.stream().map(item -> {
			Mall mall = malls.get(item.partId());
			if (found.get(item.partId()).price().soldOut()) {
				return new Mall(item.partId(), null, List.of());
			}
			return new Mall(item.partId(), mall.productUrl(), mall.offers()
				.stream()
				.map(offer -> new Offer(offer.mallName(), offer.amount() * item.quantity(), offer.shippingFee()))
				.toList());
		}).toList();
	}

	/** 다시 판정하지 않고, 사용자가 본 그 결과를 조립 업체에 넘긴다 (05 P3). */
	private CheckView recordedCheck(Build build, long checkId, Map<Long, ListedPart> found) {
		CheckPort.Judged recorded = checks.findRecorded(checkId);
		return new CheckView(build.getCode(), build.getRevision(), recorded.verdict(), recorded.stopAt(), recorded.issues(),
				BuildCommandService.dimensions(build, found));
	}

}
