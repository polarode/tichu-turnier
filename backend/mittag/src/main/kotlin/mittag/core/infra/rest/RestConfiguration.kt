package mittag.core.infra.rest

import auth.SessionCookieFactory
import mittag.core.application.api.CreateCircle
import mittag.core.application.api.ListCircles
import mittag.core.application.api.LoginAccount
import mittag.core.application.api.LogoutAccount
import mittag.core.application.api.RenameCircle
import mittag.core.application.api.SetSharedLoginPassword
import mittag.core.application.api.ViewCircle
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
    fun circleController(
        listCircles: ListCircles,
        createCircle: CreateCircle,
        viewCircle: ViewCircle,
        renameCircle: RenameCircle,
        setSharedLoginPassword: SetSharedLoginPassword,
    ): CircleController = CircleController(listCircles, createCircle, viewCircle, renameCircle, setSharedLoginPassword)

    @Bean
    fun webControllerAdvice(): WebControllerAdvice = WebControllerAdvice()
}
