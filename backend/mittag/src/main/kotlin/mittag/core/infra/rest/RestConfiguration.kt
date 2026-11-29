package mittag.core.infra.rest

import auth.SessionCookieFactory
import mittag.core.application.api.LoginAccount
import mittag.core.application.api.LogoutAccount
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** The only place driving adapters are turned into beans. */
@Configuration
class RestConfiguration {

    @Bean
    fun authController(
        loginAccount: LoginAccount,
        logoutAccount: LogoutAccount,
        accountSessionCookieFactory: SessionCookieFactory,
    ): AuthController = AuthController(loginAccount, logoutAccount, accountSessionCookieFactory)

    @Bean
    fun webControllerAdvice(): WebControllerAdvice = WebControllerAdvice()
}
