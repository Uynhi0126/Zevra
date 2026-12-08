package com.zevra.backend

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@SpringBootTest
@AutoConfigureMockMvc
class StaffPortalIntegrationTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var jdbc: JdbcTemplate

    companion object {
        private val tempDir = Files.createTempDirectory("zevra-staff-portal-test").toFile()

        @JvmStatic
        @DynamicPropertySource
        fun props(registry: DynamicPropertyRegistry) {
            registry.add("zevra.database.path") { "${tempDir.absolutePath}/staff_test.db" }
            registry.add("zevra.jwt.secret") { "c3RhZmYtcG9ydGFsLXRlc3Qtc2VjcmV0LWtleS0zMi1ieXRlcy0xMjM0NTY=" }
            registry.add("zevra.admin.email") { "admin.stafftest@zevra.test" }
            registry.add("zevra.admin.password") { "AdminPass#2026" }
            registry.add("zevra.admin.full-name") { "Staff Test Admin" }
            registry.add("zevra.auth.bcrypt-strength") { "4" }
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

    private fun tomorrowAt(hour: Int): String {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val instant = LocalDate.now(zone).plusDays(1)
            .atTime(LocalTime.of(hour, 0)).atZone(zone).toInstant()
        return DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
            .withZone(ZoneId.of("UTC")).format(instant)
    }

    @Test
    fun `staff portal isolation completion lifecycle and role guards`() {
        val adminToken = login("admin.stafftest@zevra.test", "AdminPass#2026")

        // Provision Provider
        val (provCreateStatus, _) = call(
            HttpMethod.POST, "/api/v1/admin/providers", adminToken,
            mapOf(
                "email" to "provider.stafftest@zevra.test",
                "password" to "ProvPass#2026",
                "fullName" to "Provider Staff Test",
                "phoneNumber" to "0901000001"
            )
        )
        assertEquals(HttpStatus.CREATED, provCreateStatus)
        val provToken = login("provider.stafftest@zevra.test", "ProvPass#2026")

        // Create & approve Beauty business
        val (_, cats) = call(HttpMethod.GET, "/api/v1/categories?domain=BEAUTY")
        val catId = cats[0].get("id").asLong()
        val (_, biz) = call(
            HttpMethod.POST, "/api/v1/provider/businesses", provToken,
            mapOf(
                "name" to "Beauty Staff Portal Test",
                "categoryId" to catId,
                "description" to "Test salon",
                "phoneNumber" to "0901000002",
                "provinceName" to "TP. Hồ Chí Minh",
                "wardName" to "Bến Nghé",
                "addressDetail" to "1 Lê Lợi",
                "latitude" to 10.77,
                "longitude" to 106.70,
                "avatarUrl" to "https://example.test/salon.jpg"
            )
        )
        val bizId = biz.get("id").asLong()
        val hours = mapOf("hours" to (1..7).map { mapOf("dayOfWeek" to it, "openTime" to "08:00", "closeTime" to "20:00") })
        call(HttpMethod.PUT, "/api/v1/provider/businesses/$bizId/hours", provToken, hours)
        val (_, svc) = call(
            HttpMethod.POST, "/api/v1/provider/businesses/$bizId/services", provToken,
            mapOf("name" to "Cắt tóc", "description" to "Cắt tạo kiểu", "priceVnd" to 200000, "durationMinutes" to 60)
        )
        val svcId = svc.get("id").asLong()

        // Create 2 Staff
        val (_, stf1) = call(
            HttpMethod.POST, "/api/v1/provider/businesses/$bizId/staff", provToken,
            mapOf("email" to "staff1.portal@zevra.test", "password" to "StaffPass#2026", "fullName" to "Nhân Viên Một", "phoneNumber" to "0901000011")
        )
        val (_, stf2) = call(
            HttpMethod.POST, "/api/v1/provider/businesses/$bizId/staff", provToken,
            mapOf("email" to "staff2.portal@zevra.test", "password" to "StaffPass#2026", "fullName" to "Nhân Viên Hai", "phoneNumber" to "0901000012")
        )
        val staff1Id = stf1.get("id").asLong()
        val staff2Id = stf2.get("id").asLong()

        for (sid in listOf(staff1Id, staff2Id)) {
            call(HttpMethod.PUT, "/api/v1/provider/businesses/$bizId/staff/$sid/services", provToken, mapOf("serviceIds" to listOf(svcId)))
            call(HttpMethod.PUT, "/api/v1/provider/businesses/$bizId/staff/$sid/working-hours", provToken, hours)
        }
        call(HttpMethod.POST, "/api/v1/provider/businesses/$bizId/submit", provToken)
        call(HttpMethod.POST, "/api/v1/admin/businesses/$bizId/approve", adminToken)

        // Register Customer & book with Staff 1
        call(
            HttpMethod.POST, "/api/v1/auth/register", null,
            mapOf("email" to "cust.stafftest@zevra.test", "password" to "CustPass#2026", "fullName" to "Khách Hàng A", "phoneNumber" to "0901000099")
        )
        val custToken = login("cust.stafftest@zevra.test", "CustPass#2026")
        val (bkStatus, bk) = call(
            HttpMethod.POST, "/api/v1/bookings/beauty", custToken,
            mapOf("businessId" to bizId, "serviceIds" to listOf(svcId), "staffId" to staff1Id, "startAt" to tomorrowAt(10))
        )
        assertEquals(HttpStatus.CREATED, bkStatus, bk.toString())
        val bookingId = bk.get("id").asLong()

        val staff1Token = login("staff1.portal@zevra.test", "StaffPass#2026")
        val staff2Token = login("staff2.portal@zevra.test", "StaffPass#2026")

        // 1. Staff 1 /api/v1/staff/me
        val (meStatus, meJson) = call(HttpMethod.GET, "/api/v1/staff/me", staff1Token)
        assertEquals(HttpStatus.OK, meStatus)
        assertEquals("Nhân Viên Một", meJson.get("fullName").asText())
        assertEquals("Beauty Staff Portal Test", meJson.get("business").get("name").asText())
        assertEquals(1, meJson.get("services").size())
        assertEquals(7, meJson.get("workingHours").size())
        assertEquals(1L, meJson.get("upcomingBookingCount").asLong())

        // 2. Non-STAFF roles blocked on /api/v1/staff/*
        assertEquals(HttpStatus.FORBIDDEN, call(HttpMethod.GET, "/api/v1/staff/me", adminToken).first)
        assertEquals(HttpStatus.FORBIDDEN, call(HttpMethod.GET, "/api/v1/staff/me", provToken).first)
        assertEquals(HttpStatus.FORBIDDEN, call(HttpMethod.GET, "/api/v1/staff/bookings", custToken).first)

        // 3. Staff 1 sees own booking; Staff 2 sees 0 and gets 404 on detail/complete
        val (s1ListStatus, s1List) = call(HttpMethod.GET, "/api/v1/staff/bookings?scope=upcoming", staff1Token)
        assertEquals(HttpStatus.OK, s1ListStatus)
        assertEquals(1L, s1List.get("total").asLong())
        assertEquals("Khách Hàng A", s1List.get("items")[0].get("customerName").asText())

        val (s1DetailStatus, s1Detail) = call(HttpMethod.GET, "/api/v1/staff/bookings/$bookingId", staff1Token)
        assertEquals(HttpStatus.OK, s1DetailStatus)
        assertEquals(bookingId, s1Detail.get("id").asLong())

        val (_, s2List) = call(HttpMethod.GET, "/api/v1/staff/bookings", staff2Token)
        assertEquals(0L, s2List.get("total").asLong())
        assertEquals(HttpStatus.NOT_FOUND, call(HttpMethod.GET, "/api/v1/staff/bookings/$bookingId", staff2Token).first)
        assertEquals(HttpStatus.NOT_FOUND, call(HttpMethod.POST, "/api/v1/bookings/$bookingId/complete", staff2Token).first)

        // 4. Staff cannot cancel or reassign or access provider routes
        assertEquals(HttpStatus.FORBIDDEN, call(HttpMethod.POST, "/api/v1/bookings/$bookingId/cancel", staff1Token, mapOf("reason" to "test")).first)
        assertEquals(HttpStatus.FORBIDDEN, call(HttpMethod.POST, "/api/v1/bookings/$bookingId/reassign-staff", staff1Token, mapOf("staffId" to staff2Id)).first)
        assertEquals(HttpStatus.FORBIDDEN, call(HttpMethod.GET, "/api/v1/provider/businesses", staff1Token).first)

        // 5. Early completion blocked (409)
        assertEquals(HttpStatus.CONFLICT, call(HttpMethod.POST, "/api/v1/bookings/$bookingId/complete", staff1Token).first)

        // 6. Timely completion allowed (insert a CONFIRMED Beauty booking whose start_at is on a past :00:00 boundary)
        val utcFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneId.of("UTC"))
        val pastStartInstant = Instant.now().truncatedTo(ChronoUnit.HOURS).minus(1, ChronoUnit.HOURS)
        val pastStart = utcFmt.format(pastStartInstant)
        val futureEnd = utcFmt.format(pastStartInstant.plus(45, ChronoUnit.MINUTES))
        val custId = jdbc.queryForObject("SELECT customer_id FROM bookings WHERE id = ?", Long::class.java, bookingId)!!
        jdbc.update(
            """INSERT INTO bookings(customer_id,business_id,booking_type,status,start_at,end_at,
               duration_minutes,total_price_vnd,staff_id)
               VALUES (?,?, 'BEAUTY','CONFIRMED',?,?,45,200000,?)""",
            custId, bizId, pastStart, futureEnd, staff1Id
        )
        val startedBookingId = jdbc.queryForObject("SELECT MAX(id) FROM bookings", Long::class.java)!!

        val (completeStatus, completed) = call(HttpMethod.POST, "/api/v1/bookings/$startedBookingId/complete", staff1Token)
        assertEquals(HttpStatus.OK, completeStatus, completed.toString())
        assertEquals("COMPLETED", completed.get("status").asText())

        // Verify synced to Customer & Provider
        val (_, custDetail) = call(HttpMethod.GET, "/api/v1/bookings/$startedBookingId", custToken)
        assertEquals("COMPLETED", custDetail.get("status").asText())
        val (_, provDetail) = call(HttpMethod.GET, "/api/v1/bookings/$startedBookingId", provToken)
        assertEquals("COMPLETED", provDetail.get("status").asText())

        // 7. Deactivating Staff blocks access (401) and excludes from availability
        val (deactStatus, _) = call(
            HttpMethod.PATCH, "/api/v1/provider/businesses/$bizId/staff/$staff1Id/active",
            provToken, mapOf("isActive" to false)
        )
        assertEquals(HttpStatus.OK, deactStatus)
        assertEquals(HttpStatus.UNAUTHORIZED, call(HttpMethod.GET, "/api/v1/staff/me", staff1Token).first)
        val (availStatus, availJson) = call(
            HttpMethod.GET,
            "/api/v1/availability/beauty?businessId=$bizId&staffId=$staff1Id&serviceIds=$svcId&startAt=${tomorrowAt(14)}"
        )
        assertEquals(HttpStatus.OK, availStatus)
        assertTrue(!availJson.get("available").asBoolean())
        assertEquals("RESOURCE_INACTIVE", availJson.get("reasonCode").asText())
    }
}
