package com.fivemeowtes.pcbuild.builds.infrastructure.persistence;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.Upgrade;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/** build 표의 한 줄. 규칙은 {@link Build}에 있고 여기는 저장만 한다. */
@Entity
@Table(name = "build")
class BuildJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(length = 10)
	private String code;

	private String name;

	private Long originBuildId;

	private Long siblingBuildId;

	private Long otherBrandBuildId;

	private String entry;

	private String variant;

	@JdbcTypeCode(SqlTypes.JSON)
	private Map<String, Object> conditions;

	@JdbcTypeCode(SqlTypes.JSON)
	private Upgrade upgrade;

	private Integer budget;

	private int revision;

	private LocalDateTime sharedAt;

	private LocalDateTime createdAt;

	private LocalDateTime updatedAt;

	@OneToMany(mappedBy = "build", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<BuildItemJpaEntity> items = new ArrayList<>();

	protected BuildJpaEntity() {
	}

	/** 견적의 값을 옮겨 담는다. 담긴 부품은 바뀌지 않으므로, 빠진 것은 지우고 새것만 더한다. */
	void apply(Build build) {
		code = build.getCode();
		name = build.getName();
		originBuildId = build.getOriginBuildId();
		siblingBuildId = build.getSiblingBuildId();
		otherBrandBuildId = build.getOtherBrandBuildId();
		entry = build.getEntry();
		variant = build.getVariant();
		conditions = build.getConditions();
		upgrade = build.getUpgrade();
		budget = build.getBudget();
		revision = build.getRevision();
		sharedAt = build.getSharedAt();
		createdAt = build.getCreatedAt();
		updatedAt = build.getUpdatedAt();
		Set<Long> kept = build.getItems().stream().map(BuildItem::id).filter(Objects::nonNull).collect(Collectors.toSet());
		items.removeIf(item -> !kept.contains(item.getId()));
		build.getItems().stream().filter(item -> item.id() == null).forEach(item -> items.add(new BuildItemJpaEntity(this, item)));
	}

	Build toDomain() {
		return Build.restore(id, code, name, originBuildId, siblingBuildId, otherBrandBuildId, entry, variant, conditions, upgrade, budget, revision,
				sharedAt, createdAt, updatedAt, items.stream().map(BuildItemJpaEntity::toDomain).toList());
	}

}
