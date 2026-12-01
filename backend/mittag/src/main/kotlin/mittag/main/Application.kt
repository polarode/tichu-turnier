package mittag.main

import mittag.core.application.usecase.UseCaseConfiguration
import mittag.core.infra.persistence.PersistenceConfiguration
import mittag.core.infra.rest.RestConfiguration
import mittag.core.infra.security.SecurityConfiguration
import mittag.rebelprincess.application.usecase.RebelPrincessUseCaseConfiguration
import mittag.rebelprincess.infra.persistence.RebelPrincessPersistenceConfiguration
import mittag.rebelprincess.infra.rest.RebelPrincessRestConfiguration
import mittag.tichu.application.usecase.TichuUseCaseConfiguration
import mittag.tichu.infra.persistence.TichuPersistenceConfiguration
import mittag.tichu.infra.rest.TichuRestConfiguration
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.runApplication
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import

/**
 * Composition root. Configurations are added with `@Import` as they arrive, one explicit list
 * here, so wiring stays visible in one place and beans are declared in `*Configuration` classes
 * rather than discovered by `@ComponentScan`.
 *
 * `@EnableAutoConfiguration` gives us Spring Boot's web, Jackson, JPA and Flyway setup. The default
 * in-memory `UserDetailsService` is excluded, because authentication is backed by our own account
 * sessions, not Spring Security's user store.
 */
@Configuration
@EnableAutoConfiguration(exclude = [UserDetailsServiceAutoConfiguration::class])
@Import(
    UseCaseConfiguration::class,
    PersistenceConfiguration::class,
    SecurityConfiguration::class,
    RestConfiguration::class,
    BootstrapConfiguration::class,
    TichuUseCaseConfiguration::class,
    TichuPersistenceConfiguration::class,
    TichuRestConfiguration::class,
    RebelPrincessUseCaseConfiguration::class,
    RebelPrincessPersistenceConfiguration::class,
    RebelPrincessRestConfiguration::class,
)
class Application

fun main(args: Array<String>) {
    runApplication<Application>(*args)
}
