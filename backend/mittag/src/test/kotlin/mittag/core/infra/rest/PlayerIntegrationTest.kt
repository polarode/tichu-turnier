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
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/**
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and drives the Player
 * endpoints over MockMvc. Circles are created as the configured Owner; the Shared Login sessions are logged in
 * as a table guest would. Player names are unique across the whole database, which every test in the JVM
 * shares, so each test uses names of its own.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class PlayerIntegrationTest(
    @Autowired private val context: WebApplicationContext,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    private val owner: Cookie by lazy { mockMvc.ownerSession() }

    private fun uniqueSlug(): String = "c-${UUID.randomUUID().toString().take(12)}"

    private fun createCircle(slug: String): String {
        mockMvc.perform(
            post("/api/circles")
                .cookie(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Lunch Crew","slug":"$slug","password":"$PASSWORD"}"""),
        ).andExpect(status().isCreated)
        return slug
    }

    private fun addPlayer(slug: String, cookie: Cookie, name: String?): ResultActions {
        val body = if (name == null) "{}" else """{"name":"$name"}"""
        return mockMvc.perform(
            post("/api/circles/$slug/players")
                .cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body),
        )
    }

    private fun listPlayers(slug: String, cookie: Cookie): ResultActions =
        mockMvc.perform(get("/api/circles/$slug/players").cookie(cookie))

    private fun ResultActions.idOfPlayer(): String =
        JsonPath.read<String>(andReturn().response.contentAsString, "$.id")

    @Test
    fun `a shared login adds a player under its normalized name, answering 201 with id and name`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        addPlayer(slug, cookie, "  Tom   Kraus ")
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").isNotEmpty)
            .andExpect(jsonPath("$.name").value("Tom Kraus"))
    }

    @Test
    fun `a shared login lists the circle's players sorted by name`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val lenaId = addPlayer(slug, cookie, "Lena Vogt").andExpect(status().isCreated).idOfPlayer()
        val bertId = addPlayer(slug, cookie, "bert Lange").andExpect(status().isCreated).idOfPlayer()

        listPlayers(slug, cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.players.length()").value(2))
            .andExpect(jsonPath("$.players[0].id").value(bertId))
            .andExpect(jsonPath("$.players[0].name").value("bert Lange"))
            .andExpect(jsonPath("$.players[1].id").value(lenaId))
            .andExpect(jsonPath("$.players[1].name").value("Lena Vogt"))
    }

    @Test
    fun `the owner adds a player to a circle and lists it`() {
        val slug = createCircle(uniqueSlug())

        val id = addPlayer(slug, owner, "Owen Marsh").andExpect(status().isCreated).idOfPlayer()

        listPlayers(slug, owner)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.players[0].id").value(id))
            .andExpect(jsonPath("$.players[0].name").value("Owen Marsh"))
    }

    @Test
    fun `without a session the players route answers 401 unauthenticated`() {
        val slug = createCircle(uniqueSlug())

        mockMvc.perform(get("/api/circles/$slug/players"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
        mockMvc.perform(post("/api/circles/$slug/players").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `a shared login of another circle answers 403 forbidden on both routes`() {
        val slug = createCircle(uniqueSlug())
        val otherSlug = createCircle(uniqueSlug())
        val otherCookie = mockMvc.circleSession(otherSlug, PASSWORD)

        listPlayers(slug, otherCookie)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        addPlayer(slug, otherCookie, "Mara Ilse")
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
    }

    @Test
    fun `an unknown slug answers 404 not found for the owner`() {
        val slug = uniqueSlug()

        listPlayers(slug, owner)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
        addPlayer(slug, owner, "Nils Brandt")
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
    }

    @Test
    fun `a name taken in another circle, in other case and spacing, answers 409 at the name field`() {
        val slug = createCircle(uniqueSlug())
        val otherSlug = createCircle(uniqueSlug())
        addPlayer(slug, mockMvc.circleSession(slug, PASSWORD), "Mia Roth").andExpect(status().isCreated)

        addPlayer(otherSlug, owner, "  mia   ROTH ")
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("PLAYER_NAME_TAKEN"))
            .andExpect(jsonPath("$.field").value("name"))
    }

    @Test
    fun `a missing name answers 400 invalid input at the name field`() {
        val slug = createCircle(uniqueSlug())

        addPlayer(slug, owner, name = null)
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
            .andExpect(jsonPath("$.field").value("name"))
    }

    @Test
    fun `a name of 41 characters answers 400 invalid input at the name field`() {
        val slug = createCircle(uniqueSlug())

        addPlayer(slug, owner, "A".repeat(41))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
            .andExpect(jsonPath("$.field").value("name"))
    }
}
