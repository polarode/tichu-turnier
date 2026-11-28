package turnier.infra.persistence

import turnier.domain.AdminUserId
import turnier.domain.Tournament
import turnier.domain.TournamentId
import turnier.domain.TournamentSettings
import turnier.domain.TournamentStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

/**
 * Persistence model for [Tournament]. Lives in the infra layer — the domain entity
 * stays framework-free; this is the wire/storage format of the JPA adapter.
 *
 * [TournamentSettings] is stored as a single JSONB column: settings belong together
 * as one organizer-facing unit and can grow (more toggles) without schema churn.
 * Hibernate maps it to the domain value object via Jackson.
 *
 * `owner_id` is `NOT NULL` in the database (see the tournament migration), so the
 * domain's non-null owner is a real invariant rather than a convention.
 */
@Entity
@Table(name = "tournaments")
class TournamentEntity(
    @Id
    val id: String,
    val ownerId: String,
    name: String,
    description: String,
    maxTeams: Int,
    settings: TournamentSettings,
    status: TournamentStatus,
    createdAt: Instant,
    updatedAt: Instant,
    publicVisibility: Boolean = false,
) {
    var name: String = name
        protected set

    var description: String = description
        protected set

    var maxTeams: Int = maxTeams
        protected set

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    var settings: TournamentSettings = settings
        protected set

    @Enumerated(EnumType.STRING)
    var status: TournamentStatus = status
        protected set

    var createdAt: Instant = createdAt
        protected set

    var updatedAt: Instant = updatedAt
        protected set

    @Column(name = "public_visibility", nullable = false)
    var publicVisibility: Boolean = publicVisibility
        protected set

    fun toDomain(): Tournament = Tournament(
        id = TournamentId(id),
        ownerId = AdminUserId(ownerId),
        name = name,
        description = description,
        maxTeams = maxTeams,
        settings = settings,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt,
        publicVisibility = publicVisibility,
    )

    companion object {
        fun from(tournament: Tournament): TournamentEntity = TournamentEntity(
            id = tournament.id.value,
            ownerId = tournament.ownerId.value,
            name = tournament.name,
            description = tournament.description,
            maxTeams = tournament.maxTeams,
            settings = tournament.settings,
            status = tournament.status,
            createdAt = tournament.createdAt,
            updatedAt = tournament.updatedAt,
            publicVisibility = tournament.publicVisibility,
        )
    }
}
