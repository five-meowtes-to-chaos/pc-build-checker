package com.fivemeowtes.pcbuild.builds;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.fivemeowtes.pcbuild.parts.Kind;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;

/** 견적. 판정 결과는 부품을 바꾸면 틀린 값이 되므로 여기에 저장하지 않는다 (API 초안 6절). */
@Entity
public class Build {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(length = 10)
	private String code;

	private String name;

	private Long siblingBuildId;

	private String entry;

	private String variant;

	@JdbcTypeCode(SqlTypes.JSON)
	private Map<String, Object> conditions;

	private Integer budget;

	private int revision;

	private LocalDateTime sharedAt;

	private LocalDateTime createdAt;

	private LocalDateTime updatedAt;

	@OneToMany(mappedBy = "build", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<BuildItem> items = new ArrayList<>();

	protected Build() {
	}

	/** 직접 고르기로 시작하는 빈 견적 */
	static Build manual(String code, LocalDateTime now) {
		Build build = new Build();
		build.code = code;
		build.entry = "MANUAL";
		build.revision = 1;
		build.createdAt = now;
		build.updatedAt = now;
		return build;
	}

	/** 한 종류를 통째로 바꾼다. 번호가 올라가서 앞서 한 간섭 확인은 옛것이 된다 (05 P2). */
	void replaceItems(Kind kind, List<BuildItem> replacements, LocalDateTime now) {
		items.removeIf(item -> item.getKind() == kind);
		for (BuildItem item : replacements) {
			item.setBuild(this);
			items.add(item);
		}
		revision++;
		updatedAt = now;
	}

	boolean isReadOnly() {
		return sharedAt != null;
	}

	/** 정해진 종류 순서로, 같은 종류 안에서는 넣은 순서로 */
	List<BuildItem> getItems() {
		return items.stream()
			.sorted(Comparator.comparing(BuildItem::getKind)
				.thenComparing(BuildItem::getId, Comparator.nullsLast(Comparator.naturalOrder())))
			.toList();
	}

	Long getId() {
		return id;
	}

	String getCode() {
		return code;
	}

	String getName() {
		return name;
	}

	Long getSiblingBuildId() {
		return siblingBuildId;
	}

	String getVariant() {
		return variant;
	}

	Map<String, Object> getConditions() {
		return conditions;
	}

	Integer getBudget() {
		return budget;
	}

	int getRevision() {
		return revision;
	}

}
