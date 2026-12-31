package com.fivemeowtes.pcbuild.builds.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import com.fivemeowtes.pcbuild.builds.application.port.CheckPort;
import com.fivemeowtes.pcbuild.builds.application.port.ExplanationWriterPort;
import com.fivemeowtes.pcbuild.builds.application.port.PartPort;
import com.fivemeowtes.pcbuild.builds.application.port.RecommendPort;
import com.fivemeowtes.pcbuild.builds.application.usecase.BuildView;
import com.fivemeowtes.pcbuild.builds.application.usecase.CheckView;
import com.fivemeowtes.pcbuild.builds.application.usecase.ExplanationView;
import com.fivemeowtes.pcbuild.builds.application.usecase.OtherUse;
import com.fivemeowtes.pcbuild.builds.application.usecase.PurchaseView;
import com.fivemeowtes.pcbuild.builds.domain.model.Build;
import com.fivemeowtes.pcbuild.builds.domain.model.BuildItem;
import com.fivemeowtes.pcbuild.builds.domain.model.Explanation;
import com.fivemeowtes.pcbuild.builds.domain.model.ExplanationFacts;
import com.fivemeowtes.pcbuild.builds.domain.model.FactChecker;
import com.fivemeowtes.pcbuild.builds.domain.model.ItemPrice;
import com.fivemeowtes.pcbuild.builds.domain.model.LastCheck;
import com.fivemeowtes.pcbuild.builds.domain.model.ListedPart;
import com.fivemeowtes.pcbuild.builds.domain.repository.BuildRepository;
import com.fivemeowtes.pcbuild.builds.domain.repository.ExplanationRepository;
import com.fivemeowtes.pcbuild.common.domain.DomainException;
import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 다시 쓰기와 숨기기(05 P19), 같은 번호는 다시 쓰지 않기(API 초안 3-6). Gemini와 DB 대신 가짜로 돈다. */
class ExplanationServiceTests {

	static final LocalDate DAY = LocalDate.of(2026, 12, 29);

	static final ListedPart GPU = new ListedPart(161, Kind.GPU, "GAINWARD 지포스 RTX 5070 파이썬 III D7 12GB", true,
			new ItemPrice(1398920, DAY, false, "NORMAL", false), Map.of());

	static final Build BUILD = Build.restore(7L, "k7Qm2XwP9a", null, null, null, null, "MANUAL", null, null, null, null, 3, null,
			LocalDateTime.of(2026, 12, 29, 9, 0), LocalDateTime.of(2026, 12, 29, 9, 0),
			List.of(new BuildItem(1L, Kind.GPU, 161L, 1, false, false, false, null, null, null)));

	static final String RIGHT = "그래픽카드는 RTX 5070 12GB로 1,398,920원이에요.";

	static final String WRONG = "그래픽카드는 RTX 5070 Ti로 150만 원이에요.";

	/** 차례대로 답한다. null이면 실패하고, 답이 떨어지면 계속 실패한다 */
	static class FakeWriter implements ExplanationWriterPort {

		final List<String> answers;

		final List<List<FactChecker.Mismatch>> mistakes = new ArrayList<>();

		FakeWriter(String... answers) {
			this.answers = Arrays.asList(answers);
		}

		@Override
		public Written write(ExplanationFacts facts, List<FactChecker.Mismatch> given) {
			String next = mistakes.size() < answers.size() ? answers.get(mistakes.size()) : null;
			mistakes.add(given);
			if (next == null) {
				throw new WriteFailedException("시험용 실패", null);
			}
			return new Written(next, "시험 모델");
		}

	}

	static class MemoryExplanations implements ExplanationRepository {

		final Map<String, Explanation> saved = new HashMap<>();

		@Override
		public Optional<Explanation> find(long buildId, int revision) {
			return Optional.ofNullable(saved.get(buildId + "/" + revision));
		}

		@Override
		public void saveIfAbsent(long buildId, Explanation explanation, LocalDateTime now) {
			saved.putIfAbsent(buildId + "/" + explanation.revision(), explanation);
		}

	}

	static final BuildRepository BUILDS = new BuildRepository() {

		@Override
		public Build save(Build build) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Optional<Build> findById(long id) {
			return Optional.empty();
		}

		@Override
		public Optional<Build> findByCode(String code) {
			return code.equals(BUILD.getCode()) ? Optional.of(BUILD) : Optional.empty();
		}

		@Override
		public Optional<Build> findByCodeForUpdate(String code) {
			return findByCode(code);
		}

	};

	static final PartPort PARTS = new PartPort() {

		@Override
		public Map<Long, ListedPart> findParts(Collection<Long> partIds) {
			return partIds.contains(GPU.partId()) ? Map.of(GPU.partId(), GPU) : Map.of();
		}

		@Override
		public List<ListedPart> findOnSale(Kind kind) {
			return List.of();
		}

		@Override
		public Map<Long, PurchaseView.Mall> findMalls(Collection<Long> partIds) {
			return Map.of();
		}

	};

	static final CheckPort CHECKS = new CheckPort() {

		@Override
		public Judged judge(Build build, Map<Long, ListedPart> parts) {
			return new Judged(null, null, List.of());
		}

		@Override
		public Map<Long, String> verdictsWith(Build build, Map<Long, ListedPart> parts, Collection<ListedPart> candidates) {
			return Map.of();
		}

		@Override
		public String verdictReplacing(Build build, Map<Long, ListedPart> parts, BuildItem item, ListedPart replacement) {
			return null;
		}

		@Override
		public void record(Build build, String verdict, List<CheckView.Issue> issues, LocalDateTime now) {
		}

		@Override
		public void copyLast(long fromBuildId, long toBuildId) {
		}

		@Override
		public Optional<LastCheck> findLast(long buildId) {
			return Optional.empty();
		}

		@Override
		public Judged findRecorded(long checkId) {
			throw new UnsupportedOperationException();
		}

	};

	/** 직접 고른 견적이라 예상 성능이 없다 */
	static final RecommendPort RECOMMENDS = new RecommendPort() {

		@Override
		public BuildView.Performance findPerformance(Map<String, Object> conditions, Picked picked) {
			return null;
		}

		@Override
		public BuildView.Performance findOtherUse(OtherUse use, Picked picked) {
			return null;
		}

		@Override
		public BuildView.RamUpgrade findRamUpgrade(Map<String, Object> conditions, ListedPart gpu, ListedPart ram,
				ListedPart cooler) {
			return null;
		}

	};

	/** 트랜잭션을 흉내만 낸다 */
	static final PlatformTransactionManager TRANSACTIONS = new PlatformTransactionManager() {

		@Override
		public TransactionStatus getTransaction(TransactionDefinition definition) {
			return new SimpleTransactionStatus();
		}

		@Override
		public void commit(TransactionStatus status) {
		}

		@Override
		public void rollback(TransactionStatus status) {
		}

	};

	final MemoryExplanations explanations = new MemoryExplanations();

	ExplanationService service(FakeWriter writer) {
		BuildViewAssembler views = new BuildViewAssembler(BUILDS, PARTS, CHECKS, RECOMMENDS, explanations);
		Clock clock = Clock.fixed(Instant.parse("2026-12-29T03:00:00Z"), ZoneId.of("Asia/Seoul"));
		return new ExplanationService(BUILDS, views, explanations, writer, clock, TRANSACTIONS);
	}

	@Test
	void 영상_편집은_램과_그래픽카드_메모리를_설명에_넘긴다() {
		BuildView.Performance performance = new BuildView.Performance("VIDEO", "OK", null, null, null, null, null, null, false, null, null,
				null, List.of(new BuildView.Requirement("RAM", 32, 16, "GB", false), new BuildView.Requirement("VRAM", 8, 8, "GB", true),
						new BuildView.Requirement("DECODER", null, null, null, false)),
				new BuildView.Fix("RTX 50 그래픽카드로 바꾸면 예상 성능이 올라가요", 10_000));
		Map<String, Object> facts = ExplanationService.performanceOf(performance);
		assertEquals(List.of(Map.of("name", "램", "needed", 32, "actual", 16, "unit", "GB", "ok", false),
				Map.of("name", "그래픽카드 메모리", "needed", 8, "actual", 8, "unit", "GB", "ok", true),
				Map.of("name", "10비트 4:2:2 영상 재생", "ok", false)), facts.get("requirements"));
		// 다른 제품을 권하는 문구는 설명에 쓰지 않는다
		assertFalse(facts.containsKey("fix"));
	}

	@Test
	void 예상_성능은_화면에서_쓰는_말로_설명에_넘긴다() {
		BuildView.Performance performance = new BuildView.Performance("GAME", "GOOD", 240, 280, "fps", 280, 501, Kind.GPU, false, null,
				null, null, null, null);
		Map<String, Object> facts = ExplanationService.performanceOf(performance);
		assertEquals("쾌적", facts.get("level"));
		assertEquals("목표를 채워요", facts.get("goal"));
		assertEquals("프레임", facts.get("unit"));
		assertEquals("그래픽카드", facts.get("bottleneck"));
	}

	@Test
	void 맞는_글은_한_번에_저장한다() {
		FakeWriter writer = new FakeWriter(RIGHT);
		ExplanationView view = service(writer).explain(BUILD.getCode());
		assertEquals(new ExplanationView(3, RIGHT, true), view);
		assertEquals(1, writer.mistakes.size());
		assertTrue(explanations.find(7, 3).isPresent());
	}

	@Test
	void 틀리면_틀린_곳을_알려_주고_한_번_다시_쓴다() {
		FakeWriter writer = new FakeWriter(WRONG, RIGHT);
		ExplanationView view = service(writer).explain(BUILD.getCode());
		assertEquals(new ExplanationView(3, RIGHT, true), view);
		assertEquals(List.of(), writer.mistakes.get(0));
		assertEquals(List.of(new FactChecker.Mismatch(FactChecker.Type.PART, "RTX 5070 Ti"),
				new FactChecker.Mismatch(FactChecker.Type.MONEY, "150만 원")), writer.mistakes.get(1));
	}

	@Test
	void 또_틀리면_설명만_숨기고_걸린_것을_남긴다() {
		FakeWriter writer = new FakeWriter(WRONG, WRONG);
		ExplanationView view = service(writer).explain(BUILD.getCode());
		assertNull(view.body());
		assertFalse(view.factOk());
		assertEquals(2, explanations.find(7, 3).orElseThrow().mismatches().size());
	}

	@Test
	void 한_번_답이_없으면_다시_묻는다() {
		FakeWriter writer = new FakeWriter(null, RIGHT);
		assertEquals(RIGHT, service(writer).explain(BUILD.getCode()).body());
	}

	@Test
	void 틀린_뒤에_답이_없으면_숨기지_않고_503이다() {
		DomainException e = assertThrows(DomainException.class,
				() -> service(new FakeWriter(WRONG, null)).explain(BUILD.getCode()));
		assertEquals("AI_UNAVAILABLE", e.error());
		assertTrue(explanations.saved.isEmpty());
	}

	@Test
	void 두_번_다_답이_없으면_503이고_저장하지_않는다() {
		DomainException e = assertThrows(DomainException.class, () -> service(new FakeWriter()).explain(BUILD.getCode()));
		assertEquals(DomainException.Type.UNAVAILABLE, e.type());
		assertEquals("AI_UNAVAILABLE", e.error());
		assertTrue(explanations.saved.isEmpty());
	}

	@Test
	void 같은_번호의_설명이_있으면_다시_쓰지_않는다() {
		explanations.saveIfAbsent(7, new Explanation(3, "저장된 설명", true, "시험 모델", List.of()), null);
		FakeWriter writer = new FakeWriter(RIGHT);
		assertEquals("저장된 설명", service(writer).explain(BUILD.getCode()).body());
		assertEquals(0, writer.mistakes.size());
	}

	@Test
	void 없는_견적이면_404() {
		DomainException e = assertThrows(DomainException.class, () -> service(new FakeWriter(RIGHT)).explain("없는코드"));
		assertEquals(DomainException.Type.NOT_FOUND, e.type());
	}

}
