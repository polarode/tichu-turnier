package mittag.core.infra.rest

import com.jayway.jsonpath.JsonPath
import jakarta.servlet.http.Cookie
import mittag.main.Application
import mittag.testsupport.OWNER_EMAIL_PROPERTY
import mittag.testsupport.OWNER_HASH_PROPERTY
import mittag.testsupport.PostgresBackedIntegrationTest
import mittag.testsupport.ownerSession
import mittag.core.domain.CircleRepository
import mittag.core.domain.PasswordHasher
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/** The prefix of every bcrypt hash; a response body containing it would leak a hash. */
private const val BCRYPT_PREFIX = "\$2"

/**
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and drives the
 * Circle endpoints over MockMvc, logged in as the configured Owner. The database and the context are
 * shared by every test in the JVM, so each test names its Circles with a fresh slug.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class CircleControllerIntegrationTest(
    @Autowired private val context: WebApplicationContext,
    @Autowired private val circles: CircleRepository,
    @Autowired private val passwordHasher: PasswordHasher,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    private val owner: Cookie by lazy { mockMvc.ownerSession() }

    private fun uniqueSlug(): String = "c-${UUID.randomUUID().toString().take(12)}"

    private fun createCircle(name: String, slug: String, password: String = PASSWORD): ResultActions =
        mockMvc.perform(
            post("/api/circles")
                .cookie(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"$name","slug":"$slug","password":"$password"}"""),
        )

    private fun getCircle(slug: String): ResultActions = mockMvc.perform(get("/api/circles/$slug").cookie(owner))

    @Test
    fun `creating a circle answers 201 with its id, slug and name`() {
        val slug = uniqueSlug()

        createCircle(name = "Lunch Crew", slug = slug)
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").isNotEmpty)
            .andExpect(jsonPath("$.slug").value(slug))
            .andExpect(jsonPath("$.name").value("Lunch Crew"))
    }

    @Test
    fun `the owner lists every circle sorted by name, ignoring case`() {
        val tag = UUID.randomUUID().toString().take(8)
        val zebraSlug = uniqueSlug()
        val alphaSlug = uniqueSlug()
        createCircle(name = "Zebra $tag", slug = zebraSlug).andExpect(status().isCreated)
        createCircle(name = "alpha $tag", slug = alphaSlug).andExpect(status().isCreated)

        // The database is shared, so only the two circles of this test are compared.
        val body = mockMvc.perform(get("/api/circles").cookie(owner))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        val ours = JsonPath.read<List<String>>(body, "$[*].slug").filter { it == zebraSlug || it == alphaSlug }

        assertEquals(listOf(alphaSlug, zebraSlug), ours)
    }

    @Test
    fun `the owner reads a circle by slug with the owner access`() {
        val slug = uniqueSlug()
        createCircle(name = "Lunch Crew", slug = slug).andExpect(status().isCreated)

        getCircle(slug)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.slug").value(slug))
            .andExpect(jsonPath("$.name").value("Lunch Crew"))
            .andExpect(jsonPath("$.access").value("OWNER"))
    }

    @Test
    fun `reading an unknown slug answers 404 not found`() {
        getCircle(uniqueSlug())
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
    }

    @Test
    fun `without a session the circle endpoints answer 401 unauthenticated`() {
        mockMvc.perform(get("/api/circles"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))

        val slug = uniqueSlug()
        createCircle(name = "Lunch Crew", slug = slug).andExpect(status().isCreated)
        mockMvc.perform(get("/api/circles/$slug"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `a malformed slug is refused at the slug field with 400 invalid input`() {
        createCircle(name = "Lunch Crew", slug = "Bad_Slug")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
            .andExpect(jsonPath("$.field").value("slug"))
    }

    @Test
    fun `a slug already in use is refused at the slug field with 409 slug taken`() {
        val slug = uniqueSlug()
        createCircle(name = "First", slug = slug).andExpect(status().isCreated)

        createCircle(name = "Second", slug = slug)
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("SLUG_TAKEN"))
            .andExpect(jsonPath("$.field").value("slug"))
    }

    @Test
    fun `a short password is refused at the password field with 400 invalid input`() {
        createCircle(name = "Lunch Crew", slug = uniqueSlug(), password = "short")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
            .andExpect(jsonPath("$.field").value("password"))
    }

    @Test
    fun `a body missing a required member answers 400 invalid input`() {
        mockMvc.perform(
            post("/api/circles")
                .cookie(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Lunch Crew","slug":"${uniqueSlug()}"}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
    }

    @Test
    fun `renaming a circle changes its name and ignores a slug in the body`() {
        val slug = uniqueSlug()
        createCircle(name = "Old Name", slug = slug).andExpect(status().isCreated)

        mockMvc.perform(
            patch("/api/circles/$slug")
                .cookie(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"  New Name  ","slug":"${uniqueSlug()}"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.slug").value(slug))
            .andExpect(jsonPath("$.name").value("New Name"))

        getCircle(slug).andExpect(status().isOk).andExpect(jsonPath("$.name").value("New Name"))
    }

    @Test
    fun `setting a shared login password answers 204 and replaces the stored hash`() {
        val slug = uniqueSlug()
        createCircle(name = "Lunch Crew", slug = slug).andExpect(status().isCreated)
        val newPassword = "a fresh password"

        mockMvc.perform(
            put("/api/circles/$slug/shared-login")
                .cookie(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"password":"$newPassword"}"""),
        ).andExpect(status().isNoContent)

        val hash = circles.findBySlug(slug)!!.sharedLoginPasswordHash
        assertTrue(passwordHasher.matches(newPassword, hash), "the new password is the stored one")
        assertFalse(passwordHasher.matches(PASSWORD, hash), "the old password no longer matches")
    }

    @Test
    fun `no circle response carries the password hash`() {
        val slug = uniqueSlug()

        val created = createCircle(name = "Lunch Crew", slug = slug)
            .andExpect(status().isCreated)
            .andReturn().response.contentAsString
        val read = getCircle(slug).andExpect(status().isOk).andReturn().response.contentAsString
        val renamed = mockMvc.perform(
            patch("/api/circles/$slug")
                .cookie(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Renamed"}"""),
        ).andExpect(status().isOk).andReturn().response.contentAsString

        listOf(created, read, renamed).forEach { body ->
            assertFalse(body.contains(BCRYPT_PREFIX), "no bcrypt hash in the body: $body")
            assertFalse(body.contains("sharedLoginPasswordHash"), "no hash member in the body: $body")
        }
    }
}
