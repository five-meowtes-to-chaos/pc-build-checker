package com.fivemeowtes.pcbuild.builds.application.service;

import static com.fivemeowtes.pcbuild.common.domain.DomainException.badInput;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fivemeowtes.pcbuild.builds.application.command.ReplaceItemsCommand;
import com.fivemeowtes.pcbuild.builds.application.port.CheckPort;
import com.fivemeowtes.pcbuild.builds.application.port.PartPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildCommandUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.application.usecase.CheckView;
import com.fivemeowtes.pcbuild.builds.application.usecase.RecommendedBuilds;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.ItemRules;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.builds.domain.model.Upgrade;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.common.domain.Kind;

@Service
@Transactional
class BuildCommandService implements BuildCommandUseCase {

	static final String INCOMPLETE_MESSAGE = "부품 8종을 모두 골라 주세요";

	private static final String CODE_LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

	/** 3D로 보내는 치수 (API 초안 3-5) */
	private static final Map<Kind, List<String>> DIMENSIONS = Map.of(
			Kind.GPU, List.of("lengthMm", "thickMm", "heightMm", "shape", "color"),
			Kind.CASE, List.of("widthMm", "heightMm", "depthMm", "gpuMaxMm", "coolerMaxMm", "psuMaxMm", "shape", "frontType",
					"color"),
			Kind.COOLER, List.of("widthMm", "depthMm", "heightMm", "radFans", "shape", "color"),
			Kind.RAM, List.of("heightMm", "shape", "color"),
			Kind.PSU, List.of("lengthMm"),
			Kind.BOARD, List.of("formFactor", "ramSlots", "shape", "color"));

	private final SecureRandom random = new SecureRandom();

	private final BuildRepository builds;

	private final PartPort parts;

	private final CheckPort checks;

	private final BuildViewAssembler views;

	private final Clock clock;

	BuildCommandService(BuildRepository builds, PartPort parts, CheckPort checks, BuildViewAssembler views, Clock clock) {
		this.builds = builds;
		this.parts = parts;
		this.checks = checks;
		this.views = views;
		this.clock = clock;
	}

	@Override
	public BuildView create() {
		return views.toView(builds.save(Build.manual(newCode(), LocalDateTime.now(clock))));
	}

	@Override
	public List<String> createRecommended(RecommendedBuilds recommended) {
		List<List<Build>> sides = recommended.sides()
			.stream()
			.map(side -> side.stream().map(choice -> builds.save(toBuild(recommended, choice))).toList())
			.toList();
		for (int i = 0; i < sides.size(); i++) {
			List<Build> side = sides.get(i);
			if (side.size() == 2) {
				side.getFirst().linkSibling(side.getLast());
				side.getLast().linkSibling(side.getFirst());
			}
			if (sides.size() == 2) {
				linkOtherBrand(side, sides.get(1 - i));
			}
		}
		// 서로의 번호는 저장해야 생기므로 이은 뒤에 한 번 더 저장한다
		sides.stream().flatMap(List::stream).forEach(builds::save);
		return sides.getFirst().stream().map(Build::getCode).toList();
	}

	/** 같은 안끼리 잇는다. 다른 브랜드에 같은 안이 없으면 먼저 보여 줄 견적에 잇는다 */
	private static void linkOtherBrand(List<Build> side, List<Build> others) {
		for (Build build : side) {
			build.linkOtherBrand(others.stream()
				.filter(other -> other.getVariant().equals(build.getVariant()))
				.findFirst()
				.orElse(others.getFirst()));
		}
	}

	private Build toBuild(RecommendedBuilds recommended, RecommendedBuilds.Choice choice) {
		Map<Long, ListedPart> found = parts.findParts(choice.partIds());
		List<BuildItem> items = new ArrayList<>(choice.partIds()
			.stream()
			.map(found::get)
			.map(part -> BuildItem.listed(part.kind(), part, 1, false, false))
			.toList());
		if (choice.upgrade() != null) {
			items.addAll(keptItems(choice.upgrade().kept()));
		}
		return Build.recommended(newCode(), choice.variant(), recommended.conditions(), toUpgrade(choice.upgrade()),
				recommended.budget(), items, LocalDateTime.now(clock));
	}

	/** 쓰던 부품도 직접 고를 때와 같은 규칙으로 확인하고 담는다. */
	private List<BuildItem> keptItems(List<RecommendedBuilds.Kept> kept) {
		Map<Long, ListedPart> found = parts.findParts(kept.stream().map(RecommendedBuilds.Kept::partId).filter(Objects::nonNull).toList());
		return kept.stream()
			.map(item -> toItem(item.kind(), new ReplaceItemsCommand.Item(item.partId(), item.quantity(), true, item.assumed(),
					item.unknown(), item.customName(), item.customSpec()), found))
			.toList();
	}

	private static Upgrade toUpgrade(RecommendedBuilds.Upgrade upgrade) {
		return upgrade == null ? null : new Upgrade(upgrade.replaced()
			.stream()
			.map(part -> new Upgrade.Replaced(part.kind(), part.ownedName(), part.reason(), part.message(), part.partId(),
					part.alternatives().stream().map(other -> new Upgrade.Alternative(other.partId(), other.message())).toList()))
			.toList(), upgrade.uncertain());
	}

	@Override
	public BuildView replaceItems(ReplaceItemsCommand command) {
		Build build = findForUpdate(command.code());
		build.checkEditable();
		build.replaceItems(command.kind(), toItems(command), LocalDateTime.now(clock));
		return views.toView(builds.save(build));
	}

	/** 옮기는 동안 부품과 확인 기록이 바뀌지 않게 견적을 잠근다. 이미 공유된 견적이면 그 주소를 그대로 준다. */
	@Override
	public String share(String code) {
		Build build = findForUpdate(code);
		if (build.isReadOnly()) {
			return code;
		}
		Build shared = builds.save(build.share(newCode(), parts.findParts(build.partIds()), LocalDateTime.now(clock)));
		checks.copyLast(build.getId(), shared.getId());
		return shared.getCode();
	}

	@Override
	public BuildView copy(String code) {
		return views.toView(builds.save(findForUpdate(code).startFrom(newCode(), LocalDateTime.now(clock))));
	}

	/** 판정하는 동안 부품이 바뀌지 않게 견적을 잠근다. */
	@Override
	public CheckView check(String code) {
		Build build = findForUpdate(code);
		// 받은 사람이 눌러 공유할 때의 결과가 바뀌지 않게 한다 (API 초안 3-5)
		build.checkEditable();
		if (!build.missingKinds().isEmpty()) {
			throw DomainException.conflict("INCOMPLETE", INCOMPLETE_MESSAGE);
		}
		Map<Long, ListedPart> found = parts.findParts(build.partIds());
		CheckPort.Judged judged = checks.judge(build, found);
		// 모두 쓰던 부품이면 맞춰 볼 것이 없어서 통과다
		String verdict = Objects.requireNonNullElse(judged.verdict(), "PASS");
		checks.record(build, verdict, judged.issues(), LocalDateTime.now(clock));
		return new CheckView(build.getCode(), build.getRevision(), verdict, judged.stopAt(), judged.issues(),
				dimensions(build, found));
	}

	private Build findForUpdate(String code) {
		return builds.findByCodeForUpdate(code).orElseThrow(() -> DomainException.notFound("없는 견적이에요"));
	}

	static Map<Kind, Map<String, Object>> dimensions(Build build, Map<Long, ListedPart> found) {
		Map<Kind, Map<String, Object>> all = new EnumMap<>(Kind.class);
		for (BuildItem item : build.getItems()) {
			if (!DIMENSIONS.containsKey(item.kind())) {
				continue;
			}
			ListedPart part = found.get(item.partId());
			Map<String, Object> spec = part != null ? part.spec() : item.unknown() ? Map.of() : item.customSpec();
			Map<String, Object> size = new LinkedHashMap<>();
			if (item.kind() == Kind.COOLER) {
				size.put("type", spec.get("coolerType"));
			}
			if (item.kind() == Kind.RAM) {
				size.put("sticks", spec.get("sticks") instanceof Number sticks ? sticks.intValue() * item.quantity() : null);
			}
			DIMENSIONS.get(item.kind()).forEach(key -> size.put(key, spec.get(key)));
			all.put(item.kind(), size);
		}
		return all;
	}

	private List<BuildItem> toItems(ReplaceItemsCommand command) {
		if (command.items() == null || command.items().stream().anyMatch(Objects::isNull)) {
			throw badInput("items에 부품 목록을 넣어 주세요");
		}
		ItemRules.checkCount(command.kind(), command.items().size());
		Map<Long, ListedPart> found = parts
			.findParts(command.items().stream().map(ReplaceItemsCommand.Item::partId).filter(Objects::nonNull).toList());
		return command.items().stream().map(item -> toItem(command.kind(), item, found)).toList();
	}

	private static BuildItem toItem(Kind kind, ReplaceItemsCommand.Item item, Map<Long, ListedPart> found) {
		if ((item.partId() != null ? 1 : 0) + (item.customName() != null ? 1 : 0) + (item.unknown() ? 1 : 0) != 1) {
			throw badInput("partId, customName, unknown 중 하나만 넣어 주세요");
		}
		if (item.partId() != null) {
			return BuildItem.listed(kind, found.get(item.partId()), item.quantity(), item.owned(), item.assumed());
		}
		return item.unknown() ? BuildItem.unknown(kind, item.owned())
				: BuildItem.custom(kind, item.customName(), item.customSpec(), item.quantity(), item.owned());
	}

	/** 견적 주소가 곧 열쇠라서 짐작할 수 없는 글자로 만든다 (API 초안 1절). */
	private String newCode() {
		return random.ints(10, 0, CODE_LETTERS.length())
			.mapToObj(i -> String.valueOf(CODE_LETTERS.charAt(i)))
			.collect(Collectors.joining());
	}

}
