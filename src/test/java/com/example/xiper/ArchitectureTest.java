package com.example.xiper;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;

/**
 * 패키지 참조 규칙 (ADR-023). com.example.xiper.{업무}.{계층} 이고 업무가 아닌 것은 common.
 * 업무 이름을 적지 않으므로 새 업무도 자동으로 검사된다.
 *
 * <p>문자열로 연결된 것(Mapper XML namespace, 그리드 XML provider, 빈 이름)과 SQL 의 테이블 참조는 잡지 못한다.
 */
@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    static final String ROOT = "com.example.xiper";
    private static final String COMMON = "common";
    /** 다른 업무에 공개하는 계층. domain 은 service 가 돌려주는 타입이라 함께 연다. */
    private static final Set<String> OPEN_LAYERS = Set.of("service", "domain");

    private static final DescribedPredicate<JavaClass> 업무_클래스 = resideInAPackage(ROOT + "..")
            .and(DescribedPredicate.not(resideInAPackage(ROOT + "." + COMMON + "..")))
            .as("업무 클래스");

    @ArchTest
    static final ArchRule common_은_업무를_참조하지_않는다 = noClasses()
            .that().resideInAPackage(ROOT + "." + COMMON + "..")
            .should().dependOnClassesThat(업무_클래스)
            .because("공통을 고칠 때 업무가, 업무를 고칠 때 공통이 흔들리지 않아야 한다");

    @ArchTest
    static final ArchRule 다른_업무는_service_와_domain_만_쓴다 = classes()
            .that(업무_클래스)
            .should(다른_업무의_공개_계층만_참조한다())
            .because("mapper 를 직접 부르면 그 업무의 service 에 있는 규칙을 건너뛴다");

    @ArchTest
    static final ArchRule 업무끼리_순환_참조하지_않는다 = slices()
            .matching(ROOT + ".(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule controller_는_mapper_를_직접_부르지_않는다 = noClasses()
            .that().resideInAPackage(ROOT + ".*.controller..")
            .should().dependOnClassesThat().resideInAPackage(ROOT + ".*.mapper..")
            .because("업무 규칙과 트랜잭션은 service 에 있다");

    @ArchTest
    static final ArchRule service_와_mapper_는_controller_를_참조하지_않는다 = noClasses()
            .that().resideInAnyPackage(ROOT + ".*.service..", ROOT + ".*.mapper..")
            .should().dependOnClassesThat().resideInAPackage(ROOT + ".*.controller..");

    private static ArchCondition<JavaClass> 다른_업무의_공개_계층만_참조한다() {
        return new ArchCondition<>("다른 업무는 " + OPEN_LAYERS + " 만 참조한다") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    if (업무_클래스.test(target) && !part(target, 0).equals(part(origin, 0))
                            && !OPEN_LAYERS.contains(part(target, 1))) {
                        events.add(SimpleConditionEvent.violated(origin, dependency.getDescription()));
                    }
                }
            }
        };
    }

    /** 0 = 업무, 1 = 계층. 없으면 빈 문자열. */
    private static String part(JavaClass type, int index) {
        String name = type.getPackageName();
        String[] parts = name.length() <= ROOT.length() ? new String[0] : name.substring(ROOT.length() + 1).split("\\.");
        return index < parts.length ? parts[index] : "";
    }
}
