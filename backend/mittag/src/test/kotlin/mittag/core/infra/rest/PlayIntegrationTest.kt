package mittag.core.infra.rest

import com.jayway.jsonpath.JsonPath
import jakarta.servlet.http.Cookie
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
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/**
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and reads the latest Play of a
 * Game Type over MockMvc. The Plays are seeded by recording Tichu Games through the game endpoint, as a table would.
 * Player names are unique across the whole database, which every test in the JVM shares, so each test uses names
 * and slugs of its own.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class PlayIntegrationTest(
    @Autowired private val context: WebApplicationContext,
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

    private fun recordGame(slug: String, cookie: Cookie, body: String): ResultActions = mockMvc.perform(
        post("/api/circles/$slug/tichu/games")
            .cookie(cookie)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body),
    )

    private fun latestPlay(slug: String, cookie: Cookie?, query: String = "?gameType=TICHU"): ResultActions {
        val request = get("/api/circles/$slug/plays/latest$query")
        return mockMvc.perform(cookie?.let { request.cookie(it) } ?: request)
    }

    /** Team 1 is a Player and a Guest (seats 0 and 1), team 2 a Player and a Guest (seats 2 and 3). */
    private fun game(annaId: String, benId: String, guestA: String, guestB: String): String = """
        {"beschiss":false,"teams":[
          {"baseScore":60,"seats":[
            {"playerId":"$annaId","position":1,"call":"SMALL","bombs":0},
            {"guestName":"$guestA","position":4,"call":"NONE","bombs":0}]},
          {"baseScore":40,"seats":[
            {"playerId":"$benId","position":2,"call":"NONE","bombs":0},
            {"guestName":"$guestB","position":3,"call":"NONE","bombs":0}]}]}
    """.trimIndent()

    @Test
    fun `a shared login reads the latest tichu play with its seats in order, names and guest names`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = uniqueName("Anna")
        val ben = uniqueName("Ben")
        val annaId = addPlayer(slug, cookie, anna)
        val benId = addPlayer(slug, cookie, ben)
        val recorded = recordGame(slug, cookie, game(annaId, benId, "Sam", "Dora"))
            .andExpect(status().isCreated)
            .andReturn()
        val playId = JsonPath.read<String>(recorded.response.contentAsString, "$.playId")
        val startedAt = JsonPath.read<String>(recorded.response.contentAsString, "$.startedAt")

        latestPlay(slug, cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.playId").value(playId))
            .andExpect(jsonPath("$.startedAt").value(startedAt))
            .andExpect(jsonPath("$.participants.length()").value(4))
            .andExpect(jsonPath("$.participants[0].seat").value(0))
            .andExpect(jsonPath("$.participants[0].playerId").value(annaId))
            .andExpect(jsonPath("$.participants[0].name").value(anna))
            .andExpect(jsonPath("$.participants[0].guestName").isEmpty)
            .andExpect(jsonPath("$.participants[1].seat").value(1))
            .andExpect(jsonPath("$.participants[1].playerId").isEmpty)
            .andExpect(jsonPath("$.participants[1].name").isEmpty)
            .andExpect(jsonPath("$.participants[1].guestName").value("Sam"))
            .andExpect(jsonPath("$.participants[2].seat").value(2))
            .andExpect(jsonPath("$.participants[2].playerId").value(benId))
            .andExpect(jsonPath("$.participants[2].name").value(ben))
            .andExpect(jsonPath("$.participants[3].seat").value(3))
            .andExpect(jsonPath("$.participants[3].guestName").value("Dora"))
    }

    @Test
    fun `the later of two recorded tichu games is the latest play`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val annaId = addPlayer(slug, cookie, uniqueName("Anna"))
        val benId = addPlayer(slug, cookie, uniqueName("Ben"))
        recordGame(slug, cookie, game(annaId, benId, "Sam", "Dora")).andExpect(status().isCreated)
        val later = recordGame(slug, cookie, game(annaId, benId, "Lea", "Max"))
            .andExpect(status().isCreated)
            .andReturn()
        val laterPlayId = JsonPath.read<String>(later.response.contentAsString, "$.playId")

        latestPlay(slug, cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.playId").value(laterPlayId))
            .andExpect(jsonPath("$.participants[1].guestName").value("Lea"))
            .andExpect(jsonPath("$.participants[3].guestName").value("Max"))
    }

    @Test
    fun `a circle without a tichu play answers 204 with an empty body`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        latestPlay(slug, cookie)
            .andExpect(status().isNoContent)
            .andExpect(content().string(""))
    }

    @Test
    fun `an unregistered game type answers 400 invalid input on the game type field`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        latestPlay(slug, cookie, query = "?gameType=FOO")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
            .andExpect(jsonPath("$.field").value("gameType"))
    }

    @Test
    fun `a missing game type answers 400 invalid input on the game type field`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        latestPlay(slug, cookie, query = "")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
            .andExpect(jsonPath("$.field").value("gameType"))
    }

    @Test
    fun `without a session the latest play route answers 401 unauthenticated`() {
        val slug = createCircle(uniqueSlug())

        latestPlay(slug, cookie = null)
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `a shared login of another circle answers 403 forbidden`() {
        val slug = createCircle(uniqueSlug())
        val otherSlug = createCircle(uniqueSlug())
        val otherCookie = mockMvc.circleSession(otherSlug, PASSWORD)

        latestPlay(slug, otherCookie)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
    }

    @Test
    fun `the owner reads the latest play of any circle`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val annaId = addPlayer(slug, cookie, uniqueName("Anna"))
        val benId = addPlayer(slug, cookie, uniqueName("Ben"))
        recordGame(slug, cookie, game(annaId, benId, "Sam", "Dora")).andExpect(status().isCreated)

        latestPlay(slug, owner)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.participants.length()").value(4))
    }
}
