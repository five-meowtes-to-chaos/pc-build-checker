package com.fivemeowtes.pcbuild.builds.infrastructure.persistence;

import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.common.domain.Kind;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** build_item 표의 한 줄 */
@Entity
@Table(name = "build_item")
class BuildItemJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "build_id")
	private BuildJpaEntity build;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private Kind kind;

	private Long partId;

	@JdbcTypeCode(SqlTypes.TINYINT)
	private int quantity;

	private boolean owned;

	private boolean assumed;

	private boolean unknown;

	private String customName;

	@JdbcTypeCode(SqlTypes.JSON)
	private Map<String, Object> customSpec;

	private Integer sharedPrice;

	protected BuildItemJpaEntity() {
	}

	BuildItemJpaEntity(BuildJpaEntity build, BuildItem item) {
		this.build = build;
		this.kind = item.kind();
		this.partId = item.partId();
		this.quantity = item.quantity();
		this.owned = item.owned();
		this.assumed = item.assumed();
		this.unknown = item.unknown();
		this.customName = item.customName();
		this.customSpec = item.customSpec();
		this.sharedPrice = item.sharedPrice();
	}

	Long getId() {
		return id;
	}

	BuildItem toDomain() {
		return new BuildItem(id, kind, partId, quantity, owned, assumed, unknown, customName, customSpec, sharedPrice);
	}

}
