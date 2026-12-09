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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/**
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and corrects and deletes Rounds of Rebel
 * Princess Plays over MockMvc, reading the Play back after each change. Circles are created as the configured Owner. Player names are unique across the whole database,
 * so each test uses names and slugs of its own.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class CorrectAndDeleteRebelPrincessRoundIntegrationTest(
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

    private fun recordRound(slug: String, session: Cookie?, playId: String, body: String): ResultActions =
        send(post("${playPath(slug)}/$playId/rounds"), session, body)

    private fun correctRound(slug: String, session: Cookie?, playId: String, number: Int, body: String): ResultActions =
        send(put("${playPath(slug)}/$playId/rounds/$number"), session, body)

    private fun deleteRound(slug: String, session: Cookie?, playId: String, number: Int): ResultActions =
        send(delete("${playPath(slug)}/$playId/rounds/$number"), session)

    /** A Play of three players with three Masquerade Ball Rounds: 14, 14 and 14 Proposals, all different in their seats. */
    private fun threeRounds(slug: String, cookie: Cookie): Pair<String, Triple<Seated, Seated, Seated>> {
        val anna = addPlayer(slug, cookie, "Anna")
        val ben = addPlayer(slug, cookie, "Ben")
        val cara = addPlayer(slug, cookie, "Cara")
        val playId = startPlayId(slug, cookie, startBody(listOf(anna, ben, cara)))
        recordRound(slug, cookie, playId, roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 2), playerSeat(ben, 10), playerSeat(cara, 2))))
            .andExpect(status().isCreated)
        recordRound(slug, cookie, playId, roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 4), playerSeat(ben, 4), playerSeat(cara, 6))))
            .andExpect(status().isCreated)
        recordRound(slug, cookie, playId, roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 1), playerSeat(ben, 1), playerSeat(cara, 12))))
            .andExpect(status().isCreated)
        return playId to Triple(anna, ben, cara)
    }

    @Test
    fun `correcting round two over http is read back with the new proposals and keeps its number`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val (playId, players) = threeRounds(slug, cookie)
        val (anna, ben, cara) = players

        correctRound(
            slug, cookie, playId, 2,
            roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 5), playerSeat(ben, 4), playerSeat(cara, 5))),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rounds.length()").value(3))
            .andExpect(jsonPath("$.rounds[1].number").value(2))
            .andExpect(jsonPath("$.rounds[1].seats[0].proposals").value(5))

        getPlay(slug, cookie, playId)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rounds.length()").value(3))
            .andExpect(jsonPath("$.rounds[1].seats[0].proposals").value(5))
            .andExpect(jsonPath("$.rounds[1].seats[2].proposals").value(5))
            .andExpect(jsonPath("$.rounds[2].seats[2].proposals").value(12))
            .andExpect(jsonPath("$.totals[0].total").value(8))
            .andExpect(jsonPath("$.totals[0].roundsPlayed").value(3))
    }

    @Test
    fun `a round corrected as Beschiss stays marked through a body that names no mark, and false clears it`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val (playId, players) = threeRounds(slug, cookie)
        val (anna, ben, cara) = players
        val seats = listOf(playerSeat(anna, 4), playerSeat(ben, 4), playerSeat(cara, 6))

        correctRound(slug, cookie, playId, 2, roundBody("MASQUERADE_BALL", seats, beschiss = true))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rounds[1].beschiss").value(true))
            .andExpect(jsonPath("$.rounds[0].beschiss").value(false))

        // A client that does not know the flag sends none: the mark it cannot see stays.
        correctRound(slug, cookie, playId, 2, roundBody("MASQUERADE_BALL", seats))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rounds[1].beschiss").value(true))

        correctRound(slug, cookie, playId, 2, roundBody("MASQUERADE_BALL", seats, beschiss = false))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rounds[1].beschiss").value(false))

        getPlay(slug, cookie, playId)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rounds[1].number").value(2))
            .andExpect(jsonPath("$.rounds[1].beschiss").value(false))
            // The mark carries no scoring consequence: Ben's rounds still add up to 10 + 4 + 1.
            .andExpect(jsonPath("$.totals[1].total").value(15))
    }

    @Test
    fun `deleting round one renumbers the later rounds to one and two with their contents`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val (playId, _) = threeRounds(slug, cookie)

        deleteRound(slug, cookie, playId, 1)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rounds.length()").value(2))

        getPlay(slug, cookie, playId)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rounds.length()").value(2))
            .andExpect(jsonPath("$.rounds[0].number").value(1))
            .andExpect(jsonPath("$.rounds[0].seats[0].proposals").value(4))
            .andExpect(jsonPath("$.rounds[0].seats[2].proposals").value(6))
            .andExpect(jsonPath("$.rounds[1].number").value(2))
            .andExpect(jsonPath("$.rounds[1].seats[2].proposals").value(12))
    }

    @Test
    fun `correcting or deleting a round number that does not exist answers 404 not found`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val (playId, players) = threeRounds(slug, cookie)
        val (anna, ben, cara) = players

        deleteRound(slug, cookie, playId, 9)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
        correctRound(
            slug, cookie, playId, 9,
            roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 2), playerSeat(ben, 10), playerSeat(cara, 2))),
        )
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
        getPlay(slug, cookie, playId).andExpect(jsonPath("$.rounds.length()").value(3))
    }
}
