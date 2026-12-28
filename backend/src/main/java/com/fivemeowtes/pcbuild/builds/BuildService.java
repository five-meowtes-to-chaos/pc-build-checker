package com.fivemeowtes.pcbuild.builds;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fivemeowtes.pcbuild.builds.BuildResponse.Purchase;
import com.fivemeowtes.pcbuild.common.ApiException;
import com.fivemeowtes.pcbuild.parts.Kind;
import com.fivemeowtes.pcbuild.parts.Part;
import com.fivemeowtes.pcbuild.parts.PartRepository;
import com.fivemeowtes.pcbuild.parts.Price;

@Service
public class BuildService {

	private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

	private static final String CODE_LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

	private final SecureRandom random = new SecureRandom();

	private final BuildRepository builds;

	private final PartRepository parts;

	private final ItemReader itemReader;

	private final JdbcClient jdbc;

	BuildService(BuildRepository builds, PartRepository parts, ItemReader itemReader, JdbcClient jdbc) {
		this.builds = builds;
		this.parts = parts;
		this.itemReader = itemReader;
		this.jdbc = jdbc;
	}

	@Transactional
	BuildResponse create() {
		return toResponse(builds.save(Build.manual(newCode(), LocalDateTime.now(KOREA))));
	}

	@Transactional(readOnly = true)
	BuildResponse get(String code) {
		return toResponse(orNotFound(builds.findByCode(code)));
	}

	@Transactional
	BuildResponse replaceItems(String code, Kind kind, ItemsRequest request) {
		Build build = orNotFound(builds.findByCodeForUpdate(code));
		if (build.isReadOnly()) {
			throw new ApiException(HttpStatus.CONFLICT, "READ_ONLY", "공유된 견적은 고칠 수 없어요");
		}
		build.replaceItems(kind, itemReader.read(kind, request), LocalDateTime.now(KOREA));
		builds.flush();
		return toResponse(build);
	}

	private static Build orNotFound(Optional<Build> build) {
		return build.orElseThrow(() -> ApiException.notFound("없는 견적이에요"));
	}

	/** 견적 주소가 곧 열쇠라서 짐작할 수 없는 글자로 만든다 (API 초안 1절). */
	private String newCode() {
		return random.ints(10, 0, CODE_LETTERS.length())
			.mapToObj(i -> String.valueOf(CODE_LETTERS.charAt(i)))
			.collect(Collectors.joining());
	}

	private BuildResponse toResponse(Build build) {
		List<BuildItem> items = build.getItems();
		Map<Long, Part> found = parts
			.findByIds(items.stream().map(BuildItem::getPartId).filter(Objects::nonNull).distinct().toList())
			.stream()
			.collect(Collectors.toMap(Part::id, Function.identity()));
		int total = items.stream().map(item -> priceOf(item, found)).filter(Objects::nonNull).mapToInt(Price::amount).sum();
		String siblingCode = build.getSiblingBuildId() == null ? null
				: builds.findById(build.getSiblingBuildId()).map(Build::getCode).orElse(null);
		// 판정 규칙(#30, #31)은 간섭 확인 API(#42)에서 합쳐 여기에 잇는다. 그 전에 PASS로 답하면 확인한 것처럼 보여서 null로 둔다
		return new BuildResponse(build.getCode(), build.getName(), build.getRevision(), build.isReadOnly(),
				build.getVariant(), siblingCode, null, build.getConditions(), build.getBudget(), total,
				items.stream().map(item -> toItem(item, found)).toList(), null, List.of(), null, null, null,
				purchaseOf(build, items), null);
	}

	private static Map<String, Object> toItem(BuildItem item, Map<Long, Part> found) {
		Part part = found.get(item.getPartId());
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("kind", item.getKind());
		body.put("partId", item.getPartId());
		body.put("name", part == null ? null : part.name());
		if (item.getCustomName() != null) {
			body.put("customName", item.getCustomName());
			body.put("customSpec", item.getCustomSpec());
		}
		if (item.isUnknown()) {
			body.put("unknown", true);
		}
		if (item.getKind() == Kind.COOLER) {
			Map<String, Object> spec = part != null ? part.spec() : item.getCustomSpec();
			body.put("coolerType", spec == null ? null : spec.get("coolerType"));
		}
		body.put("quantity", item.getQuantity());
		body.put("owned", item.isOwned());
		body.put("assumed", item.isAssumed());
		body.put("price", priceOf(item, found));
		return body;
	}

	/** 개수를 곱한 가격. 가진 부품은 총액에서 빼므로 null */
	private static Price priceOf(BuildItem item, Map<Long, Part> found) {
		Part part = found.get(item.getPartId());
		return item.isOwned() || part == null || part.price() == null ? null : part.price().times(item.getQuantity());
	}

	private Purchase purchaseOf(Build build, List<BuildItem> items) {
		List<Kind> missing = Arrays.stream(Kind.values())
			.filter(kind -> items.stream().noneMatch(item -> item.getKind() == kind))
			.toList();
		String reason = missing.isEmpty() ? closedReason(build) : "INCOMPLETE";
		// unchecked(몰라서 확인하지 못한 항목)는 판정 규칙을 이은 뒤 채운다 (#43)
		return new Purchase(reason == null, reason, missing, List.of());
	}

	/** 마지막 간섭 확인이 지금 견적의 것이고 불가가 아니어야 구매가 열린다 (05 P1, P2). */
	private String closedReason(Build build) {
		record Check(int revision, String verdict) {
		}
		Optional<Check> last = jdbc
			.sql("SELECT revision, verdict FROM check_run WHERE build_id = ? ORDER BY id DESC LIMIT 1")
			.param(build.getId())
			.query((row, index) -> new Check(row.getInt("revision"), row.getString("verdict")))
			.optional();
		if (last.isEmpty()) {
			return "NOT_CHECKED";
		}
		if (last.get().revision() != build.getRevision()) {
			return "CHANGED";
		}
		return last.get().verdict().equals("FAIL") ? "FAIL" : null;
	}

}
