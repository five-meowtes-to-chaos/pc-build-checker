package com.fivemeowtes.pcbuild.builds;

import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.fivemeowtes.pcbuild.parts.Kind;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** 견적에 담긴 부품. 목록의 부품(partId), 직접 넣은 부품(customName), 모르는 부품(unknown) 중 하나다. */
@Entity
public class BuildItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "build_id")
	private Build build;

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

	protected BuildItem() {
	}

	static BuildItem listed(Kind kind, long partId, int quantity, boolean owned, boolean assumed) {
		BuildItem item = new BuildItem();
		item.kind = kind;
		item.partId = partId;
		item.quantity = quantity;
		item.owned = owned;
		item.assumed = assumed;
		return item;
	}

	static BuildItem custom(Kind kind, String customName, Map<String, Object> customSpec, int quantity) {
		BuildItem item = new BuildItem();
		item.kind = kind;
		item.customName = customName;
		item.customSpec = customSpec;
		item.quantity = quantity;
		item.owned = true;
		return item;
	}

	static BuildItem unknown(Kind kind) {
		BuildItem item = new BuildItem();
		item.kind = kind;
		item.unknown = true;
		item.quantity = 1;
		item.owned = true;
		return item;
	}

	void setBuild(Build build) {
		this.build = build;
	}

	Long getId() {
		return id;
	}

	Kind getKind() {
		return kind;
	}

	Long getPartId() {
		return partId;
	}

	int getQuantity() {
		return quantity;
	}

	boolean isOwned() {
		return owned;
	}

	boolean isAssumed() {
		return assumed;
	}

	boolean isUnknown() {
		return unknown;
	}

	String getCustomName() {
		return customName;
	}

	Map<String, Object> getCustomSpec() {
		return customSpec;
	}

}
