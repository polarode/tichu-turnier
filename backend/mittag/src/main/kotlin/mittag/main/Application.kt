package mittag.main

import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Configuration

/**
 * Composition root. Configurations are added with `@Import` as they arrive, one
 * explicit list here, so wiring stays visible in one place and beans are declared
 * in `*Configuration` classes rather than discovered by `@ComponentScan`.
 *
 * `@EnableAutoConfiguration` gives us Spring Boot's web, Jackson, JPA and Flyway
 * setup. There is no security starter yet, so no auto-configuration is excluded.
 */
@Configuration
@EnableAutoConfiguration
class Application

fun main(args: Array<String>) {
    runApplication<Application>(*args)
}
