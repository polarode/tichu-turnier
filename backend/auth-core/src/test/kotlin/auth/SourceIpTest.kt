package auth

import org.springframework.mock.web.MockHttpServletRequest
import kotlin.test.Test
import kotlin.test.assertEquals

class SourceIpTest {

    @Test
    fun `the right-most X-Forwarded-For entry is the source address`() {
        val request = MockHttpServletRequest().apply {
            addHeader("X-Forwarded-For", "203.0.113.99, 198.51.100.7")
            remoteAddr = "10.0.0.2"
        }

        assertEquals("198.51.100.7", sourceIpOf(request))
    }

    @Test
    fun `without the header the direct remote address is the source address`() {
        val request = MockHttpServletRequest().apply { remoteAddr = "10.0.0.2" }

        assertEquals("10.0.0.2", sourceIpOf(request))
    }
}
