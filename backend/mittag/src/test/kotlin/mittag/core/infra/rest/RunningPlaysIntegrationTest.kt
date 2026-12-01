package mittag.core.infra.rest

import com.jayway.jsonpath.JsonPath
import jakarta.servlet.http.Cookie
import mittag.core.domain.CircleId
import mittag.core.domain.GuestParticipant
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerParticipant
import mittag.main.Application
import mittag.testsupport.OWNER_EMAIL_PROPERTY
import mittag.testsupport.OWNER_HASH_PROPERTY
import mittag.testsupport.PostgresBackedIntegrationTest
import mittag.testsupport.circleSession
import mittag.testsupport.ownerSession
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.test.assertFalse

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/**
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and reads the Circle's running
 * Plays over MockMvc. Standalone Games are finished when recorded, so a Circle of them has none running. A running Play
 * cannot be created over HTTP yet, so one test saves it through the [PlayRepository] bean. Names are unique across the
 * whole database, so each test uses its own.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class RunningPlaysIntegrationTest(
    @Autowired private val context: WebApplicationContext,
    @Autowired private val plays: PlayRepository,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    private val owner: Cookie by lazy { mockMvc.ownerSession() }

    private fun uniqueSlug(): String = "c-${UUID.randomUUID().toString().take(12)}"

    private fun uniqueName(prefix: String): String = "$prefix ${UUID.randomUUID().toString().take(8)}"

    private fun createCircle(slug: String): String {
        mockMvc.perform(
            post("/api/circles")
                .cookie(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Lunch Crew","slug":"$slug","password":"$PASSWORD"}"""),
        ).andExpect(status().isCreated)
        return slug
    }

    private fun addPlayer(slug: String, cookie: Cookie, name: String): String =
        mockMvc.perform(
            post("/api/circles/$slug/players")
                .cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"$name"}"""),
        ).andExpect(status().isCreated).andReturn().let { JsonPath.read<String>(it.response.contentAsString, "$.id") }

    private fun recordStandaloneGame(slug: String, cookie: Cookie, anna: String) {
        val body = """{"beschiss":false,"teams":[
          {"baseScore":60,"seats":[
            {"playerId":"$anna","position":1,"call":"NONE","bombs":0},
            {"guestName":"Sam","position":4,"call":"NONE","bombs":0}]},
          {"baseScore":40,"seats":[
            {"guestName":"Ben","position":2,"call":"NONE","bombs":0},
            {"guestName":"Dora","position":3,"call":"NONE","bombs":0}]}]}"""
        mockMvc.perform(
            post("/api/circles/$slug/tichu/games")
                .cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body),
        ).andExpect(status().isCreated)
    }

    private fun runningPlays(slug: String, cookie: Cookie?): ResultActions {
        val request = get("/api/circles/$slug/plays/running")
        return mockMvc.perform(cookie?.let { request.cookie(it) } ?: request)
    }

    private fun recentPlays(slug: String, cookie: Cookie): ResultActions =
        mockMvc.perform(get("/api/circles/$slug/plays/recent").cookie(cookie))

    @Test
    fun `a circle whose plays are all standalone games lists no running plays`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        recordStandaloneGame(slug, cookie, addPlayer(slug, cookie, uniqueName("Anna")))

        runningPlays(slug, cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(0))
    }

    @Test
    fun `a running play lists with its seats and leaves the recent list`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val annaName = uniqueName("Anna")
        val anna = addPlayer(slug, cookie, annaName)
        val circleId = CircleId(JsonPath.read<String>(circleIdOf(slug), "$.id"))
        val playId = PlayId(UUID.randomUUID().toString())
        val now = Instant.now().truncatedTo(ChronoUnit.MICROS)
        plays.save(
            Play(
                id = playId,
                circleId = circleId,
                gameType = "SKAT",
                startedAt = now,
                lastActivityAt = now,
                finishedAt = null,
                participants = listOf(PlayerParticipant(0, PlayerId(anna)), GuestParticipant(1, "Sam")),
            ),
        )

        runningPlays(slug, cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].playId").value(playId.value))
            .andExpect(jsonPath("$[0].gameType").value("SKAT"))
            .andExpect(jsonPath("$[0].participants[0].name").value(annaName))
            .andExpect(jsonPath("$[0].participants[1].guestName").value("Sam"))
            .andExpect(jsonPath("$[0].details").isEmpty)

        val recent = recentPlays(slug, cookie).andExpect(status().isOk).andReturn().response.contentAsString
        val recentIds: List<String> = JsonPath.read(recent, "$[*].playId")
        assertFalse(recentIds.contains(playId.value), "a running Play is not in the recent list")
    }

    @Test
    fun `without a session the running plays route answers 401 unauthenticated`() {
        val slug = createCircle(uniqueSlug())

        runningPlays(slug, cookie = null)
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `a shared login of another circle answers 403 forbidden`() {
        val slug = createCircle(uniqueSlug())
        val otherSlug = createCircle(uniqueSlug())
        val otherCookie = mockMvc.circleSession(otherSlug, PASSWORD)

        runningPlays(slug, otherCookie)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
    }

    private fun circleIdOf(slug: String): String =
        mockMvc.perform(get("/api/circles/$slug").cookie(owner))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
}
