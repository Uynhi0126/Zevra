package com.zevra.backend

import com.zevra.backend.health.HealthController
import com.zevra.backend.health.HealthResponse
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.Mockito.mock
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.nio.file.Files
import java.time.Instant

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HealthIntegrationTest {

    @Autowired
    private lateinit var restTemplate: TestRestTemplate

    companion object {
        private val tempDir = Files.createTempDirectory("zevra-health-test").toFile().apply { deleteOnExit() }

        @JvmStatic
        @DynamicPropertySource
        fun registerProps(registry: DynamicPropertyRegistry) {
            registry.add("zevra.database.path") { tempDir.toPath().resolve("health.db").toString() }
            registry.add("zevra.jwt.secret") { "AAECAwQFBgcICQoLDA0ODxAREhMUFBUWFxgZGhscHR4=" }
            registry.add("zevra.jwt.issuer") { "zevra-test" }
            registry.add("zevra.jwt.audience") { "zevra-api-test" }
        }
    }

    @Test
    fun `GET api v1 health returns 200 UP with live database check and ISO UTC timestamp`() {
        val response = restTemplate.getForEntity("/api/v1/health", HealthResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val body = response.body
        assertNotNull(body)
        assertEquals("UP", body!!.status)
        assertEquals("UP", body.database)
        assertDoesNotThrow { Instant.parse(body.timestamp) }
    }

    @Test
    fun `legacy GET api health is not exposed`() {
        val response = restTemplate.getForEntity("/api/health", String::class.java)
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
    }

    @Test
    fun `GET api v1 health returns 503 DOWN without leaking stack trace or database path when database fails`() {
        val failingJdbc = mock(JdbcTemplate::class.java)
        val sensitiveError = DataAccessResourceFailureException(
            "SQLITE_CANTOPEN at C:\\private\\path\\zevra.db password=secret_token"
        )
        given(failingJdbc.queryForObject("SELECT 1", Int::class.java)).willThrow(sensitiveError)

        val mockMvc = MockMvcBuilders.standaloneSetup(HealthController(failingJdbc)).build()
        val mvcResult = mockMvc.perform(get("/api/v1/health"))
            .andExpect(status().isServiceUnavailable)
            .andExpect(jsonPath("$.status").value("DOWN"))
            .andExpect(jsonPath("$.database").value("DOWN"))
            .andExpect(jsonPath("$.timestamp").isString)
            .andReturn()

        val rawBody = mvcResult.response.contentAsString
        assertFalse(rawBody.contains("private"))
        assertFalse(rawBody.contains("zevra.db"))
        assertFalse(rawBody.contains("secret_token"))
        assertFalse(rawBody.contains("Exception"))
    }
}
