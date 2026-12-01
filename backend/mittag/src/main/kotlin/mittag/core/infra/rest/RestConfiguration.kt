package mittag.core.infra.rest

import auth.SessionCookieFactory
import mittag.core.application.api.AddPlayer
import mittag.core.application.api.CreateCircle
import mittag.core.application.api.GetLatestPlay
import mittag.core.application.api.GetRecentPlays
import mittag.core.application.api.GetRunningPlays
import mittag.core.application.api.ListCircles
import mittag.core.application.api.ListPlayers
import mittag.core.application.api.LoginAccount
import mittag.core.application.api.LoginToCircle
import mittag.core.application.api.LogoutAccount
import mittag.core.application.api.LogoutFromCircle
import mittag.core.application.api.RenameCircle
import mittag.core.application.api.SetSharedLoginPassword
import mittag.core.application.api.ViewCircle
import mittag.core.infra.security.CircleSessionCookies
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
        loginToCircle: LoginToCircle,
        logoutFromCircle: LogoutFromCircle,
        circleSessionCookies: CircleSessionCookies,
    ): CircleController = CircleController(
        listCircles,
        createCircle,
        viewCircle,
        renameCircle,
        setSharedLoginPassword,
        loginToCircle,
        logoutFromCircle,
        circleSessionCookies,
    )

    @Bean
    fun playerController(
        listPlayers: ListPlayers,
        addPlayer: AddPlayer,
    ): PlayerController = PlayerController(listPlayers, addPlayer)

    @Bean
    fun playController(
        getLatestPlay: GetLatestPlay,
        getRecentPlays: GetRecentPlays,
        getRunningPlays: GetRunningPlays,
    ): PlayController = PlayController(getLatestPlay, getRecentPlays, getRunningPlays)

    @Bean
    fun webControllerAdvice(): WebControllerAdvice = WebControllerAdvice()
}
