package mittag.tichu.infra.rest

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
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/**
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and plays Tichu Matches over the
 * match endpoints with MockMvc, next to the Standalone Game endpoint. Circles are created as the configured Owner.
 * Player names are unique across the whole database, which every test in the JVM shares, so each test uses names and
 * slugs of its own.
 *
 * Every Game in these tests is four seats with no calls and no bombs: seats 0 and 1 (Side 0) finish 1st and 4th, seats
 * 2 and 3 (Side 1) finish 2nd and 3rd, so the Game's base scores are its Game Scores. A Side's base score is the one
 * given, the other Side has 100 minus it.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class TichuMatchIntegrationTest(
    @Autowired private val context: WebApplicationContext,
    @Autowired private val jdbc: JdbcTemplate,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    private val owner: Cookie by lazy { mockMvc.ownerSession() }

    /** A Player of the test, with the id and name the responses carry. */
    private data class Seated(val id: String, val name: String)

    /** The four Players at the table, and a fifth who substitutes for [dan] in one Game. */
    private class Table(val anna: Seated, val ben: Seated, val cara: Seated, val dan: Seated, val eva: Seated)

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

    private fun table(slug: String, cookie: Cookie): Table = Table(
        anna = addPlayer(slug, cookie, "Anna"),
        ben = addPlayer(slug, cookie, "Ben"),
        cara = addPlayer(slug, cookie, "Cara"),
        dan = addPlayer(slug, cookie, "Dan"),
        eva = addPlayer(slug, cookie, "Eva"),
    )

    /** Sends [request] with [session] as its cookie, when there is one, and the JSON [body] if given. */
    private fun send(request: MockHttpServletRequestBuilder, session: Cookie?, body: String? = null): ResultActions {
        request.apply { session?.let { cookie(it) } }
        body?.let { request.contentType(MediaType.APPLICATION_JSON).content(it) }
        return mockMvc.perform(request)
    }

    private fun matchPath(slug: String): String = "/api/circles/$slug/tichu/matches"

    /** The body of `POST .../tichu/matches` for a Match to [target] with the four Players of [seats] in order. */
    private fun matchBody(target: Int, seats: List<Seated>): String {
        val seatJson = seats.joinToString(",") { """{"playerId":"${it.id}"}""" }
        return """{"target":$target,"seats":[$seatJson]}"""
    }

    private fun createMatch(slug: String, session: Cookie?, body: String): ResultActions =
        send(post(matchPath(slug)), session, body)

    /** Creates a Match and returns its Play id, after checking it is answered 201. */
    private fun createMatchId(slug: String, session: Cookie, target: Int, seats: List<Seated>): String =
        createMatch(slug, session, matchBody(target, seats))
            .andExpect(status().isCreated)
            .andReturn()
            .let { JsonPath.read<String>(it.response.contentAsString, "$.playId") }

    /**
     * One Game of a Match: Side 0 (seats 0 and 1) with [side0Base] and Side 1 (seats 2 and 3) with the rest, no calls,
     * no bombs. The four seats are given in seat order.
     */
    private fun matchGame(side0Base: Int, seat0: Seated, seat1: Seated, seat2: Seated, seat3: Seated): String = """
        {"beschiss":false,"teams":[
          {"baseScore":$side0Base,"seats":[
            {"playerId":"${seat0.id}","position":1,"call":"NONE","bombs":0},
            {"playerId":"${seat1.id}","position":4,"call":"NONE","bombs":0}]},
          {"baseScore":${100 - side0Base},"seats":[
            {"playerId":"${seat2.id}","position":2,"call":"NONE","bombs":0},
            {"playerId":"${seat3.id}","position":3,"call":"NONE","bombs":0}]}]}
    """.trimIndent()

    private fun recordMatchGame(slug: String, session: Cookie?, playId: String, body: String): ResultActions =
        send(post("${matchPath(slug)}/$playId/games"), session, body)

    /** The Match's own action route: `abandon`, `draw` or `reopen`. */
    private fun matchAction(slug: String, session: Cookie?, playId: String, action: String): ResultActions =
        send(post("${matchPath(slug)}/$playId/$action"), session)

    private fun getMatch(slug: String, session: Cookie?, playId: String): ResultActions =
        send(get("${matchPath(slug)}/$playId"), session)

    private fun getPlays(slug: String, session: Cookie?, list: String): ResultActions =
        send(get("/api/circles/$slug/plays/$list"), session)

    /** The Play ids of a list response: `GET .../plays/recent` or `running`. */
    private fun playIdsOf(list: ResultActions): List<String> {
        val body = list.andExpect(status().isOk).andReturn().response.contentAsString
        return JsonPath.read(body, "$[*].playId")
    }

    private fun ResultActions.expectTotals(side0: Int, side1: Int): ResultActions = this
        .andExpect(jsonPath("$.totals[0]").value(side0))
        .andExpect(jsonPath("$.totals[1]").value(side1))

    /** Counts the Plays of a Circle. */
    private fun countPlays(slug: String): Int = jdbc.queryForObject(
        "select count(*) from plays p join circles c on c.id = p.circle_id where c.slug = ?",
        Int::class.java,
        slug,
    )!!

    @Test
    fun `a match to 500 with a substitute runs, is won by side 1 and then lists as a finished match`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 500, listOf(t.anna, t.ben, t.cara, t.dan))

        // Created: running, listed as running with its match details, not yet recent.
        assertTrue(matchId in playIdsOf(getPlays(slug, cookie, "running")))
        getPlays(slug, cookie, "running")
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.kind").value("MATCH"))
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.status").value("RUNNING"))
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.gameCount").value(0))
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.totals[0]").value(0))
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.totals[1]").value(0))
        assertFalse(matchId in playIdsOf(getPlays(slug, cookie, "recent")))

        // Games 1 to 4 of Anna, Ben, Cara and Dan. Side 1 (Cara and Dan) gets the points in the end.
        recordMatchGame(slug, cookie, matchId, matchGame(0, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .expectTotals(0, 100)
        recordMatchGame(slug, cookie, matchId, matchGame(0, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .expectTotals(0, 200)
        recordMatchGame(slug, cookie, matchId, matchGame(50, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .expectTotals(50, 250)
        recordMatchGame(slug, cookie, matchId, matchGame(0, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .expectTotals(50, 350)

        // Game 5: Eva sits in Dan's seat, so she joins the Play from seat 4 on.
        recordMatchGame(slug, cookie, matchId, matchGame(0, t.anna, t.ben, t.cara, t.eva))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.status").value("RUNNING"))
            .expectTotals(50, 450)
        getPlays(slug, cookie, "running")
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].participants[4].name").value(t.eva.name))
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.gameCount").value(5))

        // Game 6: Dan is back, and Side 0 reaches 100 while Side 1 reaches 500, so Side 1 wins.
        recordMatchGame(slug, cookie, matchId, matchGame(50, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.status").value("WON"))
            .andExpect(jsonPath("$.winningSide").value(1))
            .andExpect(jsonPath("$.tie").value(false))
            .andExpect(jsonPath("$.finishedAt").isNotEmpty)
            .expectTotals(100, 500)

        // Finished: recent with its details, not running any more.
        assertFalse(matchId in playIdsOf(getPlays(slug, cookie, "running")))
        getPlays(slug, cookie, "recent")
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.kind").value("MATCH"))
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.status").value("WON"))
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.winningSide").value(1))
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.gameCount").value(6))
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.totals[0]").value(100))
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.totals[1]").value(500))

        // The latest Tichu Play is this Match, with its first line-up in seats 0 to 3 and the substitute in seat 4.
        send(get("/api/circles/$slug/plays/latest").param("gameType", "TICHU"), cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.playId").value(matchId))
            .andExpect(jsonPath("$.participants[0].playerId").value(t.anna.id))
            .andExpect(jsonPath("$.participants[1].playerId").value(t.ben.id))
            .andExpect(jsonPath("$.participants[2].playerId").value(t.cara.id))
            .andExpect(jsonPath("$.participants[3].playerId").value(t.dan.id))
            .andExpect(jsonPath("$.participants[4].playerId").value(t.eva.id))

        // The progress names every Game with its line-up.
        getMatch(slug, cookie, matchId)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.target").value(500))
            .andExpect(jsonPath("$.games.length()").value(6))
            .andExpect(jsonPath("$.games[4].teams[1].seats[1].playerId").value(t.eva.id))
    }

    @Test
    fun `recording into a won match answers 409 match state`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 100, listOf(t.anna, t.ben, t.cara, t.dan))
        recordMatchGame(slug, cookie, matchId, matchGame(100, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.status").value("WON"))
            .andExpect(jsonPath("$.winningSide").value(0))

        recordMatchGame(slug, cookie, matchId, matchGame(50, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("MATCH_STATE"))
    }

    @Test
    fun `equal totals at the target make a tie that stays running until a draw ends it`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 100, listOf(t.anna, t.ben, t.cara, t.dan))

        recordMatchGame(slug, cookie, matchId, matchGame(50, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.tie").value(false))
            .expectTotals(50, 50)

        recordMatchGame(slug, cookie, matchId, matchGame(50, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.status").value("RUNNING"))
            .andExpect(jsonPath("$.winningSide").isEmpty)
            .andExpect(jsonPath("$.tie").value(true))
            .expectTotals(100, 100)

        matchAction(slug, cookie, matchId, "draw")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("DRAW"))
            .andExpect(jsonPath("$.winningSide").isEmpty)
            .andExpect(jsonPath("$.tie").value(false))
        getPlays(slug, cookie, "recent")
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.status").value("DRAW"))
    }

    @Test
    fun `a draw on a match that is not tied answers 409 match state`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 100, listOf(t.anna, t.ben, t.cara, t.dan))
        recordMatchGame(slug, cookie, matchId, matchGame(60, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .expectTotals(60, 40)

        matchAction(slug, cookie, matchId, "draw")
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("MATCH_STATE"))
    }

    @Test
    fun `abandon by a shared login ends the running match with a game as abandoned`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 500, listOf(t.anna, t.ben, t.cara, t.dan))
        recordMatchGame(slug, cookie, matchId, matchGame(60, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)

        matchAction(slug, cookie, matchId, "abandon")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("ABANDONED"))
            .andExpect(jsonPath("$.winningSide").isEmpty)
            .andExpect(jsonPath("$.finishedAt").isNotEmpty)
        assertFalse(matchId in playIdsOf(getPlays(slug, cookie, "running")))
        getPlays(slug, cookie, "recent")
            .andExpect(jsonPath("$[?(@.playId == '$matchId')].details.status").value("ABANDONED"))
    }

    @Test
    fun `reopen by a shared login answers 403, and the owner reopens a won match keeping its games`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 100, listOf(t.anna, t.ben, t.cara, t.dan))
        recordMatchGame(slug, cookie, matchId, matchGame(100, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.status").value("WON"))

        matchAction(slug, cookie, matchId, "reopen")
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))

        matchAction(slug, owner, matchId, "reopen")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("RUNNING"))
            .andExpect(jsonPath("$.winningSide").isEmpty)
            .andExpect(jsonPath("$.finishedAt").isEmpty)
            .andExpect(jsonPath("$.games.length()").value(1))
            .expectTotals(100, 0)
        assertTrue(matchId in playIdsOf(getPlays(slug, cookie, "running")))
    }

    @Test
    fun `an invalid target answers 400 on the target field and creates nothing`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)

        createMatch(slug, cookie, matchBody(120, listOf(t.anna, t.ben, t.cara, t.dan)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
            .andExpect(jsonPath("$.field").value("target"))
        assertEquals(0, countPlays(slug))
    }

    @Test
    fun `without a session the match route answers 401 unauthenticated`() {
        val slug = createCircle(uniqueSlug())

        createMatch(slug, null, """{"target":500,"seats":[]}""")
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `a shared login of another circle answers 403 forbidden and creates nothing`() {
        val slug = createCircle(uniqueSlug())
        val otherSlug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val otherCookie = mockMvc.circleSession(otherSlug, PASSWORD)

        createMatch(slug, otherCookie, matchBody(500, listOf(t.anna, t.ben, t.cara, t.dan)))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        assertEquals(0, countPlays(slug))
    }

    @Test
    fun `a standalone game still lists as recent with kind standalone and its own fields`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, "Anna")
        val ben = addPlayer(slug, cookie, "Ben")
        val body = """
            {"beschiss":false,"teams":[
              {"baseScore":60,"seats":[
                {"playerId":"${anna.id}","position":1,"call":"SMALL","bombs":0},
                {"guestName":"Sam","position":4,"call":"NONE","bombs":0}]},
              {"baseScore":40,"seats":[
                {"playerId":"${ben.id}","position":2,"call":"NONE","bombs":0},
                {"guestName":"Dora","position":3,"call":"NONE","bombs":0}]}]}
        """.trimIndent()
        val playId = send(post("/api/circles/$slug/tichu/games"), cookie, body)
            .andExpect(status().isCreated)
            .andReturn()
            .let { JsonPath.read<String>(it.response.contentAsString, "$.playId") }

        getPlays(slug, cookie, "recent")
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.kind").value("STANDALONE"))
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.beschiss").value(false))
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.doubleWin").value(false))
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.teams[0].baseScore").value(60))
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.teams[0].score").value(160))
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.teams[1].score").value(40))
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.seats[0].call").value("SMALL"))
            .andExpect(jsonPath("$[?(@.playId == '$playId')].participants[1].guestName").value("Sam"))
        assertFalse(playId in playIdsOf(getPlays(slug, cookie, "running")))
    }

    @Test
    fun `abandon of a match with no game answers 204 and discards it, so it is gone from progress and every play list`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val finishedId = createMatchId(slug, cookie, 100, listOf(t.anna, t.ben, t.cara, t.dan))
        recordMatchGame(slug, cookie, finishedId, matchGame(100, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
        val matchId = createMatchId(slug, cookie, 500, listOf(t.anna, t.ben, t.cara, t.dan))
        assertTrue(matchId in playIdsOf(getPlays(slug, cookie, "running")))

        matchAction(slug, cookie, matchId, "abandon")
            .andExpect(status().isNoContent)
            .andExpect(content().string(""))

        getMatch(slug, cookie, matchId).andExpect(status().isNotFound)
        assertFalse(matchId in playIdsOf(getPlays(slug, cookie, "running")))
        assertFalse(matchId in playIdsOf(getPlays(slug, cookie, "recent")))
        send(get("/api/circles/$slug/plays/latest").param("gameType", "TICHU"), cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.playId").value(finishedId))
        assertEquals(1, countPlays(slug))
    }

    @Test
    fun `abandon on a won match answers 409 match state and keeps it won`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 100, listOf(t.anna, t.ben, t.cara, t.dan))
        recordMatchGame(slug, cookie, matchId, matchGame(100, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.status").value("WON"))

        matchAction(slug, cookie, matchId, "abandon")
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("MATCH_STATE"))
        getMatch(slug, cookie, matchId).andExpect(jsonPath("$.status").value("WON"))
    }

    @Test
    fun `reopen of a running match as the owner answers 409 match state`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 500, listOf(t.anna, t.ben, t.cara, t.dan))

        matchAction(slug, owner, matchId, "reopen")
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("MATCH_STATE"))
    }

    @Test
    fun `two games recorded into one match at the same time are both saved, numbered one and two`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 500, listOf(t.anna, t.ben, t.cara, t.dan))
        val body = matchGame(60, t.anna, t.ben, t.cara, t.dan)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val statuses = List(2) {
                pool.submit<Int> {
                    start.await()
                    recordMatchGame(slug, cookie, matchId, body).andReturn().response.status
                }
            }
            start.countDown()

            assertEquals(listOf(201, 201), statuses.map { it.get(60, TimeUnit.SECONDS) })
        } finally {
            pool.shutdownNow()
        }
        getMatch(slug, cookie, matchId)
            .andExpect(jsonPath("$.games.length()").value(2))
            .andExpect(jsonPath("$.games[0].number").value(1))
            .andExpect(jsonPath("$.games[1].number").value(2))
            .expectTotals(120, 80)
    }

    @Test
    fun `the progress of a new match names its line-up in seat order, a Guest seat without a Player id`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val guestName = uniqueName("Sam")
        val body = """{"target":500,"seats":[{"playerId":"${t.anna.id}"},{"playerId":"${t.ben.id}"},{"playerId":"${t.cara.id}"},{"guestName":"$guestName"}]}"""

        createMatch(slug, cookie, body)
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.lineUp.length()").value(4))
            .andExpect(jsonPath("$.lineUp[0].seat").value(0))
            .andExpect(jsonPath("$.lineUp[0].playerId").value(t.anna.id))
            .andExpect(jsonPath("$.lineUp[0].name").value(t.anna.name))
            .andExpect(jsonPath("$.lineUp[0].guestName").isEmpty)
            .andExpect(jsonPath("$.lineUp[2].playerId").value(t.cara.id))
            .andExpect(jsonPath("$.lineUp[3].seat").value(3))
            .andExpect(jsonPath("$.lineUp[3].playerId").isEmpty)
            .andExpect(jsonPath("$.lineUp[3].name").isEmpty)
            .andExpect(jsonPath("$.lineUp[3].guestName").value(guestName))
    }

    @Test
    fun `the line-up of a match stays its first four seats after a substitute plays a later game`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 500, listOf(t.anna, t.ben, t.cara, t.dan))
        recordMatchGame(slug, cookie, matchId, matchGame(0, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
        recordMatchGame(slug, cookie, matchId, matchGame(0, t.anna, t.ben, t.cara, t.eva))
            .andExpect(status().isCreated)

        getMatch(slug, cookie, matchId)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.lineUp.length()").value(4))
            .andExpect(jsonPath("$.lineUp[0].playerId").value(t.anna.id))
            .andExpect(jsonPath("$.lineUp[1].playerId").value(t.ben.id))
            .andExpect(jsonPath("$.lineUp[2].playerId").value(t.cara.id))
            .andExpect(jsonPath("$.lineUp[3].playerId").value(t.dan.id))
            .andExpect(jsonPath("$.lineUp[3].name").value(t.dan.name))
    }

    @Test
    fun `game one with a substitute makes the play's seats 0 to 3 that game's line-up, and the one who did not play leaves`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 500, listOf(t.anna, t.ben, t.cara, t.dan))

        recordMatchGame(slug, cookie, matchId, matchGame(60, t.anna, t.ben, t.cara, t.eva))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.lineUp[3].playerId").value(t.eva.id))
        matchAction(slug, cookie, matchId, "abandon").andExpect(status().isOk)

        send(get("/api/circles/$slug/plays/latest").param("gameType", "TICHU"), cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.playId").value(matchId))
            .andExpect(jsonPath("$.participants.length()").value(4))
            .andExpect(jsonPath("$.participants[0].playerId").value(t.anna.id))
            .andExpect(jsonPath("$.participants[1].playerId").value(t.ben.id))
            .andExpect(jsonPath("$.participants[2].playerId").value(t.cara.id))
            .andExpect(jsonPath("$.participants[3].playerId").value(t.eva.id))
        getMatch(slug, cookie, matchId)
            .andExpect(jsonPath("$.lineUp.length()").value(4))
            .andExpect(jsonPath("$.lineUp[3].playerId").value(t.eva.id))
            .andExpect(jsonPath("$.lineUp[3].name").value(t.eva.name))
    }

    @Test
    fun `game one in another seat order makes the play's seats follow game one`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 500, listOf(t.anna, t.ben, t.cara, t.dan))

        recordMatchGame(slug, cookie, matchId, matchGame(60, t.ben, t.anna, t.cara, t.dan))
            .andExpect(status().isCreated)
        matchAction(slug, cookie, matchId, "abandon").andExpect(status().isOk)

        send(get("/api/circles/$slug/plays/latest").param("gameType", "TICHU"), cookie)
            .andExpect(jsonPath("$.participants.length()").value(4))
            .andExpect(jsonPath("$.participants[0].playerId").value(t.ben.id))
            .andExpect(jsonPath("$.participants[1].playerId").value(t.anna.id))
            .andExpect(jsonPath("$.participants[2].playerId").value(t.cara.id))
            .andExpect(jsonPath("$.participants[3].playerId").value(t.dan.id))
    }

    @Test
    fun `a game with a double win shows doubleWin true in the match progress, a normal game false`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val t = table(slug, cookie)
        val matchId = createMatchId(slug, cookie, 500, listOf(t.anna, t.ben, t.cara, t.dan))
        recordMatchGame(slug, cookie, matchId, matchGame(60, t.anna, t.ben, t.cara, t.dan))
            .andExpect(status().isCreated)
        val doubleWin = """
            {"beschiss":false,"teams":[
              {"baseScore":0,"seats":[
                {"playerId":"${t.anna.id}","position":1,"call":"NONE","bombs":0},
                {"playerId":"${t.ben.id}","position":2,"call":"NONE","bombs":0}]},
              {"baseScore":0,"seats":[
                {"playerId":"${t.cara.id}","call":"NONE","bombs":0},
                {"playerId":"${t.dan.id}","call":"NONE","bombs":0}]}]}
        """.trimIndent()
        recordMatchGame(slug, cookie, matchId, doubleWin).andExpect(status().isCreated)

        getMatch(slug, cookie, matchId)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.games[0].doubleWin").value(false))
            .andExpect(jsonPath("$.games[1].doubleWin").value(true))
    }
}
