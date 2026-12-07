package com.zevra.android.data.repository

import com.zevra.android.data.remote.ApiErrorMapper
import com.zevra.android.data.remote.ZevraApiService
import com.zevra.android.data.remote.toApiDomain
import com.zevra.android.data.remote.toDomain
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.BusinessStatus
import com.zevra.android.domain.model.Category
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.PagedResult
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.domain.repository.BusinessRepository
import com.zevra.android.domain.repository.CityRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteBusinessRepository @Inject constructor(
    private val apiService: ZevraApiService,
    private val cityRepository: CityRepository,
    private val errorMapper: ApiErrorMapper
) : BusinessRepository {

    override suspend fun getBusinessesPage(
        provinceName: String?,
        domainType: DomainType?,
        categoryId: String?,
        query: String?,
        page: Int,
        size: Int
    ): Result<PagedResult<Business>> {
        return try {
            val response = apiService.getBusinesses(
                categoryId = categoryId?.toLongOrNull(),
                domain = domainType?.toApiDomain(),
                query = query?.trim()?.takeIf { it.isNotBlank() },
                provinceName = provinceName?.trim()?.takeIf { it.isNotBlank() },
                page = page,
                size = size
            )
            val publicItems = response.items
                .map { it.toDomain() }
                .filter { it.status == BusinessStatus.APPROVED && it.isActive }
            Result.success(
                PagedResult(
                    items = publicItems,
                    page = response.page,
                    size = response.size,
                    total = response.total
                )
            )
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể tải danh sách cơ sở. Vui lòng thử lại."))
        }
    }

    override suspend fun getCategories(domainType: DomainType?): Result<List<Category>> {
        return try {
            val dtos = apiService.getCategories(domain = domainType?.toApiDomain())
            Result.success(dtos.map { it.toDomain() })
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể tải danh mục dịch vụ."))
        }
    }

    override suspend fun getBusinessDetail(businessId: String): Result<Business> {
        val numericId = businessId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã cơ sở không hợp lệ."))
        return try {
            val detail = apiService.getBusinessDetail(numericId)
            val business = coroutineScope {
                val imagesDeferred = async { apiService.getBusinessImages(numericId) }
                val hoursDeferred = async { apiService.getBusinessHours(numericId) }

                if (detail.domain.equals("BEAUTY", ignoreCase = true)) {
                    val servicesDeferred = async { apiService.getBusinessServices(numericId) }
                    val staffDeferred = async { apiService.getBusinessStaff(numericId) }
                    detail.toDomain(
                        images = imagesDeferred.await(),
                        hours = hoursDeferred.await(),
                        services = servicesDeferred.await(),
                        staff = staffDeferred.await()
                    )
                } else {
                    val areasDeferred = async { apiService.getBusinessDiningAreas(numericId) }
                    val menusDeferred = async { apiService.getBusinessMenuPreviews(numericId) }
                    detail.toDomain(
                        images = imagesDeferred.await(),
                        hours = hoursDeferred.await(),
                        diningAreas = areasDeferred.await(),
                        menuPreviews = menusDeferred.await()
                    )
                }
            }
            Result.success(business)
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể tải thông tin cơ sở. Vui lòng thử lại."))
        }
    }

    override fun observeAllBusinesses(): Flow<List<Business>> = flow {
        emit(getBusinessesPage(page = 0, size = 50).getOrThrow().items)
    }

    override fun observeBusinessesByCity(cityId: Int): Flow<List<Business>> = flow {
        val province = resolveProvinceName(cityId)
        emit(getBusinessesPage(provinceName = province, page = 0, size = 50).getOrThrow().items)
    }

    override fun observeCategories(): Flow<List<Category>> = flow {
        emit(getCategories().getOrThrow())
    }

    override suspend fun getBusinessById(businessId: String): Business? =
        getBusinessDetail(businessId).getOrNull()

    override suspend fun getServicesForBusiness(businessId: String): List<Service> {
        val numericId = businessId.toLongOrNull() ?: return emptyList()
        return apiService.getBusinessServices(numericId).map { it.toDomain() }
    }

    override suspend fun getStaffForBusiness(businessId: String): List<Staff> {
        val numericId = businessId.toLongOrNull() ?: return emptyList()
        return apiService.getBusinessStaff(numericId).map { it.toDomain() }
    }

    override suspend fun searchBusinesses(
        cityId: Int,
        query: String,
        domainType: DomainType?,
        categoryId: String?
    ): List<Business> {
        val province = resolveProvinceName(cityId)
        return getBusinessesPage(
            provinceName = province,
            domainType = domainType,
            categoryId = categoryId,
            query = query,
            page = 0,
            size = 50
        ).getOrThrow().items
    }

    override suspend fun createOrUpdateBusiness(business: Business): Result<Business> {
        return Result.failure(
            UnsupportedOperationException("Ứng dụng khách hàng không hỗ trợ tạo hoặc chỉnh sửa cơ sở.")
        )
    }

    private suspend fun resolveProvinceName(cityId: Int): String? {
        if (cityId <= 0) return null
        return cityRepository.getCityById(cityId)?.name?.takeIf { it.isNotBlank() }
    }
}
