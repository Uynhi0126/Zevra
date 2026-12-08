package com.zevra.android.presentation.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens
import com.zevra.android.utils.Formatters

@Composable
fun RatingComponent(
    rating: Double,
    reviewCount: Int? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = "Rating",
            tint = ZevraColors.Warning,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = String.format("%.1f", rating),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (reviewCount != null) {
            Text(
                text = "($reviewCount)",
                style = MaterialTheme.typography.bodySmall,
                color = ZevraColors.SecondaryText
            )
        }
    }
}

@Composable
fun PriceComponent(
    priceVnd: Long,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    highlight: Boolean = true
) {
    val label = if (prefix != null) "$prefix ${Formatters.formatVnd(priceVnd)}" else Formatters.formatVnd(priceVnd)
    Text(
        text = label,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = if (highlight) ZevraColors.Primary else MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    )
}

@Composable
fun CategoryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(ZevraDimens.CardRadius))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = if (selected) ZevraColors.Primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) ZevraColors.Primary else ZevraColors.Divider
        ),
        shadowElevation = if (selected) 4.dp else 1.dp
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
                        if (selected) ZevraColors.WhiteSurface.copy(alpha = 0.2f)
                        else ZevraColors.LavenderBackground
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (selected) ZevraColors.WhiteSurface else ZevraColors.Primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) ZevraColors.WhiteSurface else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) ZevraColors.WhiteSurface.copy(alpha = 0.85f) else ZevraColors.SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ServiceCard(
    service: Service,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    modifier: Modifier = Modifier,
    businessName: String? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ZevraDimens.CardRadius))
            .clickable(role = Role.Checkbox, onClick = onToggleSelect),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = if (isSelected) ZevraColors.LavenderBackground.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) ZevraColors.Primary else ZevraColors.Divider
        )
    ) {
        Row(
            modifier = Modifier.padding(ZevraDimens.Space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
        ) {
            AsyncImage(
                model = service.imageUrl,
                contentDescription = service.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ZevraColors.LavenderBackground)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!businessName.isNullOrBlank()) {
                    Text(
                        text = businessName,
                        style = MaterialTheme.typography.labelSmall,
                        color = ZevraColors.Primary,
                        maxLines = 1
                    )
                }
                Text(
                    text = service.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = service.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZevraColors.SecondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "Duration",
                            tint = ZevraColors.SecondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = Formatters.formatDuration(service.durationMinutes),
                            style = MaterialTheme.typography.labelMedium,
                            color = ZevraColors.SecondaryText
                        )
                    }
                    PriceComponent(priceVnd = service.priceVnd)
                }
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) ZevraColors.Primary else ZevraColors.LavenderBackground
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.Check else Icons.Rounded.Add,
                    contentDescription = androidx.compose.ui.res.stringResource(
                        if (isSelected) com.zevra.android.R.string.cd_selected else com.zevra.android.R.string.cd_add_to_selection
                    ),
                    tint = if (isSelected) ZevraColors.WhiteSurface else ZevraColors.Primary
                )
            }
        }
    }
}

@Composable
fun BusinessCard(
    business: Business,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    distanceKm: Double? = null,
    cityName: String? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ZevraDimens.CardRadius))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZevraColors.Divider),
        shadowElevation = 2.dp
    ) {
        Column {
            Box {
                if (business.coverImageUrl.isNotBlank()) {
                    AsyncImage(
                        model = business.coverImageUrl,
                        contentDescription = business.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp)
                            .background(ZevraColors.LavenderBackground)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp)
                            .background(ZevraColors.LavenderBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (business.isDemo) "Địa điểm demo · OpenStreetMap" else business.categoryName,
                            style = MaterialTheme.typography.labelLarge,
                            color = ZevraColors.PrimaryDark
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(ZevraDimens.Space12),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ZevraColors.WhiteSurface.copy(alpha = 0.94f)
                    ) {
                        Text(
                            text = business.categoryName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ZevraColors.PrimaryDark,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (business.isDemo) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ZevraColors.Primary.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = "Demo · OSM",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ZevraColors.WhiteSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(ZevraDimens.Space8)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ZevraColors.WhiteSurface.copy(alpha = 0.92f))
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = androidx.compose.ui.res.stringResource(
                            if (isFavorite) com.zevra.android.R.string.cd_remove_favorite else com.zevra.android.R.string.cd_add_favorite
                        ),
                        tint = if (isFavorite) ZevraColors.Error else ZevraColors.MainText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(ZevraDimens.Space16),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = business.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(ZevraDimens.Space8))
                    RatingComponent(
                        rating = business.rating,
                        reviewCount = business.reviewCount
                    )
                }

                Text(
                    text = business.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZevraColors.SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = ZevraColors.Primary,
                            modifier = Modifier.size(15.dp)
                        )
                        val areaLabel = Formatters.formatCityDistrict(business.district, cityName)
                        val locationText = if (distanceKm != null) {
                            "$areaLabel • ${String.format("%.1f", distanceKm)} km"
                        } else {
                            areaLabel
                        }
                        Text(
                            text = locationText,
                            style = MaterialTheme.typography.labelMedium,
                            color = ZevraColors.SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (business.isDemo) {
                        Text(
                            text = "Địa điểm demo",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ZevraColors.SecondaryText
                        )
                    } else if (business.domainType == DomainType.FOOD_DRINK) {
                        Text(
                            text = "Đặt bàn trực tuyến",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ZevraColors.Primary
                        )
                    } else if (business.startingPriceVnd > 0L) {
                        PriceComponent(
                            priceVnd = business.startingPriceVnd,
                            prefix = "Từ"
                        )
                    } else {
                        Text(
                            text = "Xem dịch vụ",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ZevraColors.Primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StaffCard(
    staff: Staff,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ZevraDimens.CardRadius))
            .clickable(role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = if (selected) ZevraColors.LavenderBackground.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) ZevraColors.Primary else ZevraColors.Divider
        )
    ) {
        Row(
            modifier = Modifier.padding(ZevraDimens.Space16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
        ) {
            AsyncImage(
                model = staff.avatarUrl,
                contentDescription = staff.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(ZevraColors.LavenderBackground)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = staff.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ZevraColors.LavenderBackground
                    ) {
                        Text(
                            text = staff.tier.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ZevraColors.PrimaryDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${staff.role} • ${staff.experienceYears} năm kinh nghiệm",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZevraColors.SecondaryText
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RatingComponent(rating = staff.rating, reviewCount = staff.reviewCount)
                    Text(
                        text = if (staff.isAvailable) "Sẵn sàng" else "Bận",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (staff.isAvailable) ZevraColors.Success else ZevraColors.Error
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) ZevraColors.Primary else Color.Transparent
                    )
                    .then(
                        if (!selected) Modifier.background(ZevraColors.LavenderBackground) else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected staff",
                        tint = ZevraColors.WhiteSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
