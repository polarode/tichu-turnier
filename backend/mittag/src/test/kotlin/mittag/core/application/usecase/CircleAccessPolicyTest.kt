package mittag.core.application.usecase

import mittag.core.domain.AccountId
import mittag.core.domain.CircleAccess
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.ForbiddenException
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * Pure unit test of the Circle access rule. Only the Owner role exists, so a non-Owner Account can
 * only be exercised here, directly, rather than through the use cases.
 */
class CircleAccessPolicyTest {

    private val fixture = CircleFixture()
    private val circle = fixture.create()
    private val policy = CircleAccessPolicy(fixture.admins)
    private val otherAdmin = AccountId("second-admin")

    @Test
    fun `the owner has owner access even when it is also a circle admin`() {
        assertEquals(CircleAccess.OWNER, policy.accessOf(fixture.owner.id, isOwner = true, circle = circle))
    }

    @Test
    fun `a non-owner circle admin of the circle has circle admin access`() {
        fixture.admins.add(circle.id, otherAdmin)

        assertEquals(CircleAccess.CIRCLE_ADMIN, policy.accessOf(otherAdmin, isOwner = false, circle = circle))
    }

    @Test
    fun `an account that is neither owner nor circle admin of the circle gets no access`() {
        assertNull(policy.accessOf(otherAdmin, isOwner = false, circle = circle))
    }

    @Test
    fun `circle admin rights do not carry over to another circle`() {
        val other = fixture.create(name = "Other Crew", slug = "other-crew")
        fixture.admins.add(other.id, otherAdmin)

        assertNull(policy.accessOf(otherAdmin, isOwner = false, circle = circle))
    }

    @Test
    fun `a shared login of the circle has shared login access to it`() {
        assertEquals(CircleAccess.SHARED_LOGIN, policy.require(SharedLoginActor(circle.id), circle))
    }

    @Test
    fun `a shared login of another circle is refused as forbidden`() {
        val other = fixture.create(name = "Other Crew", slug = "other-crew")

        assertFailsWith<ForbiddenException> { policy.require(SharedLoginActor(other.id), circle) }
    }
}
