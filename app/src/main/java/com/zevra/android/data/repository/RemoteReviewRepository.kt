package com.zevra.android.data.repository

import com.zevra.android.data.remote.ApiErrorMapper
import com.zevra.android.data.remote.ReviewRequestDto
import com.zevra.android.data.remote.ZevraApiService
import com.zevra.android.data.remote.toDomain
import com.zevra.android.domain.model.PagedResult
import com.zevra.android.domain.model.Review
import com.zevra.android.domain.repository.ReviewRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class RemoteReviewRepository @Inject constructor(
    private val apiService: ZevraApiService,
    private val errorMapper: ApiErrorMapper
) : ReviewRepository {

    private val _submittedReviews = MutableStateFlow<List<Review>>(emptyList())

    override suspend fun getBusinessReviews(
        businessId: String,
        page: Int,
        size: Int
    ): Result<PagedResult<Review>> {
        val numericId = businessId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã cơ sở không hợp lệ."))
        return try {
            val response = apiService.getBusinessReviews(
                businessId = numericId,
                page = page,
                size = size
            )
            Result.success(
                PagedResult(
                    items = response.items.map { it.toDomain() },
                    page = response.page,
                    size = response.size,
                    total = response.total
                )
            )
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể tải danh sách đánh giá."))
        }
    }

    override fun observeReviewsForBusiness(businessId: String): Flow<List<Review>> = flow {
        emit(getBusinessReviews(businessId, page = 0, size = 50).getOrThrow().items)
    }

    override fun observeReviewsByCurrentUser(): Flow<List<Review>> =
        _submittedReviews.asStateFlow()

    override suspend fun submitReview(
        bookingId: String,
        businessId: String,
        businessName: String,
        rating: Double,
        comment: String
    ): Result<Review> {
        val numericBookingId = bookingId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã lịch hẹn không hợp lệ."))
        val ratingInt = rating.roundToInt()
        if (ratingInt !in 1..5) {
            return Result.failure(IllegalArgumentException("Vui lòng chọn số sao đánh giá từ 1 đến 5."))
        }
        val trimmedComment = comment.trim().takeIf { it.isNotBlank() }
        if (trimmedComment != null && trimmedComment.length > 2000) {
            return Result.failure(IllegalArgumentException("Nội dung đánh giá tối đa 2000 ký tự."))
        }
        return try {
            val dto = apiService.createReview(
                bookingId = numericBookingId,
                body = ReviewRequestDto(
                    rating = ratingInt,
                    comment = trimmedComment
                )
            )
            val review = dto.toDomain(businessName = businessName)
            _submittedReviews.update { current ->
                listOf(review) + current.filterNot { it.bookingId == review.bookingId }
            }
            Result.success(review)
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể gửi đánh giá. Vui lòng thử lại."))
        }
    }
}
