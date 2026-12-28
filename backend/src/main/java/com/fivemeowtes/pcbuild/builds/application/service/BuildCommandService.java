package com.fivemeowtes.pcbuild.builds.application.service;

import static com.fivemeowtes.pcbuild.common.domain.DomainException.badInput;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fivemeowtes.pcbuild.builds.application.command.ReplaceItemsCommand;
import com.fivemeowtes.pcbuild.builds.application.port.PartPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildCommandUseCase;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.ItemRules;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.common.domain.Kind;

@Service
@Transactional
class BuildCommandService implements BuildCommandUseCase {

	private static final String CODE_LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

	private final SecureRandom random = new SecureRandom();

	private final BuildRepository builds;

	private final PartPort parts;

	private final BuildViewAssembler views;

	private final Clock clock;

	BuildCommandService(BuildRepository builds, PartPort parts, BuildViewAssembler views, Clock clock) {
		this.builds = builds;
		this.parts = parts;
		this.views = views;
		this.clock = clock;
	}

	@Override
	public BuildView create() {
		return views.toView(builds.save(Build.manual(newCode(), LocalDateTime.now(clock))));
	}

	@Override
	public BuildView replaceItems(ReplaceItemsCommand command) {
		Build build = builds.findByCodeForUpdate(command.code())
			.orElseThrow(() -> DomainException.notFound("없는 견적이에요"));
		build.checkEditable();
		build.replaceItems(command.kind(), toItems(command), LocalDateTime.now(clock));
		return views.toView(builds.save(build));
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
