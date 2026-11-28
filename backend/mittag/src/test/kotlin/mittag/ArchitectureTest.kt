package mittag

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.junit.AnalyzeClasses
import com.tngtech.archunit.junit.ArchTest
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses

/**
 * Enforces the package boundaries of mittag ADR 0003: `mittag.core` depends on no other
 * mittag package, and each game package (`mittag.<game>`) depends only on core and on itself.
 */
@AnalyzeClasses(packages = ["mittag"], importOptions = [ImportOption.DoNotIncludeTests::class])
class ArchitectureTest {

    companion object {
        private const val CORE = "core"

        private val mittagClasses: DescribedPredicate<JavaClass> = resideInAPackage("mittag..")
        private val coreClasses: DescribedPredicate<JavaClass> = resideInAPackage("mittag.$CORE..")
        private val gameClasses: DescribedPredicate<JavaClass> = mittagClasses
            .and(coreClasses.negate())
            .and(resideInAPackage("mittag.main..").negate())

        // The second package segment: mittag.tichu.domain -> "tichu", mittag.core.domain -> "core".
        private fun topPackageOf(clazz: JavaClass): String? = clazz.packageName.split('.').getOrNull(1)

        private val onlyCoreOrOwnGame = object : ArchCondition<JavaClass>(
            "only depend on mittag.core or on their own game package",
        ) {
            override fun check(item: JavaClass, events: ConditionEvents) {
                val ownGame = topPackageOf(item)
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .filter { mittagClasses.test(it) }
                    .filterNot { target ->
                        val top = topPackageOf(target)
                        top == CORE || (top != null && top == ownGame)
                    }
                    .forEach { target ->
                        events.add(SimpleConditionEvent.violated(item, "${item.name} depends on ${target.name}"))
                    }
            }
        }

        // Neither rule matches any class yet: mittag main has only mittag.main.Application.
        // Core and game packages arrive with M4/M5, and the rules start biting then.
        @JvmField
        @ArchTest
        val `core depends on no other mittag package`: ArchRule = noClasses()
            .that(coreClasses)
            .should().dependOnClassesThat(mittagClasses.and(coreClasses.negate()))
            .allowEmptyShould(true)

        @JvmField
        @ArchTest
        val `game packages depend only on core and their own game package`: ArchRule = classes()
            .that(gameClasses)
            .should(onlyCoreOrOwnGame)
            .allowEmptyShould(true)
    }
}
