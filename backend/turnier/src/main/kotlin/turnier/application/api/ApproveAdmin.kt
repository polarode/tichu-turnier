package turnier.application.api

import turnier.domain.AdminUserId

/**
 * Inbound port (driving side). Owner-only: approves a `PENDING` registration request,
 * activating it and recording who approved it and when.
 */
interface ApproveAdmin {
    fun approve(requester: AuthenticatedAdmin, target: AdminUserId): AdminAccountView
}
