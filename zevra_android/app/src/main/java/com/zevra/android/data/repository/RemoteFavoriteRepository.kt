package com.zevra.android.data.repository

import com.zevra.android.data.auth.AuthSessionEvents
import com.zevra.android.data.remote.ApiErrorMapper
import com.zevra.android.data.remote.FavoriteRequestDto
import com.zevra.android.data.remote.ZevraApiService
import com.zevra.android.data.remote.toDomain
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.PagedResult
import com.zevra.android.domain.repository.FavoriteRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteFavoriteRepository @Inject constructor(
    private val apiService: ZevraApiService,
    private val sessionEvents: AuthSessionEvents,
    private val errorMapper: ApiErrorMapper
) : FavoriteRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())

    init {
        scope.launch {
            sessionEvents.unauthorized.collect {
                _favoriteIds.value = emptySet()
            }
        }
    }

    override fun observeFavoriteBusinessIds(userId: String): Flow<Set<String>> =
        _favoriteIds.asStateFlow()

    override suspend fun getFavoriteBusinesses(page: Int, size: Int): Result<PagedResult<Business>> {
        return try {
            val response = apiService.getFavorites(page = page, size = size)
            val businesses = response.items.map { it.toDomain() }
            if (page == 0) {
                _favoriteIds.value = businesses.map { it.id }.toSet()
            } else {
                _favoriteIds.update { it + businesses.map { biz -> biz.id } }
            }
            Result.success(
                PagedResult(
                    items = businesses,
                    page = response.page,
                    size = response.size,
                    total = response.total
                )
            )
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể tải danh sách yêu thích."))
        }
    }

    override suspend fun refreshFavorites(): Result<Set<String>> {
        return getFavoriteBusinesses(page = 0, size = 100).map { page ->
            page.items.map { it.id }.toSet()
        }
    }

    override suspend fun isFavorite(businessId: String): Result<Boolean> {
        val numericId = businessId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã cơ sở không hợp lệ."))
        return try {
            val dto = apiService.getFavoriteStatus(numericId)
            _favoriteIds.update { current ->
                if (dto.isFavorite) current + businessId else current - businessId
            }
            Result.success(dto.isFavorite)
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể kiểm tra trạng thái yêu thích."))
        }
    }

    override suspend fun addFavorite(businessId: String): Result<Boolean> {
        val numericId = businessId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã cơ sở không hợp lệ."))
        return try {
            val dto = apiService.addFavorite(FavoriteRequestDto(businessId = numericId))
            _favoriteIds.update { current ->
                if (dto.isFavorite) current + businessId else current - businessId
            }
            Result.success(dto.isFavorite)
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể thêm vào yêu thích."))
        }
    }

    override suspend fun removeFavorite(userId: String, businessId: String): Result<Boolean> {
        val numericId = businessId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã cơ sở không hợp lệ."))
        return try {
            val dto = apiService.removeFavorite(numericId)
            _favoriteIds.update { it - businessId }
            Result.success(dto.isFavorite)
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể bỏ yêu thích."))
        }
    }

    override suspend fun toggleFavorite(userId: String, businessId: String): Result<Boolean> {
        val currentlyFavorite = _favoriteIds.value.contains(businessId)
        return if (currentlyFavorite) {
            removeFavorite(userId, businessId)
        } else {
            addFavorite(businessId)
        }
    }
}
