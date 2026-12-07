package com.zevra.android.data.local.room

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bookings")
data class BookingEntity(
    @PrimaryKey val id: String,
    val bookingCode: String,
    val customerId: String,
    val businessId: String,
    val businessName: String,
    val businessImageUrl: String,
    val businessAddress: String,
    val businessWard: String,
    val businessDistrict: String,
    val businessCityId: Int,
    val businessCityName: String,
    val businessCategory: String,
    val domainType: String,
    val staffId: String?,
    val staffName: String?,
    val guestCount: Int?,
    val diningAreaId: String?,
    val diningAreaName: String?,
    val diningTableId: String?,
    val dateIso: String,
    val startTimeIso: String,
    val endTimeIso: String,
    val totalDurationMinutes: Int,
    val totalPriceVnd: Long,
    val status: String,
    val specialRequests: String?,
    val createdAtIso: String
)

@Entity(tableName = "favorites", primaryKeys = ["userId", "businessId"])
data class FavoriteEntity(
    val userId: String,
    val businessId: String,
    val createdAtIso: String
)

@Entity(tableName = "reviews")
data class ReviewEntity(
    @PrimaryKey val id: String,
    val bookingId: String,
    val businessId: String,
    val businessName: String,
    val userId: String,
    val userName: String,
    val userAvatarUrl: String,
    val rating: Double,
    val comment: String,
    val dateIso: String,
    val tag: String?
)

@Dao
interface BookingDao {
    @Query("SELECT * FROM bookings WHERE customerId = :userId ORDER BY dateIso DESC, startTimeIso DESC")
    fun observeForUser(userId: String): Flow<List<BookingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(bookings: List<BookingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(booking: BookingEntity)
}

@Dao
interface FavoriteDao {
    @Query("SELECT businessId FROM favorites WHERE userId = :userId")
    fun observeBusinessIds(userId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE userId = :userId AND businessId = :businessId")
    suspend fun delete(userId: String, businessId: String)
}

@Dao
interface ReviewDao {
    @Query("SELECT * FROM reviews WHERE businessId = :businessId ORDER BY dateIso DESC")
    fun observeForBusiness(businessId: String): Flow<List<ReviewEntity>>

    @Query("SELECT * FROM reviews WHERE userId = :userId ORDER BY dateIso DESC")
    fun observeForUser(userId: String): Flow<List<ReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(review: ReviewEntity)
}

@Database(
    entities = [BookingEntity::class, FavoriteEntity::class, ReviewEntity::class],
    version = 3,
    exportSchema = false
)
abstract class ZevraDatabase : RoomDatabase() {
    abstract fun bookingDao(): BookingDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun reviewDao(): ReviewDao
}
