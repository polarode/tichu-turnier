package turnier.application.usecase

import turnier.application.api.AuthenticatedAdmin
import turnier.domain.AdminRole
import turnier.domain.AdminUser
import turnier.domain.AdminUserId
import turnier.domain.AdminUserRepository
import turnier.vocabulary.EmailAlreadyRegisteredException
import turnier.vocabulary.ForbiddenException
import turnier.vocabulary.NotFoundException

/**
 * Role check shared by every owner-only use case. It lives in the application layer, so
 * the rule holds no matter which adapter drives the use case, and it fails with the
 * domain's forbidden error rather than a transport concern. The role comes from the
 * session principal, which is re-read from the database on every request.
 */
internal fun AuthenticatedAdmin.requireOwner() {
    if (role != AdminRole.OWNER) {
        throw ForbiddenException("Only the platform owner may manage admin accounts")
    }
}

/**
 * Loads the account an admin-management use case is targeting, mapping a missing id to
 * the ordinary not-found failure. A target the caller cannot see and one that does not
 * exist are the same answer, so no account ids are confirmed by probing.
 */
internal fun AdminUserRepository.requireById(id: AdminUserId): AdminUser =
    findById(id) ?: throw NotFoundException("Admin account not found")

/**
 * Refuses an email that already has an account. Registration and invite issuance share
 * the rule so neither can create a second account (or a dead invite) for a taken email.
 */
internal fun AdminUserRepository.requireEmailFree(email: String) {
    if (findByEmail(email) != null) {
        throw EmailAlreadyRegisteredException("An account with this email already exists")
    }
}
