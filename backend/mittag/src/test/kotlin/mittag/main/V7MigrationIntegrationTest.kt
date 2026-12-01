package mittag.main

import mittag.testsupport.PostgresBackedIntegrationTest
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.MigrationVersion
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import java.sql.Timestamp
import java.time.Instant
import java.util.Properties
import kotlin.test.assertEquals

/**
 * Integration test for migration V7 (ADR 0005) on a fresh schema of the shared PostgreSQL container: migrates to V6,
 * stores one Standalone Game the way V6 did (three Players and a Guest, with its Game and seats), then migrates to V7
 * and checks that the Play is finished and its data now sits under a number-1 Game, with the seats naming their
 * Player or Guest. The schema is its own, so the Spring Boot tests on `public` are not touched.
 */
class V7MigrationIntegrationTest : PostgresBackedIntegrationTest() {

    private val schema = "v7_migration_test"
    private val startedAt: Instant = Instant.parse("2026-02-01T18:00:00Z")

    private val jdbc: JdbcTemplate by lazy {
        val properties = Properties().apply {
            setProperty("user", PostgresBackedIntegrationTest.postgres.username)
            setProperty("password", PostgresBackedIntegrationTest.postgres.password)
            setProperty("currentSchema", schema)
        }
        JdbcTemplate(DriverManagerDataSource(PostgresBackedIntegrationTest.postgres.jdbcUrl, properties))
    }

    private fun migrate(target: MigrationVersion? = null) {
        val configuration = Flyway.configure()
            .dataSource(
                PostgresBackedIntegrationTest.postgres.jdbcUrl,
                PostgresBackedIntegrationTest.postgres.username,
                PostgresBackedIntegrationTest.postgres.password,
            )
            .schemas(schema)
        if (target != null) configuration.target(target)
        configuration.load().migrate()
    }

    @Test
    fun `a standalone game stored before V7 is finished, numbered 1 and keeps its seats with their Player or Guest`() {
        migrate(MigrationVersion.fromVersion("6"))
        insertStandaloneGameAsV6()

        migrate()

        assertEquals(
            PlayRow(lastActivityAt = startedAt, finishedAt = startedAt, startedAt = startedAt),
            jdbc.queryForObject(
                "select last_activity_at, finished_at, started_at from plays where id = 'play-1'",
            ) { rs, _ ->
                PlayRow(
                    lastActivityAt = rs.getTimestamp("last_activity_at").toInstant(),
                    finishedAt = rs.getTimestamp("finished_at").toInstant(),
                    startedAt = rs.getTimestamp("started_at").toInstant(),
                )
            },
        )
        assertEquals(
            GameRow(
                id = "play-1",
                playId = "play-1",
                gameNumber = 1,
                recordedAt = startedAt,
                baseScore0 = 60,
                baseScore1 = 40,
                beschiss = false,
            ),
            jdbc.queryForObject(
                "select id, play_id, game_number, recorded_at, base_score_0, base_score_1, beschiss " +
                    "from tichu_games where play_id = 'play-1'",
            ) { rs, _ ->
                GameRow(
                    id = rs.getString("id"),
                    playId = rs.getString("play_id"),
                    gameNumber = rs.getInt("game_number"),
                    recordedAt = rs.getTimestamp("recorded_at").toInstant(),
                    baseScore0 = rs.getInt("base_score_0"),
                    baseScore1 = rs.getInt("base_score_1"),
                    beschiss = rs.getBoolean("beschiss"),
                )
            },
        )
        assertEquals(
            listOf(
                SeatRow(seat = 0, playerId = "player-anna", guestName = null, position = 1, call = "SMALL", bombs = 0),
                SeatRow(seat = 1, playerId = "player-ben", guestName = null, position = 4, call = "NONE", bombs = 1),
                SeatRow(seat = 2, playerId = "player-cem", guestName = null, position = 2, call = "NONE", bombs = 0),
                SeatRow(seat = 3, playerId = null, guestName = "Dora", position = 3, call = "NONE", bombs = 0),
            ),
            jdbc.query(
                "select seat, player_id, guest_name, position, call, bombs from tichu_game_seats " +
                    "where game_id = 'play-1' order by seat",
            ) { rs, _ ->
                SeatRow(
                    seat = rs.getInt("seat"),
                    playerId = rs.getString("player_id"),
                    guestName = rs.getString("guest_name"),
                    position = rs.getInt("position"),
                    call = rs.getString("call"),
                    bombs = rs.getInt("bombs"),
                )
            },
        )
    }

    /** One Standalone Game as V6 stores it: a Circle, three Players and a Guest in the Play, and the Game with its seats. */
    private fun insertStandaloneGameAsV6() {
        val ts = Timestamp.from(startedAt)
        jdbc.update(
            "insert into circles (id, slug, name, shared_login_password_hash, created_at) values (?, ?, ?, ?, ?)",
            "circle-1", "lunch-crew", "Lunch Crew", "hash", ts,
        )
        listOf("anna" to "player-anna", "ben" to "player-ben", "cem" to "player-cem").forEach { (name, id) ->
            jdbc.update(
                "insert into players (id, name, name_key, created_at) values (?, ?, ?, ?)",
                id, name.replaceFirstChar { it.uppercase() }, name, ts,
            )
        }
        jdbc.update("insert into plays (id, circle_id, game_type, started_at) values ('play-1', 'circle-1', 'TICHU', ?)", ts)
        jdbc.update("insert into play_participants (play_id, seat, player_id, guest_name) values ('play-1', 0, 'player-anna', null)")
        jdbc.update("insert into play_participants (play_id, seat, player_id, guest_name) values ('play-1', 1, 'player-ben', null)")
        jdbc.update("insert into play_participants (play_id, seat, player_id, guest_name) values ('play-1', 2, 'player-cem', null)")
        jdbc.update("insert into play_participants (play_id, seat, player_id, guest_name) values ('play-1', 3, null, 'Dora')")
        jdbc.update("insert into tichu_games (play_id, base_score_0, base_score_1, beschiss) values ('play-1', 60, 40, false)")
        jdbc.update("insert into tichu_game_seats (play_id, seat, position, call, bombs) values ('play-1', 0, 1, 'SMALL', 0)")
        jdbc.update("insert into tichu_game_seats (play_id, seat, position, call, bombs) values ('play-1', 1, 4, 'NONE', 1)")
        jdbc.update("insert into tichu_game_seats (play_id, seat, position, call, bombs) values ('play-1', 2, 2, 'NONE', 0)")
        jdbc.update("insert into tichu_game_seats (play_id, seat, position, call, bombs) values ('play-1', 3, 3, 'NONE', 0)")
    }

    private data class PlayRow(val lastActivityAt: Instant, val finishedAt: Instant?, val startedAt: Instant)

    private data class GameRow(
        val id: String,
        val playId: String,
        val gameNumber: Int,
        val recordedAt: Instant,
        val baseScore0: Int,
        val baseScore1: Int,
        val beschiss: Boolean,
    )

    private data class SeatRow(
        val seat: Int,
        val playerId: String?,
        val guestName: String?,
        val position: Int?,
        val call: String,
        val bombs: Int,
    )
}
