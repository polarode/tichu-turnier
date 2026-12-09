package mittag.rebelprincess.infra.rest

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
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
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and records Rounds into Rebel Princess
 * Plays over MockMvc, then reads them back. Circles are created as the configured Owner. Player names are unique across the whole database,
 * so each test uses names and slugs of its own.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class RebelPrincessRoundIntegrationTest(
    @Autowired private val context: WebApplicationContext,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    private val owner: Cookie by lazy { mockMvc.ownerSession() }

    /** A Player of the test, with the id and name the responses carry. */
    private data class Seated(val id: String, val name: String)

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

    private fun addPlayer(slug: String, cookie: Cookie, prefix: String): Seated {
        val name = uniqueName(prefix)
        val id = mockMvc.perform(
            post("/api/circles/$slug/players")
                .cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"$name"}"""),
        ).andExpect(status().isCreated).andReturn().let { JsonPath.read<String>(it.response.contentAsString, "$.id") }
        return Seated(id, name)
    }

    /** Sends [request] with [session] as its cookie, when there is one, and the JSON [body] if given. */
    private fun send(request: MockHttpServletRequestBuilder, session: Cookie?, body: String? = null): ResultActions {
        request.apply { session?.let { cookie(it) } }
        body?.let { request.contentType(MediaType.APPLICATION_JSON).content(it) }
        return mockMvc.perform(request)
    }

    private fun playPath(slug: String): String = "/api/circles/$slug/rebel-princess/plays"

    /** The body of `POST .../rebel-princess/plays` for the Players of [seats] in order, then one Guest named [guest]. */
    private fun startBody(seats: List<Seated>, guest: String? = null): String {
        val playerSeats = seats.map { """{"playerId":"${it.id}"}""" }
        val guestSeats = guest?.let { listOf("""{"guestName":"$it"}""") }.orEmpty()
        return """{"seats":[${(playerSeats + guestSeats).joinToString(",")}]}"""
    }

    /** Starts a Play and returns its id, after checking it is answered 201. */
    private fun startPlayId(slug: String, session: Cookie?, body: String): String =
        send(post(playPath(slug)), session, body)
            .andExpect(status().isCreated)
            .andReturn()
            .let { JsonPath.read<String>(it.response.contentAsString, "$.playId") }

    private fun getPlay(slug: String, session: Cookie?, playId: String): ResultActions =
        send(get("${playPath(slug)}/$playId"), session)

    /** The body of `POST .../rounds`: the Round Card's name, the Beschiss mark if given, and the seats as given. */
    private fun roundBody(card: String, seats: List<String>, beschiss: Boolean? = null): String {
        val mark = if (beschiss == null) "" else ",\"beschiss\":$beschiss"
        return """{"card":"$card"$mark,"seats":[${seats.joinToString(",")}]}"""
    }

    private fun playerSeat(player: Seated, proposals: Int, princess: String? = null): String =
        """{"playerId":"${player.id}","proposals":$proposals${princess?.let { ""","princess":"$it"""" }.orEmpty()}}"""

    private fun guestSeat(name: String, proposals: Int): String = """{"guestName":"$name","proposals":$proposals}"""

    private fun recordRound(slug: String, session: Cookie?, playId: String, body: String): ResultActions =
        send(post("${playPath(slug)}/$playId/rounds"), session, body)

    @Test
    fun `two rounds recorded over http are read back in order, the second adds a guest at seat 3`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, "Anna")
        val ben = addPlayer(slug, cookie, "Ben")
        val cara = addPlayer(slug, cookie, "Cara")
        val playId = startPlayId(slug, cookie, startBody(listOf(anna, ben, cara)))

        recordRound(
            slug, cookie, playId,
            roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 2, "CINDERELLA"), playerSeat(ben, 10), playerSeat(cara, 2))),
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.rounds.length()").value(1))
            .andExpect(jsonPath("$.rounds[0].number").value(1))
            .andExpect(jsonPath("$.rounds[0].card").value("MASQUERADE_BALL"))
            .andExpect(jsonPath("$.rounds[0].seats[0].princess").value("CINDERELLA"))
            .andExpect(jsonPath("$.rounds[0].seats[1].princess").isEmpty)

        recordRound(
            slug, cookie, playId,
            roundBody(
                "MASQUERADE_BALL",
                listOf(playerSeat(anna, 3), playerSeat(ben, 4), playerSeat(cara, 5), guestSeat("Sam", 3)),
            ),
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.participants.length()").value(4))
            .andExpect(jsonPath("$.participants[3].guestName").value("Sam"))
            .andExpect(jsonPath("$.rounds.length()").value(2))

        getPlay(slug, cookie, playId)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rounds.length()").value(2))
            .andExpect(jsonPath("$.rounds[1].number").value(2))
            .andExpect(jsonPath("$.rounds[1].seats.length()").value(4))
            .andExpect(jsonPath("$.rounds[1].seats[3].seat").value(3))
            .andExpect(jsonPath("$.rounds[1].seats[3].proposals").value(3))
            .andExpect(jsonPath("$.totals[0].total").value(5))
            .andExpect(jsonPath("$.totals[0].average").value(2.5))
            .andExpect(jsonPath("$.totals[0].roundsPlayed").value(2))
            .andExpect(jsonPath("$.totals[3].roundsPlayed").value(1))
            .andExpect(jsonPath("$.totals[3].average").value(3.0))
    }

    @Test
    fun `a round posted as Beschiss reads back marked, and one posted without the field reads back unmarked`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, "Nora")
        val ben = addPlayer(slug, cookie, "Odin")
        val cara = addPlayer(slug, cookie, "Pia")
        val playId = startPlayId(slug, cookie, startBody(listOf(anna, ben, cara)))

        recordRound(
            slug, cookie, playId,
            roundBody(
                "MASQUERADE_BALL",
                listOf(playerSeat(anna, 2), playerSeat(ben, 10), playerSeat(cara, 2)),
                beschiss = true,
            ),
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.rounds[0].beschiss").value(true))

        // A client that does not send the flag yet records a Round that is not flagged.
        recordRound(
            slug, cookie, playId,
            roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 3), playerSeat(ben, 6), playerSeat(cara, 5))),
        )
            .andExpect(status().isCreated)

        getPlay(slug, cookie, playId)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rounds[0].beschiss").value(true))
            .andExpect(jsonPath("$.rounds[1].beschiss").value(false))
            .andExpect(jsonPath("$.totals[0].total").value(5))
    }

    @Test
    fun `a sum past the round card's total is refused as game invalid on the proposals field`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, "Eva")
        val ben = addPlayer(slug, cookie, "Finn")
        val cara = addPlayer(slug, cookie, "Gina")
        val playId = startPlayId(slug, cookie, startBody(listOf(anna, ben, cara)))

        recordRound(
            slug, cookie, playId,
            roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 2), playerSeat(ben, 10), playerSeat(cara, 5))),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("GAME_INVALID"))
            .andExpect(jsonPath("$.field").value("proposals"))
        getPlay(slug, cookie, playId).andExpect(jsonPath("$.rounds.length()").value(0))
    }

    @Test
    fun `the same person twice in a round is refused as an invalid line-up`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, "Hana")
        val ben = addPlayer(slug, cookie, "Ivo")
        val cara = addPlayer(slug, cookie, "Jule")
        val playId = startPlayId(slug, cookie, startBody(listOf(anna, ben, cara)))

        recordRound(
            slug, cookie, playId,
            roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 2), playerSeat(anna, 10), playerSeat(cara, 2))),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_LINE_UP"))
            .andExpect(jsonPath("$.field").value("seats"))
    }

    @Test
    fun `an unknown round card is refused as invalid input`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, "Kira")
        val ben = addPlayer(slug, cookie, "Lenz")
        val cara = addPlayer(slug, cookie, "Mona")
        val playId = startPlayId(slug, cookie, startBody(listOf(anna, ben, cara)))

        recordRound(
            slug, cookie, playId,
            roundBody("NO_SUCH_CARD", listOf(playerSeat(anna, 2), playerSeat(ben, 10), playerSeat(cara, 2))),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
    }
}
