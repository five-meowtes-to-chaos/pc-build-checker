package com.fivemeowtes.pcbuild.builds.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 견적 규칙. 서버와 DB 없이 돈다. */
class BuildTests {

	static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 12, 0);

	@Test
	void 부품을_바꾸면_그_종류만_바뀌고_번호가_올라간다() {
		Build build = Build.manual("abcdefghij", NOW);
		build.replaceItems(Kind.GPU, List.of(BuildItem.unknown(Kind.GPU, true)), NOW);
		build.replaceItems(Kind.CPU, List.of(BuildItem.unknown(Kind.CPU, true)), NOW.plusMinutes(1));
		build.replaceItems(Kind.GPU, List.of(), NOW.plusMinutes(2));
		assertThat(build.getItems()).extracting(BuildItem::kind).containsExactly(Kind.CPU);
		assertThat(build.getRevision()).isEqualTo(4);
		assertThat(build.getUpdatedAt()).isEqualTo(NOW.plusMinutes(2));
	}

	@Test
	void 공유된_견적은_바꿀_수_없다() {
		Build build = Build.restore(1L, "abcdefghij", null, null, null, "MANUAL", null, null, null, 3, NOW, NOW, NOW, List.of());
		assertThatThrownBy(() -> build.replaceItems(Kind.CPU, List.of(), NOW)).isInstanceOf(DomainException.class)
			.extracting("error").isEqualTo("READ_ONLY");
		assertThat(build.getRevision()).isEqualTo(3);
	}

	@Test
	void 부품을_바꿔도_다른_브랜드_견적과_이어져_있다() {
		Build build = Build.recommended("abcdefghij", "ENOUGH", Map.of(), 1_000_000, List.of(), NOW);
		assertThat(build.isComparable()).isFalse();
		build.linkOtherBrand(Build.restore(2L, "bcdefghijk", null, null, null, "PURPOSE", "ENOUGH", Map.of(), 1_000_000, 1, null,
				NOW, NOW, List.of()));
		assertThat(build.isComparable()).isTrue();
		assertThat(build.isChanged()).isFalse();
		build.replaceItems(Kind.CPU, List.of(), NOW);
		assertThat(build.isComparable()).isTrue();
		assertThat(build.isChanged()).isTrue();
	}

	@Test
	void 저장장치만_여러_개_담을_수_있다() {
		Build build = Build.manual("abcdefghij", NOW);
		BuildItem ssd = BuildItem.unknown(Kind.STORAGE, true);
		build.replaceItems(Kind.STORAGE, List.of(ssd, ssd, ssd, ssd), NOW);
		assertThatThrownBy(() -> build.replaceItems(Kind.STORAGE, List.of(ssd, ssd, ssd, ssd, ssd), NOW)).isInstanceOf(DomainException.class);
		BuildItem cpu = BuildItem.unknown(Kind.CPU, true);
		assertThatThrownBy(() -> build.replaceItems(Kind.CPU, List.of(cpu, cpu), NOW)).isInstanceOf(DomainException.class);
	}

	@Test
	void 지금_견적의_간섭_확인이_불가가_아니어야_구매가_열린다() {
		Build build = Build.manual("abcdefghij", NOW);
		assertThat(build.purchaseClosedReason(Optional.empty())).isEqualTo("INCOMPLETE");
		for (Kind kind : Kind.values()) {
			build.replaceItems(kind, List.of(BuildItem.unknown(kind, true)), NOW);
		}
		int now = build.getRevision();
		assertThat(build.purchaseClosedReason(Optional.empty())).isEqualTo("NOT_CHECKED");
		assertThat(build.purchaseClosedReason(Optional.of(new LastCheck(now - 1, false)))).isEqualTo("CHANGED");
		assertThat(build.purchaseClosedReason(Optional.of(new LastCheck(now, true)))).isEqualTo("FAIL");
		assertThat(build.purchaseClosedReason(Optional.of(new LastCheck(now, false)))).isNull();
	}

	@Test
	void 가격은_개수만큼_곱하고_가진_부품은_뺀다() {
		ItemPrice price = new ItemPrice(50_000, LocalDate.of(2027, 1, 4), false, "NORMAL", false);
		ListedPart ram = new ListedPart(4, Kind.RAM, "램", true, price, Map.of());
		assertThat(BuildItem.listed(Kind.RAM, ram, 2, false, false).priceFrom(ram).amount()).isEqualTo(100_000);
		assertThat(BuildItem.listed(Kind.RAM, ram, 2, true, false).priceFrom(ram)).isNull();
	}

}
