package com.zevra.android.presentation.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Deck
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.DiningArea
import com.zevra.android.domain.model.DiningAreaType
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.TimeSlotAvailability
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens
import com.zevra.android.utils.Formatters
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun DateSelector(
    dates: List<LocalDate>,
    selectedDate: LocalDate,
    unavailableDates: Set<LocalDate> = emptySet(),
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = ZevraDimens.HorizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
    ) {
        items(dates, key = { it.toString() }) { date ->
            val isSelected = date == selectedDate
            val isDisabled = unavailableDates.contains(date)
            val background = when {
                isSelected -> ZevraColors.Primary
                isDisabled -> ZevraColors.Divider.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.surface
            }
            val textColor = when {
                isSelected -> ZevraColors.WhiteSurface
                isDisabled -> ZevraColors.SecondaryText.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.onSurface
            }

            Surface(
                modifier = Modifier
                    .width(64.dp)
                    .clip(RoundedCornerShape(ZevraDimens.CardRadius))
                    .clickable(enabled = !isDisabled, role = Role.Button) { onDateSelected(date) },
                shape = RoundedCornerShape(ZevraDimens.CardRadius),
                color = background,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) ZevraColors.Primary else ZevraColors.Divider
                )
            ) {
                Column(
                    modifier = Modifier.padding(vertical = ZevraDimens.Space12),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = Formatters.formatDayShort(date.dayOfWeek),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) ZevraColors.WhiteSurface.copy(alpha = 0.85f) else ZevraColors.SecondaryText
                    )
                    Text(
                        text = date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = textColor
                    )
                    Text(
                        text = date.month.name.take(3),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) ZevraColors.WhiteSurface.copy(alpha = 0.85f) else ZevraColors.SecondaryText
                    )
                }
            }
        }
    }
}

@Composable
fun CalendarComponent(
    dates: List<LocalDate>,
    selectedDate: LocalDate,
    unavailableDates: Set<LocalDate>,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZevraColors.Divider)
    ) {
        Column(
            modifier = Modifier.padding(ZevraDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Khung đặt lịch 30 ngày",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = Formatters.formatDate(selectedDate),
                    style = MaterialTheme.typography.labelMedium,
                    color = ZevraColors.Primary
                )
            }

            val rows = dates.chunked(7)
            Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                rows.forEach { weekDates ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space4)
                    ) {
                        weekDates.forEach { date ->
                            val isSelected = date == selectedDate
                            val isUnavailable = unavailableDates.contains(date)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isUnavailable, role = Role.Button) {
                                        onDateSelected(date)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    isSelected -> ZevraColors.Primary
                                    isUnavailable -> ZevraColors.Divider.copy(alpha = 0.4f)
                                    else -> ZevraColors.LavenderBackground.copy(alpha = 0.45f)
                                }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = Formatters.formatDayShort(date.dayOfWeek).take(2),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) ZevraColors.WhiteSurface.copy(alpha = 0.85f) else ZevraColors.SecondaryText
                                    )
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when {
                                            isSelected -> ZevraColors.WhiteSurface
                                            isUnavailable -> ZevraColors.SecondaryText.copy(alpha = 0.45f)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                        repeat(7 - weekDates.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimeSlotSelector(
    slots: List<TimeSlotAvailability>,
    selectedTime: LocalTime?,
    onTimeSelected: (LocalTime) -> Unit,
    modifier: Modifier = Modifier
) {
    if (slots.isEmpty()) {
        EmptyState(
            icon = Icons.Rounded.Schedule,
            title = "Không có khung giờ khả dụng",
            subtitle = "Cơ sở hoặc nhân viên nghỉ vào ngày này. Vui lòng chọn ngày khác."
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
    ) {
        val rows = slots.chunked(3)
        rows.forEach { rowSlots ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
            ) {
                rowSlots.forEach { slot ->
                    val isSelected = slot.time == selectedTime
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = slot.isAvailable, role = Role.Button) {
                                onTimeSelected(slot.time)
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isSelected -> ZevraColors.Primary
                            !slot.isAvailable -> ZevraColors.Divider.copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = when {
                                isSelected -> ZevraColors.Primary
                                !slot.isAvailable -> ZevraColors.Divider
                                else -> ZevraColors.Divider
                            }
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = Formatters.formatTime(slot.time),
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    isSelected -> ZevraColors.WhiteSurface
                                    !slot.isAvailable -> ZevraColors.SecondaryText.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                repeat(3 - rowSlots.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun GuestSelector(
    guestCount: Int,
    maxGuests: Int,
    onGuestCountChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZevraColors.Divider)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ZevraDimens.Space16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ZevraColors.LavenderBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = "Số khách",
                        tint = ZevraColors.Primary
                    )
                }
                Column {
                    Text(
                        text = "Số lượng khách",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tối đa $maxGuests khách mỗi bàn",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZevraColors.SecondaryText
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
            ) {
                IconButton(
                    onClick = { if (guestCount > 1) onGuestCountChange(guestCount - 1) },
                    enabled = guestCount > 1,
                    modifier = Modifier
                        .size(ZevraDimens.MinTouchTarget)
                        .clip(CircleShape)
                        .background(ZevraColors.LavenderBackground)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Giảm số khách",
                        tint = if (guestCount > 1) ZevraColors.Primary else ZevraColors.SecondaryText
                    )
                }
                Text(
                    text = "$guestCount",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(28.dp),
                    textAlign = TextAlign.Center
                )
                IconButton(
                    onClick = { if (guestCount < maxGuests) onGuestCountChange(guestCount + 1) },
                    enabled = guestCount < maxGuests,
                    modifier = Modifier
                        .size(ZevraDimens.MinTouchTarget)
                        .clip(CircleShape)
                        .background(ZevraColors.LavenderBackground)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tăng số khách",
                        tint = if (guestCount < maxGuests) ZevraColors.Primary else ZevraColors.SecondaryText
                    )
                }
            }
        }
    }
}

@Composable
fun DiningAreaSelector(
    areas: List<DiningArea>,
    selectedAreaId: String?,
    guestCount: Int,
    onAreaSelected: (DiningArea) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
    ) {
        areas.forEach { area ->
            val isSelected = area.id == selectedAreaId
            val activeMaxCapacity = area.tables
                .filter { it.isActive && it.capacity > 0 }
                .maxOfOrNull { it.capacity } ?: 0
            val hasTables = activeMaxCapacity > 0
            val capacityExceeded = !hasTables || guestCount > activeMaxCapacity
            val enabled = area.isAvailable && !capacityExceeded

            val icon = when (area.type) {
                DiningAreaType.INDOOR -> Icons.Rounded.MeetingRoom
                DiningAreaType.OUTDOOR -> Icons.Rounded.Park
                DiningAreaType.TERRACE -> Icons.Rounded.Deck
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ZevraDimens.CardRadius))
                    .clickable(enabled = enabled, role = Role.RadioButton) {
                        onAreaSelected(area)
                    },
                shape = RoundedCornerShape(ZevraDimens.CardRadius),
                color = when {
                    isSelected -> ZevraColors.LavenderBackground.copy(alpha = 0.7f)
                    !enabled -> ZevraColors.Divider.copy(alpha = 0.3f)
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = if (isSelected) 1.8.dp else 1.dp,
                    color = if (isSelected) ZevraColors.Primary else ZevraColors.Divider
                )
            ) {
                Row(
                    modifier = Modifier.padding(ZevraDimens.Space16),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) ZevraColors.Primary else ZevraColors.LavenderBackground
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = area.type.label,
                            tint = if (isSelected) ZevraColors.WhiteSurface else ZevraColors.Primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = area.type.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "• ${area.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZevraColors.Primary
                            )
                        }
                        Text(
                            text = when {
                                !hasTables -> "Chưa có bàn hoạt động ở khu vực này"
                                capacityExceeded -> "Tối đa $activeMaxCapacity khách mỗi bàn ở khu vực này"
                                else -> "${area.description} (Tối đa $activeMaxCapacity khách)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (capacityExceeded) ZevraColors.Error else ZevraColors.SecondaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusBadge(
    status: BookingStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        BookingStatus.CONFIRMED -> ZevraColors.Primary.copy(alpha = 0.12f) to ZevraColors.PrimaryDark
        BookingStatus.COMPLETED -> ZevraColors.Success.copy(alpha = 0.12f) to ZevraColors.Success
        BookingStatus.CANCELLED -> ZevraColors.Error.copy(alpha = 0.12f) to ZevraColors.Error
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun BookingCard(
    booking: Booking,
    onViewDetails: () -> Unit,
    onCancelClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ZevraDimens.CardRadius))
            .clickable(role = Role.Button, onClick = onViewDetails),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZevraColors.Divider),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(ZevraDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
            ) {
                AsyncImage(
                    model = booking.businessImageUrl,
                    contentDescription = booking.businessName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ZevraColors.LavenderBackground)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = booking.businessCategory,
                            style = MaterialTheme.typography.labelSmall,
                            color = ZevraColors.Primary
                        )
                        StatusBadge(status = booking.status)
                    }
                    Text(
                        text = booking.businessName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Mã: ${booking.bookingCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZevraColors.SecondaryText
                    )
                    val fullAddress = Formatters.formatFullAddress(
                        address = booking.businessAddress,
                        ward = booking.businessWard,
                        district = booking.businessDistrict,
                        cityName = booking.businessCityName
                    )
                    if (fullAddress.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = ZevraColors.Primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = fullAddress,
                                style = MaterialTheme.typography.bodySmall,
                                color = ZevraColors.SecondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ZevraColors.Divider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = ZevraColors.Primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${Formatters.formatShortDate(booking.date)} • ${Formatters.formatTime(booking.startTime)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val subDetail = if (booking.domainType == DomainType.BEAUTY_WELLNESS) {
                    "Nhân viên: ${booking.staffName ?: "Đã xếp"}"
                } else {
                    "${booking.guestCount ?: 2} Khách • ${booking.diningAreaType?.label ?: "Bàn"}"
                }
                Text(
                    text = subDetail,
                    style = MaterialTheme.typography.labelMedium,
                    color = ZevraColors.SecondaryText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
            ) {
                SecondaryButton(
                    text = "Xem chi tiết",
                    onClick = onViewDetails,
                    modifier = Modifier.weight(1f)
                )
                if (booking.status == BookingStatus.CONFIRMED && onCancelClick != null) {
                    SecondaryButton(
                        text = "Hủy lịch",
                        onClick = onCancelClick,
                        isDestructive = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun BookingSummaryCard(
    title: String,
    rows: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    highlightTotal: Pair<String, String>? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ZevraDimens.LargeCardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZevraColors.Divider)
    ) {
        Column(
            modifier = Modifier.padding(ZevraDimens.Space20),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            HorizontalDivider(color = ZevraColors.Divider)
            rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZevraColors.SecondaryText,
                        modifier = Modifier.weight(0.45f)
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.55f)
                    )
                }
            }
            if (highlightTotal != null) {
                HorizontalDivider(color = ZevraColors.Divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = highlightTotal.first,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = highlightTotal.second,
                        style = MaterialTheme.typography.titleLarge,
                        color = ZevraColors.Primary
                    )
                }
            }
        }
    }
}
