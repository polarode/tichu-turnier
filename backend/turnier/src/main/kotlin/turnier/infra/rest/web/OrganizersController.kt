package turnier.infra.rest.web

import turnier.application.api.AddCoOrganizer
import turnier.application.api.AuthenticatedAdmin
import turnier.application.api.ListOrganizers
import turnier.application.api.RemoveCoOrganizer
import turnier.domain.AdminUserId
import turnier.domain.TournamentId
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * REST adapter for the organizer list (#131, #132). Any organizer may read it; only the lead may
 * add or remove a co-organizer, and a co-organizer may remove only themself (leave). The use
 * cases enforce this. Thin, like the team controller.
 */
@RestController
@RequestMapping("/api/tournaments/{tournamentId}/organizers")
class OrganizersController(
    private val listOrganizers: ListOrganizers,
    private val addCoOrganizer: AddCoOrganizer,
    private val removeCoOrganizer: RemoveCoOrganizer,
) {

    @GetMapping
    fun list(
        @PathVariable tournamentId: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): OrganizersResponse = OrganizersResponse.from(
        listOrganizers.list(TournamentId(tournamentId), principal.adminUserId),
    )

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun add(
        @PathVariable tournamentId: String,
        @Valid @RequestBody body: AddCoOrganizerRequestBody,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): OrganizersResponse = OrganizersResponse.from(
        addCoOrganizer.add(TournamentId(tournamentId), body.email, principal.adminUserId),
    )

    @DeleteMapping("/{adminUserId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun remove(
        @PathVariable tournamentId: String,
        @PathVariable adminUserId: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ) {
        removeCoOrganizer.remove(TournamentId(tournamentId), AdminUserId(adminUserId), principal.adminUserId)
    }
}
