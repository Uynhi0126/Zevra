package com.zevra.backend

import com.zevra.backend.auth.service.AuthService
import com.zevra.backend.user.dto.UserResponse
import com.zevra.backend.user.model.AccountStatus
import com.zevra.backend.user.model.UserRole
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.zevra.backend.security.JwtTokenService
import com.zevra.backend.user.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.HttpMethod
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.nio.file.Files
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthIntegrationTest {

    @Autowired
    private lateinit var restTemplate: TestRestTemplate

    @Autowired
    private lateinit var authService: AuthService

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @Autowired
    private lateinit var userRepository: UserRepository

    companion object {
        private val tempDir = Files.createTempDirectory("zevra-auth-test").toFile().apply { deleteOnExit() }

        @JvmStatic
        @DynamicPropertySource
        fun registerProps(registry: DynamicPropertyRegistry) {
            registry.add("zevra.database.path") { tempDir.toPath().resolve("auth.db").toString() }
            registry.add("zevra.auth.bcrypt-strength") { "4" }
            registry.add("zevra.jwt.secret") { "AAECAwQFBgcICQoLDA0ODxAREhMUFBUWFxgZGhscHR4=" }
            registry.add("zevra.jwt.issuer") { "zevra-test" }
            registry.add("zevra.jwt.audience") { "zevra-api-test" }
        }
    }

    private fun register(email: String, password: String = "ExamplePassword123!", fullName: String = "Nguyen Van A", extra: String = "") =
        restTemplate.postForEntity(
            "/api/v1/auth/register",
            jsonHttpEntity(
                """{"email":"$email","password":"$password","fullName":"$fullName","phoneNumber":"0901234567"$extra}"""
            ),
            String::class.java
        )

    private fun jsonHttpEntity(body: String): HttpEntity<String> =
        HttpEntity(body, HttpHeaders().apply { contentType = MediaType.APPLICATION_JSON })

    @Test
    fun `valid registration creates customer with BCrypt hash and safe response`() {
        val response = register("customer@example.com")

        assertEquals(HttpStatus.CREATED, response.statusCode)
        val body = response.body ?: error("Missing response body")
        assertFalse(body.contains("password"))
        assertFalse(body.contains("\$2"))
        assertTrue(body.contains("\"role\":\"CUSTOMER\""))

        val row = jdbc.queryForMap(
            "SELECT password_hash, role, status, full_name, phone_number FROM users WHERE email = 'customer@example.com'"
        )
        assertEquals("CUSTOMER", row["role"])
        assertEquals("ACTIVE", row["status"])
        assertEquals("Nguyen Van A", row["full_name"])
        assertEquals("0901234567", row["phone_number"])
        val hash = row["password_hash"].toString()
        assertTrue(hash.startsWith("\$2"))
        assertNotEquals("ExamplePassword123!", hash)
        assertTrue(passwordEncoder.matches("ExamplePassword123!", hash))
    }

    @Test
    fun `required fields invalid email and password limits are rejected`() {
        assertEquals(HttpStatus.BAD_REQUEST, restTemplate.postForEntity(
            "/api/v1/auth/register",
            jsonHttpEntity("""{"email":"","password":"","fullName":""}"""),
            String::class.java
        ).statusCode)

        assertEquals(HttpStatus.BAD_REQUEST, register("not-an-email").statusCode)
        assertEquals(HttpStatus.BAD_REQUEST, register("short@example.com", "short").statusCode)

        val tooLarge = "x".repeat(73)
        assertEquals(HttpStatus.BAD_REQUEST, register("large@example.com", tooLarge).statusCode)
    }

    @Test
    fun `duplicate and case-insensitive duplicate registrations return conflict`() {
        assertEquals(HttpStatus.CREATED, register("Duplicate@Example.com").statusCode)
        val duplicate = register("duplicate@example.COM")
        assertEquals(HttpStatus.CONFLICT, duplicate.statusCode)
        assertTrue(duplicate.body!!.contains("EMAIL_ALREADY_EXISTS"))
        assertEquals(
            1,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email = 'duplicate@example.com'",
                Int::class.java
            )
        )
    }

    @Test
    fun `concurrent duplicate registration has one winner`() {
        val executor = Executors.newFixedThreadPool(2)
        val tasks: List<Callable<Int>> = listOf(
            Callable { restTemplate.postForEntity("/api/v1/auth/register", jsonHttpEntity("""{"email":"race@example.com","password":"ExamplePassword123!","fullName":"Race User"}"""), String::class.java).statusCode.value() },
            Callable { restTemplate.postForEntity("/api/v1/auth/register", jsonHttpEntity("""{"email":"RACE@example.com","password":"ExamplePassword123!","fullName":"Race User"}"""), String::class.java).statusCode.value() }
        )
        val results: List<Future<Int>> = tasks.map { executor.submit(it) }
        val statuses = results.map { it.get() }
        executor.shutdown()

        assertEquals(1, statuses.count { it == 201 })
        assertEquals(1, statuses.count { it == 409 })
        assertEquals(
            1,
            jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = 'race@example.com'", Int::class.java)
        )
    }

    @Test
    fun `public role and status escalation are rejected`() {
        assertEquals(
            HttpStatus.BAD_REQUEST,
            register("role@example.com", extra = """, "role":"ADMIN"""").statusCode
        )
        assertEquals(
            HttpStatus.BAD_REQUEST,
            register("status@example.com", extra = """, "status":"DISABLED"""").statusCode
        )
    }

    @Test
    fun `credential verification supports all roles and rejects invalid states`() {
        val password = "CorrectPassword123!"
        val hash = passwordEncoder.encode(password)
        listOf(UserRole.CUSTOMER, UserRole.STAFF, UserRole.PROVIDER, UserRole.ADMIN).forEachIndexed { index, role ->
            jdbc.update(
                "INSERT INTO users(email,password_hash,role,status,full_name) VALUES (?, ?, ?, 'ACTIVE', ?)",
                "role$index@example.com",
                hash,
                role.name,
                "Role $index"
            )
            assertNotNull(authService.verifyCredentials("ROLE$index@EXAMPLE.COM", password))
        }

        assertNull(authService.verifyCredentials("role0@example.com", "WrongPassword123!"))
        assertNull(authService.verifyCredentials("unknown@example.com", "WrongPassword123!"))

        jdbc.update(
            "INSERT INTO users(email,password_hash,role,status,full_name) VALUES ('locked@example.com', ?, 'CUSTOMER', 'LOCKED', 'Locked')",
            hash
        )
        jdbc.update(
            "INSERT INTO users(email,password_hash,role,status,full_name) VALUES ('disabled@example.com', ?, 'CUSTOMER', 'DISABLED', 'Disabled')",
            hash
        )
        assertNull(authService.verifyCredentials("locked@example.com", password))
        assertNull(authService.verifyCredentials("disabled@example.com", password))
    }

    @Test
    fun `case-insensitive lookup and exact password characters are preserved`() {
        val password = " Password With Spaces "
        val hash = passwordEncoder.encode(password)
        jdbc.update(
            "INSERT INTO users(email,password_hash,role,status,full_name) VALUES ('exact@example.com', ?, 'CUSTOMER', 'ACTIVE', 'Exact')",
            hash
        )
        assertNotNull(authService.verifyCredentials("EXACT@EXAMPLE.COM", password))
        assertNull(authService.verifyCredentials("exact@example.com", password.trim()))
    }

    @Test
    fun `login issues JWT and profile resolves current active account`() {
        val email = "login@example.com"
        assertEquals(HttpStatus.CREATED, register(email).statusCode)
        val directUser = userRepository.findByEmailIgnoreCase(email)
            ?: error("Registered user missing")
        assertFalse(jwtTokenService.createAccessToken(directUser).accessToken.isBlank())

        val login = restTemplate.postForEntity(
            "/api/v1/auth/login",
            jsonHttpEntity("""{"email":"LOGIN@example.com","password":"ExamplePassword123!"}"""),
            String::class.java
        )
        assertEquals(HttpStatus.OK, login.statusCode)
        val json = objectMapper.readTree(login.body)
        val token = json.get("accessToken").asText()
        assertFalse(token.isBlank())
        assertEquals("Bearer", json.get("tokenType").asText())
        assertFalse(login.body!!.contains("password_hash"))

        val headers = HttpHeaders().apply { setBearerAuth(token) }
        val profile = restTemplate.exchange(
            "/api/v1/auth/me",
            HttpMethod.GET,
            HttpEntity.EMPTY,
            String::class.java
        )
        val withToken = restTemplate.exchange(
            "/api/v1/auth/me",
            HttpMethod.GET,
            HttpEntity<String>(headers),
            String::class.java
        )
        assertEquals(HttpStatus.UNAUTHORIZED, profile.statusCode)
        assertEquals(HttpStatus.OK, withToken.statusCode)
        assertTrue(withToken.body!!.contains("\"role\":\"CUSTOMER\""))
        assertTrue(withToken.body!!.contains("\"status\":\"ACTIVE\""))

        val tampered = "$token." + "tampered"
        val tamperedHeaders = HttpHeaders().apply { setBearerAuth(tampered) }
        val tamperedResponse = restTemplate.exchange(
            "/api/v1/auth/me",
            HttpMethod.GET,
            HttpEntity<String>(tamperedHeaders),
            String::class.java
        )
        assertEquals(HttpStatus.UNAUTHORIZED, tamperedResponse.statusCode)

        jdbc.update("UPDATE users SET role='STAFF' WHERE email='login@example.com'")
        val roleChanged = restTemplate.exchange(
            "/api/v1/auth/me",
            HttpMethod.GET,
            HttpEntity<String>(headers),
            String::class.java
        )
        assertEquals(HttpStatus.OK, roleChanged.statusCode)
        assertTrue(roleChanged.body!!.contains("\"role\":\"STAFF\""))

        jdbc.update("UPDATE users SET role='CUSTOMER', status='DISABLED' WHERE email='login@example.com'")
        val disabledResponse = restTemplate.exchange(
            "/api/v1/auth/me",
            HttpMethod.GET,
            HttpEntity<String>(headers),
            String::class.java
        )
        assertEquals(HttpStatus.UNAUTHORIZED, disabledResponse.statusCode)

        jdbc.update("UPDATE users SET status='LOCKED' WHERE email='login@example.com'")
        val lockedResponse = restTemplate.exchange(
            "/api/v1/auth/me",
            HttpMethod.GET,
            HttpEntity<String>(headers),
            String::class.java
        )
        assertEquals(HttpStatus.UNAUTHORIZED, lockedResponse.statusCode)

        jdbc.update("DELETE FROM users WHERE email='login@example.com'")
        val deletedResponse = restTemplate.exchange(
            "/api/v1/auth/me",
            HttpMethod.GET,
            HttpEntity<String>(headers),
            String::class.java
        )
        assertEquals(HttpStatus.UNAUTHORIZED, deletedResponse.statusCode)
    }

    @Test
    fun `login failures are generic and unknown locked and disabled accounts are denied`() {
        val email = "secure-login@example.com"
        assertEquals(HttpStatus.CREATED, register(email).statusCode)

        val incorrect = restTemplate.postForEntity(
            "/api/v1/auth/login",
            jsonHttpEntity("""{"email":"secure-login@example.com","password":"WrongPassword123!"}"""),
            String::class.java
        )
        val unknown = restTemplate.postForEntity(
            "/api/v1/auth/login",
            jsonHttpEntity("""{"email":"unknown-login@example.com","password":"ExamplePassword123!"}"""),
            String::class.java
        )
        assertEquals(HttpStatus.UNAUTHORIZED, incorrect.statusCode)
        assertEquals(HttpStatus.UNAUTHORIZED, unknown.statusCode)
        assertEquals(
            objectMapper.readTree(incorrect.body).get("error").get("code").asText(),
            objectMapper.readTree(unknown.body).get("error").get("code").asText()
        )

        val hash = passwordEncoder.encode("ExamplePassword123!")
        jdbc.update(
            "INSERT INTO users(email,password_hash,role,status,full_name) VALUES ('locked-login@example.com', ?, 'STAFF', 'LOCKED', 'Locked')",
            hash
        )
        jdbc.update(
            "INSERT INTO users(email,password_hash,role,status,full_name) VALUES ('disabled-login@example.com', ?, 'PROVIDER', 'DISABLED', 'Disabled')",
            hash
        )
        listOf("locked-login@example.com", "disabled-login@example.com").forEach {
            val response = restTemplate.postForEntity(
                "/api/v1/auth/login",
                jsonHttpEntity("""{"email":"$it","password":"ExamplePassword123!"}"""),
                String::class.java
            )
            assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        }

        val unspecified = restTemplate.getForEntity("/api/v1/not-defined", String::class.java)
        assertTrue(
            unspecified.statusCode == HttpStatus.UNAUTHORIZED ||
                unspecified.statusCode == HttpStatus.FORBIDDEN ||
                unspecified.statusCode == HttpStatus.NOT_FOUND
        )
    }

    @Test
    fun `role authorities use current database role and deny insufficient role`() {
        val customerEmail = "customer-role@example.com"
        assertEquals(HttpStatus.CREATED, register(customerEmail).statusCode)
        val customerLogin = restTemplate.postForEntity(
            "/api/v1/auth/login",
            jsonHttpEntity("""{"email":"customer-role@example.com","password":"ExamplePassword123!"}"""),
            String::class.java
        )
        val customerToken = objectMapper.readTree(customerLogin.body).get("accessToken").asText()
        val customerHeaders = HttpHeaders().apply { setBearerAuth(customerToken) }
        val denied = restTemplate.exchange(
            "/test/auth/admin",
            HttpMethod.GET,
            HttpEntity<String>(customerHeaders),
            String::class.java
        )
        assertEquals(HttpStatus.FORBIDDEN, denied.statusCode)

        val hash = passwordEncoder.encode("ExamplePassword123!")
        jdbc.update(
            "INSERT INTO users(email,password_hash,role,status,full_name) VALUES ('admin-role@example.com', ?, 'ADMIN', 'ACTIVE', 'Admin')",
            hash
        )
        val adminLogin = restTemplate.postForEntity(
            "/api/v1/auth/login",
            jsonHttpEntity("""{"email":"admin-role@example.com","password":"ExamplePassword123!"}"""),
            String::class.java
        )
        assertEquals(HttpStatus.OK, adminLogin.statusCode)
        val adminToken = objectMapper.readTree(adminLogin.body).get("accessToken").asText()
        val adminHeaders = HttpHeaders().apply { setBearerAuth(adminToken) }
        val allowed = restTemplate.exchange(
            "/test/auth/admin",
            HttpMethod.GET,
            HttpEntity<String>(adminHeaders),
            String::class.java
        )
        assertEquals(HttpStatus.OK, allowed.statusCode)
    }
}
