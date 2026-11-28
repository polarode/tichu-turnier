package tichu.rules

/** Tichu points a small Tichu wins or loses. Fixed, not a [ScoringRules] setting. */
private const val SMALL_TICHU_BONUS = 100

/**
 * Scores one [GameFacts] under [rules]: validates it against the Tichu rules and derives
 * each team's Game Score, the Double Win and each player's Tichu success. Beschiss has
 * no effect.
 *
 * @throws TichuRuleViolation when a rule is broken; the first failing check wins.
 */
fun score(game: GameFacts, rules: ScoringRules = ScoringRules()): GameScore {
    val teams = listOf(game.first, game.second)
    val doubleWin = findDoubleWin(game)
    validateBaseScores(teams, doubleWin)
    validatePositions(teams, doubleWin)
    validateBombs(teams)

    return GameScore(
        first = teamScore(game.first, doubleWin == Side.FIRST, rules),
        second = teamScore(game.second, doubleWin == Side.SECOND, rules),
        doubleWin = doubleWin,
    )
}

/** The side whose players hold positions 1 and 2, if any. */
private fun findDoubleWin(game: GameFacts): Side? = when {
    isDoubleWinTeam(game.first) -> Side.FIRST
    isDoubleWinTeam(game.second) -> Side.SECOND
    else -> null
}

private fun isDoubleWinTeam(team: TeamFacts): Boolean =
    listOf(team.first, team.second).mapNotNull { it.position }.sorted() == listOf(1, 2)

private fun teamScore(team: TeamFacts, wonDoubleWin: Boolean, rules: ScoringRules): TeamScore {
    var points = team.baseScore
    points += tichuPoints(team.first, rules)
    points += tichuPoints(team.second, rules)
    if (wonDoubleWin) points += rules.doubleWinBonus
    return TeamScore(
        gameScore = points,
        first = PlayerScore(tichuSuccess = isTichuSuccess(team.first)),
        second = PlayerScore(tichuSuccess = isTichuSuccess(team.second)),
    )
}

/** A call succeeds when the player was called and finished first. */
private fun isTichuSuccess(player: PlayerFacts): Boolean =
    player.call != TichuCall.NONE && player.position == 1

private fun tichuPoints(player: PlayerFacts, rules: ScoringRules): Int = when {
    isTichuSuccess(player) && player.call == TichuCall.GRAND -> rules.grandTichuBonus
    isTichuSuccess(player) -> SMALL_TICHU_BONUS
    player.call == TichuCall.GRAND -> -rules.grandTichuBonus
    player.call == TichuCall.SMALL -> -SMALL_TICHU_BONUS
    else -> 0
}

private fun validateBaseScores(teams: List<TeamFacts>, doubleWin: Side?) {
    if (doubleWin != null) {
        // A double win forces base 0/0 literally, not merely summing to 0.
        if (teams.any { it.baseScore != 0 }) {
            throw TichuRuleViolation(RuleViolation.DOUBLE_WIN_BASE_SCORE, "A double win forces base scores 0/0")
        }
    } else if (teams.sumOf { it.baseScore } != 100) {
        throw TichuRuleViolation(RuleViolation.BASE_SCORE_SUM, "The two teams' base scores must sum to 100")
    }
}

private fun validatePositions(teams: List<TeamFacts>, doubleWin: Side?) {
    val positions = teams.flatMap { listOf(it.first, it.second) }.mapNotNull { it.position }
    if (doubleWin != null) {
        // All-or-nothing: winners hold exactly 1 and 2, every loser has no position.
        if (positions.sorted() != listOf(1, 2)) {
            throw TichuRuleViolation(
                RuleViolation.DOUBLE_WIN_POSITIONS,
                "In a double win the winners hold positions 1 and 2",
            )
        }
    } else if (positions.sorted() != listOf(1, 2, 3, 4)) {
        throw TichuRuleViolation(RuleViolation.POSITIONS, "Positions must be unique 1..4 without gaps")
    }
}

private fun validateBombs(teams: List<TeamFacts>) {
    for (team in teams) {
        for (player in listOf(team.first, team.second)) {
            if (player.bombs !in 0..3) {
                throw TichuRuleViolation(RuleViolation.BOMBS, "Bomb count must be between 0 and 3")
            }
        }
    }
}
