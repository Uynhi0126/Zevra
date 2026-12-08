package com.zevra.android.utils

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

object Formatters {
    private val vndLocale = Locale("vi", "VN")
    private val dateFormatter = DateTimeFormatter.ofPattern("EEE, dd/MM/yyyy", vndLocale)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", vndLocale)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", vndLocale)

    fun formatVnd(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(vndLocale)
        return "${formatter.format(amount)} ₫"
    }

    fun formatDuration(minutes: Int): String {
        return when {
            minutes < 60 -> "$minutes phút"
            minutes % 60 == 0 -> "${minutes / 60} giờ"
            else -> "${minutes / 60}g ${minutes % 60}p"
        }
    }

    fun formatDate(date: LocalDate): String = date.format(dateFormatter)

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatTime(time: LocalTime): String = time.format(timeFormatter)

    fun formatDayShort(dayOfWeek: DayOfWeek): String {
        return when (dayOfWeek) {
            DayOfWeek.MONDAY -> "Th 2"
            DayOfWeek.TUESDAY -> "Th 3"
            DayOfWeek.WEDNESDAY -> "Th 4"
            DayOfWeek.THURSDAY -> "Th 5"
            DayOfWeek.FRIDAY -> "Th 6"
            DayOfWeek.SATURDAY -> "Th 7"
            DayOfWeek.SUNDAY -> "CN"
        }
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2).pow(2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return round((earthRadiusKm * c) * 10.0) / 10.0
    }

    fun formatFullAddress(
        address: String,
        ward: String = "",
        district: String = "",
        cityName: String = ""
    ): String {
        val rawParts = listOf(address, ward, district, cityName)
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val deduped = mutableListOf<String>()
        rawParts.forEach { part ->
            if (deduped.none { existing -> existing.contains(part, ignoreCase = true) }) {
                deduped.add(part)
            }
        }
        return deduped.joinToString(", ")
    }

    fun formatCityDistrict(district: String, cityName: String? = null): String {
        return listOfNotNull(
            district.trim().takeIf { it.isNotBlank() },
            cityName?.trim()?.takeIf { it.isNotBlank() }
        ).joinToString(" · ")
    }
}
