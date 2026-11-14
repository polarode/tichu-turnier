package turnier.application.api

import turnier.domain.TournamentSettings

/**
 * The editable tournament payload shared by create and update. Both verbs accept the
 * same full representation (PUT replaces every editable field), so the shape lives in
 * one place instead of drifting between two near-identical request types.
 */
data class TournamentWriteRequest(
    val name: String,
    val description: String,
    val maxTeams: Int,
    val settings: TournamentWriteSettings = TournamentWriteSettings(),
)

/**
 * The settings the setup form edits. Shuffled Tables is not part of it: it has its own
 * endpoint and is kept by update and given its domain default by create.
 */
data class TournamentWriteSettings(
    val grandTichuBonus: Int = TournamentSettings().grandTichuBonus,
    val doubleWinBonus: Int = TournamentSettings().doubleWinBonus,
    val totalRounds: Int = TournamentSettings().totalRounds,
)
