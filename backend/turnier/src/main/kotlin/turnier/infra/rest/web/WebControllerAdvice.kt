package turnier.infra.rest.web

import auth.sourceIpOf
import turnier.vocabulary.AdminStatusConflictException
import turnier.vocabulary.AlreadyCoOrganizerException
import turnier.vocabulary.CannotAddSelfAsCoOrganizerException
import turnier.vocabulary.ApiException
import turnier.vocabulary.AccountDisabledException
import turnier.vocabulary.AccountPendingException
import turnier.vocabulary.DuplicateTeamNameException
import turnier.vocabulary.DuplicateTeamPlayersException
import turnier.vocabulary.EmailAlreadyRegisteredException
import turnier.vocabulary.ErrorCode
import turnier.vocabulary.ForbiddenException
import turnier.vocabulary.GameAlreadyExistsException
import turnier.vocabulary.GameConfirmedException
import turnier.vocabulary.GameConcurrentModificationException
import turnier.vocabulary.GameNotFoundException
import turnier.vocabulary.GameValidationException
import turnier.vocabulary.InvalidCredentialsException
import turnier.vocabulary.InvalidFieldException
import turnier.vocabulary.InvalidInputException
import turnier.vocabulary.InviteExpiredException
import turnier.vocabulary.InviteInvalidException
import turnier.vocabulary.InviteStatusConflictException
import turnier.vocabulary.InsufficientTeamsException
import turnier.vocabulary.LeadOrganizerCannotLeaveException
import turnier.vocabulary.MaxTeamsBelowTeamCountException
import turnier.vocabulary.NoActiveAdminWithEmailException
import turnier.vocabulary.TotalRoundsBelowRoundCountException
import turnier.vocabulary.NotFoundException
import turnier.vocabulary.TableCompletedException
import turnier.vocabulary.TableIncompleteException
import turnier.vocabulary.TableNotCompletedException
import turnier.vocabulary.TeamAlreadyWithdrawnException
import turnier.vocabulary.TeamWithdrawnException
import turnier.vocabulary.TooFewActiveTeamsException
import turnier.vocabulary.TeamNotWithdrawnException
import turnier.vocabulary.WithdrawalFinalException
import turnier.vocabulary.TeamAccessException
import turnier.vocabulary.TeamAccessLinkConflictException
import turnier.vocabulary.TeamLimitReachedException
import turnier.vocabulary.TooManyAttemptsException
import turnier.vocabulary.TournamentNotEditableException
import turnier.vocabulary.TournamentNotStartableException
import turnier.vocabulary.TournamentNotStartedException
import turnier.vocabulary.TournamentNotActiveException
import turnier.vocabulary.RoundIncompleteException
import turnier.vocabulary.RoundsRemainingException
import turnier.vocabulary.ResultsNotPublishedException
import turnier.vocabulary.TournamentNotCompletedException
import turnier.vocabulary.TotalRoundsReachedException
import turnier.vocabulary.UnauthenticatedException
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.http.converter.HttpMessageNotReadableException
import tools.jackson.databind.exc.InvalidNullException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.servlet.resource.NoResourceFoundException

/**
 * Translates domain/application exceptions into RFC 7807 problem responses, so the
 * HTTP status is decided in one place and the use cases stay transport-agnostic. Every
 * response carries a stable `code` member the frontend localizes against.
 */
@RestControllerAdvice
class WebControllerAdvice {

    @ExceptionHandler(NotFoundException::class)
    fun handleNotFound(ex: NotFoundException): ProblemDetail =
        problem(HttpStatus.NOT_FOUND, ex)

    /** No route matched: JSON ProblemDetail, never HTML. */
    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResourceFound(ex: NoResourceFoundException, request: HttpServletRequest): ProblemDetail {
        logProbe("Not found", request)
        return problem(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "No resource at this path.")
    }

    /**
     * Wrong method for the path, almost always a scanner POSTing to another product's
     * endpoint (the SPA resource handler only serves GET/HEAD). Answers exactly like
     * Spring's default 405 (Allow header included) but logs who poked where (see [logProbe]),
     * which the default warning leaves out.
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethodNotSupported(
        ex: HttpRequestMethodNotSupportedException,
        request: HttpServletRequest,
    ): ResponseEntity<ProblemDetail> {
        logProbe("Rejected", request)
        return ResponseEntity.status(ex.statusCode).headers(ex.headers).body(ex.body)
    }

    @ExceptionHandler(InvalidInputException::class)
    fun handleInvalidInput(ex: InvalidInputException): ProblemDetail =
        problem(HttpStatus.BAD_REQUEST, ex)

    /** Field-anchored validation failure: the offending field travels as a member. */
    @ExceptionHandler(InvalidFieldException::class)
    fun handleInvalidField(ex: InvalidFieldException): ProblemDetail {
        val problem = problem(HttpStatus.BAD_REQUEST, ex)
        problem.setProperty("field", ex.field)
        return problem
    }

    @ExceptionHandler(EmailAlreadyRegisteredException::class)
    fun handleEmailAlreadyRegistered(ex: EmailAlreadyRegisteredException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    @ExceptionHandler(InvalidCredentialsException::class)
    fun handleInvalidCredentials(ex: InvalidCredentialsException): ProblemDetail =
        problem(HttpStatus.UNAUTHORIZED, ex)

    /**
     * Correct credentials on a pending account: 403, not 401, so the frontend can show
     * "awaiting approval" without muddling it with a wrong password.
     */
    @ExceptionHandler(AccountPendingException::class)
    fun handleAccountPending(ex: AccountPendingException): ProblemDetail =
        problem(HttpStatus.FORBIDDEN, ex)

    /** Correct credentials on a disabled account: 403, distinguishable from a bad password. */
    @ExceptionHandler(AccountDisabledException::class)
    fun handleAccountDisabled(ex: AccountDisabledException): ProblemDetail =
        problem(HttpStatus.FORBIDDEN, ex)

    /** Too many failed admin logins from one source: 429, the caller must wait for the window to pass. */
    @ExceptionHandler(TooManyAttemptsException::class)
    fun handleTooManyAttempts(ex: TooManyAttemptsException): ProblemDetail =
        problem(HttpStatus.TOO_MANY_REQUESTS, ex)

    @ExceptionHandler(UnauthenticatedException::class)
    fun handleUnauthenticated(ex: UnauthenticatedException): ProblemDetail =
        problem(HttpStatus.UNAUTHORIZED, ex)

    /**
     * Authenticated but not authorized: a signed-in non-owner hitting an owner-only
     * use case. 403, kept distinct from the 401 the security chain returns when no
     * valid session is present at all.
     */
    @ExceptionHandler(ForbiddenException::class)
    fun handleForbidden(ex: ForbiddenException): ProblemDetail =
        problem(HttpStatus.FORBIDDEN, ex)

    /** The lead organizer tried to leave their own tournament: 409, the lead deletes instead. */
    @ExceptionHandler(LeadOrganizerCannotLeaveException::class)
    fun handleLeadOrganizerCannotLeave(ex: LeadOrganizerCannotLeaveException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** An admin-management mutation that contradicts the target's current status: 409. */
    @ExceptionHandler(AdminStatusConflictException::class)
    fun handleAdminStatusConflict(ex: AdminStatusConflictException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** An unknown, spent or revoked invite presented at registration: 400. */
    @ExceptionHandler(InviteInvalidException::class)
    fun handleInviteInvalid(ex: InviteInvalidException): ProblemDetail =
        problem(HttpStatus.BAD_REQUEST, ex)

    /** A known invite whose lifetime has passed: 409, a state conflict rather than bad input. */
    @ExceptionHandler(InviteExpiredException::class)
    fun handleInviteExpired(ex: InviteExpiredException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Revoking an invite that is no longer pending: 409. */
    @ExceptionHandler(InviteStatusConflictException::class)
    fun handleInviteStatusConflict(ex: InviteStatusConflictException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** An unknown, revoked or completed-tournament team access token: 401, no existence disclosure. */
    @ExceptionHandler(TeamAccessException::class)
    fun handleTeamAccess(ex: TeamAccessException): ProblemDetail =
        problem(HttpStatus.UNAUTHORIZED, ex)

    /** The team access link was already revealed once or is revoked: 409; rotation is the recovery. */
    @ExceptionHandler(TeamAccessLinkConflictException::class)
    fun handleTeamAccessLinkConflict(ex: TeamAccessLinkConflictException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** The resource exists and is owned, but its state forbids the mutation: HTTP 409. */
    @ExceptionHandler(TournamentNotEditableException::class)
    fun handleTournamentNotEditable(ex: TournamentNotEditableException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Starting is blocked by the tournament's lifecycle state (started twice, completed): HTTP 409. */
    @ExceptionHandler(TournamentNotStartableException::class)
    fun handleTournamentNotStartable(ex: TournamentNotStartableException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** The tournament cannot start because it holds fewer than two teams: HTTP 409. */
    /** Standings requested while still in setup: HTTP 409. */
    @ExceptionHandler(TournamentNotStartedException::class)
    fun handleTournamentNotStarted(ex: TournamentNotStartedException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** An action needing an active tournament on one that is not: HTTP 409. */
    @ExceptionHandler(TournamentNotActiveException::class)
    fun handleTournamentNotActive(ex: TournamentNotActiveException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** The next round while a table of the current one is not completed: HTTP 409. */
    @ExceptionHandler(RoundIncompleteException::class)
    fun handleRoundIncomplete(ex: RoundIncompleteException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** The next round once the Total Rounds are reached: HTTP 409. */
    @ExceptionHandler(TotalRoundsReachedException::class)
    fun handleTotalRoundsReached(ex: TotalRoundsReachedException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Finishing while fewer rounds than the Total Rounds are played: HTTP 409. */
    @ExceptionHandler(RoundsRemainingException::class)
    fun handleRoundsRemaining(ex: RoundsRemainingException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Publishing a tournament that is not completed (still running, or already published): HTTP 409. */
    @ExceptionHandler(TournamentNotCompletedException::class)
    fun handleTournamentNotCompleted(ex: TournamentNotCompletedException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** A team asking for the Final Ranking before the organizer published it: HTTP 409. */
    @ExceptionHandler(ResultsNotPublishedException::class)
    fun handleResultsNotPublished(ex: ResultsNotPublishedException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    @ExceptionHandler(InsufficientTeamsException::class)
    fun handleInsufficientTeams(ex: InsufficientTeamsException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Withdrawing a team that already withdrew: HTTP 409. */
    @ExceptionHandler(TeamAlreadyWithdrawnException::class)
    fun handleTeamAlreadyWithdrawn(ex: TeamAlreadyWithdrawnException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Undoing the withdrawal of a team that is not withdrawn: HTTP 409. */
    @ExceptionHandler(TeamNotWithdrawnException::class)
    fun handleTeamNotWithdrawn(ex: TeamNotWithdrawnException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Undoing a withdrawal that is final (published, a later round drawn, or left unfinished): HTTP 409. */
    @ExceptionHandler(WithdrawalFinalException::class)
    fun handleWithdrawalFinal(ex: WithdrawalFinalException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** A withdrawn team acting on its table, or a Forfeit Game recorded against one: HTTP 409. */
    @ExceptionHandler(TeamWithdrawnException::class)
    fun handleTeamWithdrawn(ex: TeamWithdrawnException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Drawing the next round with fewer than two active teams: HTTP 409. */
    @ExceptionHandler(TooFewActiveTeamsException::class)
    fun handleTooFewActiveTeams(ex: TooFewActiveTeamsException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Uniqueness violations of teams/players: 409, field-anchored like InvalidFieldException. */
    @ExceptionHandler(DuplicateTeamNameException::class)
    fun handleDuplicateTeamName(ex: DuplicateTeamNameException): ProblemDetail =
        anchoredConflict(ex, ex.field)

    @ExceptionHandler(DuplicateTeamPlayersException::class)
    fun handleDuplicateTeamPlayers(ex: DuplicateTeamPlayersException): ProblemDetail =
        anchoredConflict(ex, ex.field)

    /** The tournament already holds its configured maximum number of teams: HTTP 409. */
    @ExceptionHandler(TeamLimitReachedException::class)
    fun handleTeamLimitReached(ex: TeamLimitReachedException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Adding a co-organizer by an email that is not an active admin: 400, field-anchored to `email` (#131). */
    @ExceptionHandler(NoActiveAdminWithEmailException::class)
    fun handleNoActiveAdminWithEmail(ex: NoActiveAdminWithEmailException): ProblemDetail =
        anchoredBadRequest(ex, ex.field)

    /** The lead organizer adding themself as co-organizer: 400, field-anchored to `email` (#131). */
    @ExceptionHandler(CannotAddSelfAsCoOrganizerException::class)
    fun handleCannotAddSelfAsCoOrganizer(ex: CannotAddSelfAsCoOrganizerException): ProblemDetail =
        anchoredBadRequest(ex, ex.field)

    /** The admin already co-organizes the tournament: 409, field-anchored to `email` (#131). */
    @ExceptionHandler(AlreadyCoOrganizerException::class)
    fun handleAlreadyCoOrganizer(ex: AlreadyCoOrganizerException): ProblemDetail =
        anchoredConflict(ex, ex.field)

    /** Lowering `max_teams` below the registered team count: 409, anchored to `maxTeams`. */
    @ExceptionHandler(MaxTeamsBelowTeamCountException::class)
    fun handleMaxTeamsBelowTeamCount(ex: MaxTeamsBelowTeamCountException): ProblemDetail =
        anchoredConflict(ex, ex.field)

    /** Lowering the Total Rounds below the created rounds: 409, anchored to `totalRounds`. */
    @ExceptionHandler(TotalRoundsBelowRoundCountException::class)
    fun handleTotalRoundsBelowRoundCount(ex: TotalRoundsBelowRoundCountException): ProblemDetail =
        anchoredConflict(ex, ex.field)

    /** A submitted game violates the scoring rules: 400, field-anchored where sensible (#100). */
    @ExceptionHandler(GameValidationException::class)
    fun handleGameValidation(ex: GameValidationException): ProblemDetail =
        anchoredBadRequest(ex, ex.field)

    /** The natural-key slot already holds a game (incl. a lost create race): 409. */
    @ExceptionHandler(GameAlreadyExistsException::class)
    fun handleGameAlreadyExists(ex: GameAlreadyExistsException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Stale optimistic-locking version — first commit wins: 409. */
    @ExceptionHandler(GameConcurrentModificationException::class)
    fun handleGameConcurrentModification(ex: GameConcurrentModificationException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** The game's table is confirming or completed; its games are frozen: 409. */
    @ExceptionHandler(GameConfirmedException::class)
    fun handleGameConfirmed(ex: GameConfirmedException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** The addressed game (or its round/table) does not exist: 404. */
    @ExceptionHandler(GameNotFoundException::class)
    fun handleGameNotFound(ex: GameNotFoundException): ProblemDetail =
        problem(HttpStatus.NOT_FOUND, ex)

    /** Confirming before every game of the table is entered: 409. */
    @ExceptionHandler(TableIncompleteException::class)
    fun handleTableIncomplete(ex: TableIncompleteException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** Retracting on a completed (final) table: 409. */
    @ExceptionHandler(TableCompletedException::class)
    fun handleTableCompleted(ex: TableCompletedException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    /** An organizer corrects a game before its table is completed: 409. */
    @ExceptionHandler(TableNotCompletedException::class)
    fun handleTableNotCompleted(ex: TableNotCompletedException): ProblemDetail =
        problem(HttpStatus.CONFLICT, ex)

    private fun anchoredConflict(ex: ApiException, field: String): ProblemDetail {
        val problem = problem(HttpStatus.CONFLICT, ex)
        problem.anchor(field)
        return problem
    }

    /** 400 variant of the field-anchored funnel, for validation-type failures. */
    private fun anchoredBadRequest(ex: ApiException, field: String): ProblemDetail {
        val problem = problem(HttpStatus.BAD_REQUEST, ex)
        problem.anchor(field)
        return problem
    }

    /** Malformed/missing JSON body: same 400 shape, field-anchored when the
     *  deserializer names the offending property (e.g. a missing required member).
     */
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadableBody(ex: HttpMessageNotReadableException): ProblemDetail {
        val problem = problem(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_INPUT, "Request body is not readable.")
        var cause: Throwable? = ex.cause
        while (cause != null) {
            if (cause is InvalidNullException) {
                cause.propertyName?.simpleName?.takeIf { it.isNotEmpty() }?.let { problem.anchor(it) }
                break
            }
            // Jackson reports a missing required property without a structured
            // property name, only in the message: "Missing required creator
            // property 'maxTeams' (index 1)".
            // Explicit type: without it the Kotlin 2.4 compiler infers a type annotated with
            // checker-qual's Nullable, which is not on the compile classpath
            // (MISSING_DEPENDENCY_IN_INFERRED_TYPE_ANNOTATION_ERROR).
            val creatorMatch: String? = missingCreatorProperty.find(cause.message ?: "")?.groupValues?.get(1)
            creatorMatch?.let {
                problem.anchor(it)
                break
            }
            cause = cause.cause
        }
        return problem
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException): ProblemDetail {
        val fieldErrors = ex.bindingResult.fieldErrors
        val message = fieldErrors
            .joinToString(", ") { "${it.field}: ${it.defaultMessage}" }
            .ifBlank { "Validation failed" }
        val problem = problem(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_INPUT, message)
        // Bean-validation failures are field-anchored too, same as InvalidFieldException.
        fieldErrors.firstOrNull()?.field?.let { problem.anchor(it) }
        return problem
    }

    private companion object {
        private val log = LoggerFactory.getLogger(WebControllerAdvice::class.java)
        private val missingCreatorProperty = Regex("Missing required creator property '(\\w+)'")

        /** Caps client-supplied text; control characters never get this far (StrictHttpFirewall). */
        private const val MAX_LOGGED_LENGTH = 300
    }

    /**
     * One line per request nothing serves, so scanner traffic shows its target, source and
     * client. The source IP is what [sourceIpOf] resolves behind the proxy.
     */
    private fun logProbe(outcome: String, request: HttpServletRequest) {
        val target = request.requestURI + (request.queryString?.let { "?$it" } ?: "")
        log.warn(
            "{} {} {} from {} (user agent \"{}\")",
            outcome,
            request.method,
            target.take(MAX_LOGGED_LENGTH),
            sourceIpOf(request),
            request.getHeader("User-Agent")?.take(MAX_LOGGED_LENGTH),
        )
    }

    /** Every field-anchored response funnels through here. */
    private fun ProblemDetail.anchor(field: String) {
        setProperty("field", field)
    }

    private fun problem(status: HttpStatus, ex: ApiException): ProblemDetail =
        problem(status, ex.code, ex.message ?: status.reasonPhrase)

    private fun problem(status: HttpStatus, code: ErrorCode, message: String): ProblemDetail =
        problemDetail(status, code, message)
}
