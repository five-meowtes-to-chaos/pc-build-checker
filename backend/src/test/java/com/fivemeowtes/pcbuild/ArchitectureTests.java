package com.fivemeowtes.pcbuild;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/** 계층과 컨텍스트의 경계를 지키는지 본다. 새 컨텍스트를 만들면 CONTEXTS에 이름을 더한다. */
class ArchitectureTests {

	static final String ROOT = "com.fivemeowtes.pcbuild.";

	static final List<String> CONTEXTS = List.of("parts", "builds", "recommend", "owned", "accuracy");

	/** 아직 계층으로 나누지 않은 곳. 옮기면 CONTEXTS로 보낸다. */
	static final Set<String> NOT_YET = Set.of("check");

	static final JavaClasses CLASSES = new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
		.importPackages("com.fivemeowtes.pcbuild");

	@Test
	void 도메인은_다른_계층과_스프링과_JPA를_모른다() {
		noClasses().that().resideInAPackage("..domain..")
			.should().dependOnClassesThat()
			.resideInAnyPackage("..application..", "..infrastructure..", "..presentation..", "org.springframework..",
					"jakarta.persistence..", "org.hibernate..")
			.check(CLASSES);
	}

	@Test
	void application은_바깥_계층과_DB를_모른다() {
		noClasses().that().resideInAPackage("..application..")
			.should().dependOnClassesThat()
			.resideInAnyPackage("..infrastructure..", "..presentation..", "jakarta.persistence..", "org.hibernate..",
					"org.springframework.jdbc..", "org.springframework.data..", "org.springframework.web..",
					"org.springframework.http..")
			.check(CLASSES);
	}

	@Test
	void presentation은_도메인_모델과_저장소를_모른다() {
		noClasses().that().resideInAPackage("..presentation..")
			.should().dependOnClassesThat()
			.resideInAnyPackage("..domain.model..", "..domain.repository..", "..infrastructure..")
			.check(CLASSES);
	}

	@ParameterizedTest
	@FieldSource("CONTEXTS")
	void 안쪽은_다른_컨텍스트를_모르고_바깥쪽은_공개한_문만_쓴다(String context) {
		String[] others = CONTEXTS.stream().filter(other -> !other.equals(context)).map(other -> ROOT + other + "..").toArray(String[]::new);
		noClasses().that().resideInAnyPackage(ROOT + context + ".domain..", ROOT + context + ".application..")
			.should().dependOnClassesThat().resideInAnyPackage(others)
			.check(CLASSES);
		noClasses().that().resideInAPackage(ROOT + context + "..")
			.should().dependOnClassesThat(resideInAnyPackage(others)
				.and(not(resideInAPackage("..application.usecase..")))
				.and(not(resideInAPackage("..domain.event.."))))
			.check(CLASSES);
	}

	@Test
	void common은_컨텍스트를_모른다() {
		noClasses().that().resideInAPackage(ROOT + "common..")
			.should().dependOnClassesThat()
			.resideInAnyPackage(CONTEXTS.stream().map(context -> ROOT + context + "..").toArray(String[]::new))
			.check(CLASSES);
	}

	@Test
	void 새_폴더를_만들면_검사_대상에_넣어야_한다() {
		Set<String> known = new HashSet<>(CONTEXTS);
		known.addAll(NOT_YET);
		known.add("common");
		assertThat(CLASSES.stream().map(type -> type.getPackageName() + ".").filter(name -> !name.equals(ROOT))
			.map(name -> name.substring(ROOT.length()).split("\\.")[0])).isSubsetOf(known);
	}

}
