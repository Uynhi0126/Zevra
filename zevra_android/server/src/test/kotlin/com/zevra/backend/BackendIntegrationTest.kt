package com.zevra.backend

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@SpringBootTest
@AutoConfigureMockMvc
class BackendIntegrationTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper

    companion object {
        private val tempDir = Files.createTempDirectory("zevra-backend-test").toFile()

        @JvmStatic
        @DynamicPropertySource
        fun props(registry: DynamicPropertyRegistry) {
            registry.add("zevra.database.path") { "${tempDir.absolutePath}/test.db" }
            registry.add("zevra.jwt.secret") { "dGVzdC1vbmx5LXNlY3JldC1rZXktZm9yLXpldnJhLWludGVncmF0aW9uLXRlc3RzLTAxMjM0NTY3ODk=" }
            registry.add("zevra.admin.email") { "admin@zevra.test" }
            registry.add("zevra.admin.password") { "AdminPassword123" }
            registry.add("zevra.admin.full-name") { "Test Admin" }
        }
    }

    private fun call(
        method: HttpMethod, path: String, token: String? = null, body: Any? = null
    ): Pair<HttpStatus, JsonNode> {
        var builder = request(method, path).contentType(MediaType.APPLICATION_JSON)
        if (token != null) builder = builder.header("Authorization", "Bearer $token")
        if (body != null) builder = builder.content(mapper.writeValueAsString(body))
        val response = mockMvc.perform(builder).andReturn().response
        val text = response.contentAsString
        val json = if (text.isBlank()) mapper.createObjectNode() else mapper.readTree(text)
        return HttpStatus.valueOf(response.status) to json
    }

    private fun login(email: String, password: String): String {
        val (status, json) = call(
            HttpMethod.POST, "/api/v1/auth/login", null,
            mapOf("email" to email, "password" to password)
        )
        assertEquals(HttpStatus.OK, status, json.toString())
        return json.get("accessToken").asText()
    }

    private fun tomorrowAt(hour: Int, minute: Int = 0): String {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val instant = LocalDate.now(zone).plusDays(1)
            .atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant()
        return DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
            .withZone(ZoneId.of("UTC")).format(instant)
    }

    private fun allWeekHours(): Map<String, Any> = mapOf(
        "hours" to (1..7).map {
            mapOf("dayOfWeek" to it, "openTime" to "08:00", "closeTime" to "20:00")
        }
    )

    private fun createApprovedBusiness(
        adminToken: String, providerToken: String, categoryId: Long, name: String
    ): Long {
        val (createStatus, business) = call(
            HttpMethod.POST, "/api/v1/provider/businesses", providerToken,
            mapOf(
                "name" to name, "categoryId" to categoryId,
                "description" to "Test business", "phoneNumber" to "0900000000",
                "provinceName" to "Ho Chi Minh", "wardName" to "Ben Nghe",
                "addressDetail" to "1 Test Street",
                "latitude" to 10.77, "longitude" to 106.70,
                "avatarUrl" to "https://example.com/avatar.jpg"
            )
        )
        assertEquals(HttpStatus.CREATED, createStatus, business.toString())
        val businessId = business.get("id").asLong()
        val (hoursStatus, hoursJson) = call(
            HttpMethod.PUT, "/api/v1/provider/businesses/$businessId/hours",
            providerToken, allWeekHours()
        )
        assertEquals(HttpStatus.OK, hoursStatus, hoursJson.toString())
        val (submitStatus, submitJson) = call(
            HttpMethod.POST, "/api/v1/provider/businesses/$businessId/submit", providerToken
        )
        assertEquals(HttpStatus.OK, submitStatus, submitJson.toString())
        val (approveStatus, approveJson) = call(
            HttpMethod.POST, "/api/v1/admin/businesses/$businessId/approve", adminToken
        )
        assertEquals(HttpStatus.OK, approveStatus, approveJson.toString())
        return businessId
    }

    @Test
    fun `full beauty and food drink workflow`() {
        val adminToken = login("admin@zevra.test", "AdminPassword123")

        val (providerStatus, providerJson) = call(
            HttpMethod.POST, "/api/v1/admin/providers", adminToken,
            mapOf(
                "email" to "provider@zevra.test", "password" to "ProviderPassword123",
                "fullName" to "Test Provider", "phoneNumber" to "0900000001"
            )
        )
        assertEquals(HttpStatus.CREATED, providerStatus, providerJson.toString())
        val providerToken = login("provider@zevra.test", "ProviderPassword123")

        // Categories are public.
        val (catStatus, categories) = call(HttpMethod.GET, "/api/v1/categories")
        assertEquals(HttpStatus.OK, catStatus)
        assertEquals(8, categories.size())
        val beautyCategory = categories.first { it.get("domain").asText() == "BEAUTY" }
            .get("id").asLong()
        val fdCategory = categories.first { it.get("domain").asText() == "FOOD_DRINK" }
            .get("id").asLong()

        val beautyId = createApprovedBusiness(
            adminToken, providerToken, beautyCategory, "Beauty Test"
        )

        // Public discovery sees the approved business.
        val (_, publicList) = call(HttpMethod.GET, "/api/v1/businesses?domain=BEAUTY")
        assertTrue(publicList.get("items").any { it.get("id").asLong() == beautyId })

        // Service + staff setup.
        val (serviceStatus, serviceJson) = call(
            HttpMethod.POST, "/api/v1/provider/businesses/$beautyId/services", providerToken,
            mapOf(
                "name" to "Haircut", "description" to "Cut",
                "priceVnd" to 150000, "durationMinutes" to 60
            )
        )
        assertEquals(HttpStatus.CREATED, serviceStatus, serviceJson.toString())
        val serviceId = serviceJson.get("id").asLong()

        val (staffStatus, staffJson) = call(
            HttpMethod.POST, "/api/v1/provider/businesses/$beautyId/staff", providerToken,
            mapOf(
                "email" to "staff@zevra.test", "password" to "StaffPassword123",
                "fullName" to "Test Staff", "phoneNumber" to "0900000002"
            )
        )
        assertEquals(HttpStatus.CREATED, staffStatus, staffJson.toString())
        val staffId = staffJson.get("id").asLong()

        val (assignStatus, assignJson) = call(
            HttpMethod.PUT,
            "/api/v1/provider/businesses/$beautyId/staff/$staffId/services",
            providerToken, mapOf("serviceIds" to listOf(serviceId))
        )
        assertEquals(HttpStatus.OK, assignStatus, assignJson.toString())
        val (staffHoursStatus, staffHoursJson) = call(
            HttpMethod.PUT,
            "/api/v1/provider/businesses/$beautyId/staff/$staffId/working-hours",
            providerToken, allWeekHours()
        )
        assertEquals(HttpStatus.OK, staffHoursStatus, staffHoursJson.toString())

        // Customer register + login.
        val (registerStatus, registerJson) = call(
            HttpMethod.POST, "/api/v1/auth/register", null,
            mapOf(
                "email" to "customer@zevra.test", "password" to "CustomerPassword123",
                "fullName" to "Test Customer", "phoneNumber" to "0900000003"
            )
        )
        assertEquals(HttpStatus.CREATED, registerStatus, registerJson.toString())
        val customerToken = login("customer@zevra.test", "CustomerPassword123")
        val startAt = tomorrowAt(10)

        val (_, availability) = call(
            HttpMethod.GET,
            "/api/v1/availability/beauty?businessId=$beautyId&staffId=$staffId" +
                "&serviceIds=$serviceId&startAt=$startAt"
        )
        assertTrue(availability.get("available").asBoolean(), availability.toString())
        assertEquals(150000, availability.get("totalPriceVnd").asLong())

        val (bookingStatus, bookingJson) = call(
            HttpMethod.POST, "/api/v1/bookings/beauty", customerToken,
            mapOf(
                "businessId" to beautyId, "serviceIds" to listOf(serviceId),
                "staffId" to staffId, "startAt" to startAt
            )
        )
        assertEquals(HttpStatus.CREATED, bookingStatus, bookingJson.toString())
        assertEquals("CONFIRMED", bookingJson.get("status").asText())
        assertEquals(150000, bookingJson.get("totalPriceVnd").asLong())
        assertEquals("Haircut", bookingJson.get("services")[0].get("serviceName").asText())
        val bookingId = bookingJson.get("id").asLong()

        // Overlapping booking for same staff conflicts.
        val (conflictStatus, conflictJson) = call(
            HttpMethod.POST, "/api/v1/bookings/beauty", customerToken,
            mapOf(
                "businessId" to beautyId, "serviceIds" to listOf(serviceId),
                "staffId" to staffId, "startAt" to tomorrowAt(10, 30)
            )
        )
        assertEquals(HttpStatus.CONFLICT, conflictStatus, conflictJson.toString())

        // Staff cannot cancel.
        val staffToken = login("staff@zevra.test", "StaffPassword123")
        val (staffCancelStatus, _) = call(
            HttpMethod.POST, "/api/v1/bookings/$bookingId/cancel", staffToken,
            mapOf("reason" to "nope")
        )
        assertEquals(HttpStatus.FORBIDDEN, staffCancelStatus)

        // Completion before start is denied for provider.
        val (earlyCompleteStatus, _) = call(
            HttpMethod.POST, "/api/v1/bookings/$bookingId/complete", providerToken
        )
        assertEquals(HttpStatus.CONFLICT, earlyCompleteStatus)

        // Customer cancels (>=2h before), then rebooks the freed slot.
        val (cancelStatus, cancelJson) = call(
            HttpMethod.POST, "/api/v1/bookings/$bookingId/cancel", customerToken,
            mapOf<String, String>()
        )
        assertEquals(HttpStatus.OK, cancelStatus, cancelJson.toString())
        assertEquals("CANCELLED", cancelJson.get("status").asText())

        val (rebookStatus, rebookJson) = call(
            HttpMethod.POST, "/api/v1/bookings/beauty", customerToken,
            mapOf(
                "businessId" to beautyId, "serviceIds" to listOf(serviceId),
                "staffId" to staffId, "startAt" to startAt
            )
        )
        assertEquals(HttpStatus.CREATED, rebookStatus, rebookJson.toString())
        val rebookedId = rebookJson.get("id").asLong()

        // Review before completion is denied.
        val (earlyReviewStatus, _) = call(
            HttpMethod.POST, "/api/v1/bookings/$rebookedId/review", customerToken,
            mapOf("rating" to 5, "comment" to "Great")
        )
        assertEquals(HttpStatus.CONFLICT, earlyReviewStatus)

        // Admin exception completes with reason; history is recorded.
        val (exceptionStatus, exceptionJson) = call(
            HttpMethod.POST, "/api/v1/admin/bookings/$rebookedId/exception", adminToken,
            mapOf("action" to "COMPLETE", "reason" to "Test completion")
        )
        assertEquals(HttpStatus.OK, exceptionStatus, exceptionJson.toString())
        assertEquals("COMPLETED", exceptionJson.get("status").asText())

        val (_, history) = call(
            HttpMethod.GET, "/api/v1/bookings/$rebookedId/history", customerToken
        )
        assertTrue(history.size() >= 2, history.toString())

        // Review after completion; duplicate denied.
        val (reviewStatus, reviewJson) = call(
            HttpMethod.POST, "/api/v1/bookings/$rebookedId/review", customerToken,
            mapOf("rating" to 5, "comment" to "Great")
        )
        assertEquals(HttpStatus.CREATED, reviewStatus, reviewJson.toString())
        val (dupReviewStatus, _) = call(
            HttpMethod.POST, "/api/v1/bookings/$rebookedId/review", customerToken,
            mapOf("rating" to 4, "comment" to "Again")
        )
        assertEquals(HttpStatus.CONFLICT, dupReviewStatus)

        // Favorite add is idempotent; remove works.
        val (favStatus, favJson) = call(
            HttpMethod.POST, "/api/v1/favorites", customerToken,
            mapOf("businessId" to beautyId)
        )
        assertEquals(HttpStatus.OK, favStatus, favJson.toString())
        val (_, favAgain) = call(
            HttpMethod.POST, "/api/v1/favorites", customerToken,
            mapOf("businessId" to beautyId)
        )
        assertTrue(favAgain.get("isFavorite").asBoolean())
        val (_, favRemoved) = call(
            HttpMethod.DELETE, "/api/v1/favorites/$beautyId", customerToken
        )
        assertEquals(false, favRemoved.get("isFavorite").asBoolean())

        // ---- Food & Drink ----
        val fdId = createApprovedBusiness(adminToken, providerToken, fdCategory, "FD Test")
        val (areaStatus, areaJson) = call(
            HttpMethod.POST, "/api/v1/provider/businesses/$fdId/dining-areas", providerToken,
            mapOf("name" to "Indoor")
        )
        assertEquals(HttpStatus.CREATED, areaStatus, areaJson.toString())
        val areaId = areaJson.get("id").asLong()
        for ((code, capacity) in listOf("T1" to 2, "T2" to 4)) {
            val (tableStatus, tableJson) = call(
                HttpMethod.POST, "/api/v1/provider/businesses/$fdId/dining-tables",
                providerToken,
                mapOf("code" to code, "diningAreaId" to areaId, "capacity" to capacity)
            )
            assertEquals(HttpStatus.CREATED, tableStatus, tableJson.toString())
        }
        val (menuStatus, menuJson) = call(
            HttpMethod.POST, "/api/v1/provider/businesses/$fdId/menu-previews", providerToken,
            mapOf("imageUrl" to "https://example.com/menu.jpg", "sortOrder" to 0)
        )
        assertEquals(HttpStatus.CREATED, menuStatus, menuJson.toString())

        val fdStart = tomorrowAt(18)
        val (fdBookingStatus, fdBookingJson) = call(
            HttpMethod.POST, "/api/v1/bookings/food-drink", customerToken,
            mapOf(
                "businessId" to fdId, "diningAreaId" to areaId,
                "partySize" to 3, "startAt" to fdStart
            )
        )
        assertEquals(HttpStatus.CREATED, fdBookingStatus, fdBookingJson.toString())
        assertEquals(90, fdBookingJson.get("durationMinutes").asInt())
        // Smallest suitable table (capacity 4) is allocated.
        val allocatedTable = fdBookingJson.get("diningTableId").asLong()
        assertTrue(allocatedTable > 0)

        // Party of 5 exceeds every table.
        val (tooBigStatus, _) = call(
            HttpMethod.POST, "/api/v1/bookings/food-drink", customerToken,
            mapOf(
                "businessId" to fdId, "diningAreaId" to areaId,
                "partySize" to 5, "startAt" to tomorrowAt(12)
            )
        )
        assertEquals(HttpStatus.CONFLICT, tooBigStatus)

        // Cross-tenant: another provider cannot see the business.
        call(
            HttpMethod.POST, "/api/v1/admin/providers", adminToken,
            mapOf(
                "email" to "provider2@zevra.test", "password" to "ProviderPassword123",
                "fullName" to "Other Provider"
            )
        )
        val otherProviderToken = login("provider2@zevra.test", "ProviderPassword123")
        val (crossStatus, _) = call(
            HttpMethod.GET, "/api/v1/provider/businesses/$beautyId", otherProviderToken
        )
        assertEquals(HttpStatus.FORBIDDEN, crossStatus)

        // Unauthenticated booking is rejected.
        val (unauthStatus, _) = call(
            HttpMethod.POST, "/api/v1/bookings/beauty", null,
            mapOf(
                "businessId" to beautyId, "serviceIds" to listOf(serviceId),
                "staffId" to staffId, "startAt" to tomorrowAt(14)
            )
        )
        assertEquals(HttpStatus.UNAUTHORIZED, unauthStatus)
    }
}
