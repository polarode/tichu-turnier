package turnier.application.usecase

import turnier.application.api.CheckPublicTournamentVisible
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.vocabulary.NotFoundException

/** Visibility gate for public endpoints: one lookup, no pairings or results are built. */
class CheckPublicTournamentVisibleQuery(
    private val tournamentRepository: TournamentRepository,
) : CheckPublicTournamentVisible {

    override fun check(id: TournamentId) {
        val tournament = tournamentRepository.findById(id)
        if (tournament == null || !tournament.isVisibleToSpectators()) {
            throw NotFoundException("Tournament ${id.value} not found")
        }
    }
}
