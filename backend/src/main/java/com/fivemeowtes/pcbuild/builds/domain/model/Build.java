package com.fivemeowtes.pcbuild.builds.domain.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 견적. 판정 결과는 부품을 바꾸면 틀린 값이 되므로 여기에 저장하지 않는다 (API 초안 6절). */
public class Build {

	private final Long id;

	private final String code;

	private final String name;

	private final Long originBuildId;

	private Long siblingBuildId;

	private Long otherBrandBuildId;

	private final String entry;

	private final String variant;

	private final Map<String, Object> conditions;

	private final Upgrade upgrade;

	private final Integer budget;

	private int revision;

	private final LocalDateTime sharedAt;

	private final LocalDateTime createdAt;

	private LocalDateTime updatedAt;

	private final List<BuildItem> items;

	private Build(Long id, String code, String name, Long originBuildId, Long siblingBuildId, Long otherBrandBuildId, String entry, String variant,
			Map<String, Object> conditions, Upgrade upgrade, Integer budget, int revision, LocalDateTime sharedAt, LocalDateTime createdAt,
			LocalDateTime updatedAt, List<BuildItem> items) {
		this.id = id;
		this.code = code;
		this.name = name;
		this.originBuildId = originBuildId;
		this.siblingBuildId = siblingBuildId;
		this.otherBrandBuildId = otherBrandBuildId;
		this.entry = entry;
		this.variant = variant;
		this.conditions = conditions;
		this.upgrade = upgrade;
		this.budget = budget;
		this.revision = revision;
		this.sharedAt = sharedAt;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
		this.items = new ArrayList<>(items);
	}

	/** 직접 고르기로 시작하는 빈 견적 */
	public static Build manual(String code, LocalDateTime now) {
		return new Build(null, code, null, null, null, null, "MANUAL", null, null, null, null, 1, null, now, now, List.of());
	}

	/**
	 * 용도와 예산으로 추천한 견적
	 *
	 * @param upgrade 새로 맞추는 견적이면 null
	 * @param budget  업그레이드에서 비웠으면 null
	 */
	public static Build recommended(String code, String variant, Map<String, Object> conditions, Upgrade upgrade, Integer budget,
			List<BuildItem> items, LocalDateTime now) {
		return new Build(null, code, null, null, null, null, "PURPOSE", variant, conditions, upgrade, budget, 1, null, now, now, items);
	}

	/** 저장해 둔 견적을 되살린다. */
	public static Build restore(Long id, String code, String name, Long originBuildId, Long siblingBuildId, Long otherBrandBuildId,
			String entry, String variant, Map<String, Object> conditions, Upgrade upgrade, Integer budget, int revision, LocalDateTime sharedAt, LocalDateTime createdAt,
			LocalDateTime updatedAt, List<BuildItem> items) {
		return new Build(id, code, name, originBuildId, siblingBuildId, otherBrandBuildId, entry, variant, conditions, upgrade, budget, revision, sharedAt, createdAt,
				updatedAt, items);
	}

	/**
	 * 읽기 전용 사본. 공유한 날 가격을 남기고, 간섭 확인 뒤에 바꾼 견적인지 알 수 있게 번호를 그대로 옮긴다 (05 P5).
	 * 함께 나온 견적은 고칠 수 있는 주소라서 잇지 않는다.
	 */
	public Build share(String newCode, Map<Long, ListedPart> parts, LocalDateTime now) {
		List<BuildItem> copies = getItems().stream().map(item -> {
			ItemPrice price = item.priceFrom(parts.get(item.partId()));
			return item.copy(price == null ? null : price.amount());
		}).toList();
		return new Build(null, newCode, name, id, null, null, entry, variant, conditions, upgrade, budget, revision, now, now, now, copies);
	}

	/** "이 견적으로 시작하기". 고칠 수 있는 새 견적이고 간섭 확인 전부터 시작한다 (05 3-4). */
	public Build startFrom(String newCode, LocalDateTime now) {
		return new Build(null, newCode, name, id, null, null, entry, variant, conditions, upgrade, budget, 1, null, now, now,
				getItems().stream().map(item -> item.copy(null)).toList());
	}

	/** 한 종류를 통째로 바꾼다. 번호가 올라가서 앞서 한 간섭 확인은 옛것이 된다 (05 P2). */
	public void replaceItems(Kind kind, List<BuildItem> replacements, LocalDateTime now) {
		checkEditable();
		ItemRules.checkCount(kind, replacements.size());
		items.removeIf(item -> item.kind() == kind);
		items.addAll(replacements);
		revision++;
		updatedAt = now;
	}

	/** @param sibling 함께 나온 다른 안. 이미 저장해서 번호가 있어야 한다 */
	public void linkSibling(Build sibling) {
		siblingBuildId = sibling.id;
	}

	/** @param other 함께 나온 다른 브랜드 견적. 이미 저장해서 번호가 있어야 한다 */
	public void linkOtherBrand(Build other) {
		otherBrandBuildId = other.id;
	}

	/** 공유한 견적에서는 고칠 수 있는 다른 견적의 주소를 보여 주지 않는다. */
	public boolean isComparable() {
		return otherBrandBuildId != null && !isReadOnly();
	}

	/** 만든 뒤에 부품을 바꾼 적이 있나 */
	public boolean isChanged() {
		return revision > 1;
	}

	public void checkEditable() {
		if (isReadOnly()) {
			throw DomainException.conflict("READ_ONLY", "공유된 견적은 고칠 수 없어요");
		}
	}

	public boolean isReadOnly() {
		return sharedAt != null;
	}

	/** 아직 고르지 않은 종류. 가진 부품이나 모르는 부품도 고른 것으로 친다 (05 P26). */
	public List<Kind> missingKinds() {
		return Arrays.stream(Kind.values()).filter(kind -> items.stream().noneMatch(item -> item.kind() == kind)).toList();
	}

	/**
	 * 구매가 잠긴 까닭. 마지막 간섭 확인이 지금 견적의 것이고 불가가 아니어야 열린다 (05 P1, P2). 공유된 견적은 늘 잠긴다.
	 *
	 * @return SHARED, INCOMPLETE, NOT_CHECKED, CHANGED, FAIL. 열렸으면 null
	 */
	public String purchaseClosedReason(Optional<LastCheck> lastCheck) {
		if (isReadOnly()) {
			return "SHARED";
		}
		if (!missingKinds().isEmpty()) {
			return "INCOMPLETE";
		}
		if (lastCheck.isEmpty()) {
			return "NOT_CHECKED";
		}
		if (lastCheck.get().revision() != revision) {
			return "CHANGED";
		}
		return lastCheck.get().failed() ? "FAIL" : null;
	}

	/** 지금 부품으로 간섭 확인을 했나. 불가가 나왔어도 확인한 것이다. */
	public boolean isChecked(Optional<LastCheck> lastCheck) {
		return lastCheck.filter(last -> last.revision() == revision).isPresent();
	}

	/** 공유한 날의 총액 */
	public int sharedTotal() {
		return items.stream().map(BuildItem::sharedPrice).filter(Objects::nonNull).mapToInt(Integer::intValue).sum();
	}

	/** 목록에서 고른 부품의 번호 */
	public List<Long> partIds() {
		return items.stream().map(BuildItem::partId).filter(Objects::nonNull).distinct().toList();
	}

	/** 새로 사는 부품의 가격 합계 */
	public int totalFrom(Map<Long, ListedPart> parts) {
		return items.stream().map(item -> item.priceFrom(parts.get(item.partId()))).filter(Objects::nonNull).mapToInt(ItemPrice::amount).sum();
	}

	/** 정해진 종류 순서로, 같은 종류 안에서는 넣은 순서로 */
	public List<BuildItem> getItems() {
		return items.stream()
			.sorted(Comparator.comparing(BuildItem::kind)
				.thenComparing(BuildItem::id, Comparator.nullsLast(Comparator.naturalOrder())))
			.toList();
	}

	public Long getId() {
		return id;
	}

	public String getCode() {
		return code;
	}

	public String getName() {
		return name;
	}

	public Long getOriginBuildId() {
		return originBuildId;
	}

	public Long getSiblingBuildId() {
		return siblingBuildId;
	}

	public Long getOtherBrandBuildId() {
		return otherBrandBuildId;
	}

	public String getEntry() {
		return entry;
	}

	public String getVariant() {
		return variant;
	}

	public Map<String, Object> getConditions() {
		return conditions;
	}

	public Upgrade getUpgrade() {
		return upgrade;
	}

	public Integer getBudget() {
		return budget;
	}

	public int getRevision() {
		return revision;
	}

	public LocalDateTime getSharedAt() {
		return sharedAt;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

}
