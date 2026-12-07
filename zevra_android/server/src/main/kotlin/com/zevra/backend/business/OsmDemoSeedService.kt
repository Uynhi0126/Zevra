package com.zevra.backend.business

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.boot.CommandLineRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.core.io.ResourceLoader
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

data class OsmPlaceSeedFile(
    val places: List<OsmPlaceSeedJson>
)

data class OsmPlaceSeedJson(
    @JsonProperty("external_place_id") val externalPlaceId: String,
    val domain: String,
    val category: String,
    val name: String,
    @JsonProperty("province_name") val provinceName: String,
    @JsonProperty("ward_name") val wardName: String?,
    @JsonProperty("address_detail") val addressDetail: String,
    val latitude: Double,
    val longitude: Double,
    @JsonProperty("osm_tags") val osmTags: String
)

@Component
@ConditionalOnProperty(name = ["zevra.seed.osm-demo.enabled"], havingValue = "true", matchIfMissing = false)
class OsmDemoSeedService(
    private val jdbc: JdbcTemplate,
    private val resourceLoader: ResourceLoader,
    private val objectMapper: ObjectMapper
) : CommandLineRunner {
    private val logger = LoggerFactory.getLogger(OsmDemoSeedService::class.java)

    @Transactional
    override fun run(vararg args: String?) {
        val places = loadAndValidatePlaces()
        val categorizedPlaces = places.map { place ->
            val categoryId = jdbc.query(
                "SELECT id FROM categories WHERE domain = ? AND name = ?",
                { rs, _ -> rs.getLong(1) },
                place.domain,
                place.category
            ).firstOrNull() ?: error("Unknown OSM category ${place.domain}/${place.category}")
            place to categoryId
        }

        val providerId = ensureDemoProvider()
        cleanupOldFakeOsmPlaces(providerId)
        categorizedPlaces.forEach { (place, categoryId) -> upsertPlace(providerId, place, categoryId) }
        logger.info("OSM demo seed executed successfully with ${places.size} real places.")
    }

    private fun loadAndValidatePlaces(): List<OsmPlaceSeedJson> {
        val resource = resourceLoader.getResource("classpath:db/seed/osm-real-places.json")
        check(resource.exists()) { "db/seed/osm-real-places.json is missing from the classpath" }

        val file = resource.inputStream.use {
            objectMapper.readValue(it, object : TypeReference<OsmPlaceSeedFile>() {})
        }
        val places = file.places
        check(places.size == 16) { "Expected 16 OSM demo places, found ${places.size}" }
        check(places.map { it.externalPlaceId }.toSet().size == places.size) {
            "OSM demo places contain duplicate external_place_id values"
        }
        check(places.count { it.domain == "BEAUTY" } == 8 &&
            places.count { it.domain == "FOOD_DRINK" } == 8
        ) { "Expected 8 BEAUTY and 8 FOOD_DRINK OSM demo places" }
        return places
    }

    private fun cleanupOldFakeOsmPlaces(providerId: Long) {
        val fakeIds = listOf(
            "node/728190001", "node/728190002", "node/728190003", "node/728190004",
            "node/728190005", "node/728190006", "node/728190007", "node/728190008",
            "way/450000001", "node/450000002", "way/450000003", "node/450000004",
            "node/450000005", "node/450000006", "node/450000007", "node/450000008"
        )
        for (id in fakeIds) {
            val businessId = jdbc.query(
                """SELECT id FROM businesses
                   WHERE data_source = 'OSM' AND external_place_id = ?
                     AND is_demo = 1 AND provider_id = ?""",
                { rs, _ -> rs.getLong(1) },
                id,
                providerId
            ).firstOrNull() ?: continue

            val hasBookings = (jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE business_id = ?",
                Int::class.java,
                businessId
            ) ?: 0) > 0
            if (hasBookings) {
                logger.warn("Keeping fake OSM place $id because it has dependent bookings.")
                continue
            }

            jdbc.update("DELETE FROM business_images WHERE business_id = ?", businessId)
            jdbc.update("DELETE FROM business_hours WHERE business_id = ?", businessId)
            jdbc.update("DELETE FROM menu_preview_images WHERE business_id = ?", businessId)
            jdbc.update("DELETE FROM favorites WHERE business_id = ?", businessId)
            jdbc.update("DELETE FROM staff_profiles WHERE business_id = ?", businessId)
            jdbc.update("DELETE FROM services WHERE business_id = ?", businessId)
            jdbc.update("DELETE FROM dining_tables WHERE business_id = ?", businessId)
            jdbc.update("DELETE FROM dining_areas WHERE business_id = ?", businessId)
            jdbc.update("DELETE FROM businesses WHERE id = ?", businessId)
            logger.info("Removed old fake OSM place: $id")
        }
    }

    private fun ensureDemoProvider(): Long {
        val email = "provider.osm@zevra.vn"
        val existing = jdbc.query(
            "SELECT id, role FROM users WHERE email = ?",
            { rs, _ -> rs.getLong("id") to rs.getString("role") },
            email
        ).firstOrNull()
        if (existing != null) {
            check(existing.second == "PROVIDER") { "OSM demo account must have the PROVIDER role" }
            jdbc.update("UPDATE users SET status = 'LOCKED' WHERE id = ?", existing.first)
            return existing.first
        }

        val hash = "\$2a\$10\$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy"
        jdbc.update(
            """INSERT INTO users(email, password_hash, role, status, full_name, phone_number, avatar_url)
               VALUES (?, ?, 'PROVIDER', 'LOCKED', 'OSM Demo Provider', NULL, NULL)""",
            email,
            hash
        )
        return jdbc.query(
            "SELECT id FROM users WHERE email = ?",
            { rs, _ -> rs.getLong(1) },
            email
        ).first()
    }

    private fun upsertPlace(providerId: Long, place: OsmPlaceSeedJson, categoryId: Long) {
        val existingId = jdbc.query(
            """SELECT id FROM businesses
               WHERE data_source = 'OSM' AND external_place_id = ?
                 AND is_demo = 1 AND provider_id = ?""",
            { rs, _ -> rs.getLong(1) },
            place.externalPlaceId,
            providerId
        ).firstOrNull()
        val conflictingOwnerCount = jdbc.queryForObject(
            """SELECT COUNT(*) FROM businesses
               WHERE data_source = 'OSM' AND external_place_id = ?
                 AND (is_demo <> 1 OR provider_id <> ?)""",
            Int::class.java,
            place.externalPlaceId,
            providerId
        ) ?: 0
        check(conflictingOwnerCount == 0) {
            "Refusing to overwrite non-demo OSM business ${place.externalPlaceId}"
        }
        val wardName = place.wardName?.takeIf(String::isNotBlank) ?: "Chưa xác định phường/xã"
        val phoneNumber = "Chưa có thông tin liên hệ (demo)"
        val avatarUrl = "/assets/zevra-demo-placeholder.png"
        if (existingId == null) {
            jdbc.update(
                """INSERT INTO businesses(provider_id, category_id, name, description, phone_number,
                   province_name, ward_name, address_detail, latitude, longitude, avatar_url,
                   status, is_active, is_demo, data_source, external_place_id)
                   VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'APPROVED', 1, 1, 'OSM', ?)""",
                providerId,
                categoryId,
                place.name,
                placeDescription(place),
                phoneNumber,
                place.provinceName,
                wardName,
                place.addressDetail,
                place.latitude,
                place.longitude,
                avatarUrl,
                place.externalPlaceId
            )
        } else {
            jdbc.update(
                """UPDATE businesses SET category_id=?, name=?, description=?, phone_number=?,
                   province_name=?, ward_name=?, address_detail=?, latitude=?, longitude=?, avatar_url=?,
                   status='APPROVED', is_active=1, is_demo=1,
                   updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now')
                   WHERE id=? AND provider_id=? AND is_demo=1
                     AND data_source='OSM' AND external_place_id=?""",
                categoryId,
                place.name,
                placeDescription(place),
                phoneNumber,
                place.provinceName,
                wardName,
                place.addressDetail,
                place.latitude,
                place.longitude,
                avatarUrl,
                existingId,
                providerId,
                place.externalPlaceId
            )
        }
    }

    private fun placeDescription(place: OsmPlaceSeedJson): String =
        "Địa điểm demo từ OpenStreetMap, chưa phải đối tác ZEVRA. " +
            "Dữ liệu địa điểm © OpenStreetMap contributors. ${place.category}; ${place.osmTags}."
}
