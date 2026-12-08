package com.zevra.android.di

import android.content.Context
import androidx.room.Room
import com.google.gson.Gson
import com.zevra.android.BuildConfig
import com.zevra.android.data.auth.AuthTokenStore
import com.zevra.android.data.auth.EncryptedAuthTokenStore
import com.zevra.android.data.auth.SessionPreferences
import com.zevra.android.data.local.datastore.UserPreferencesDataStore
import com.zevra.android.data.local.room.BookingDao
import com.zevra.android.data.local.room.FavoriteDao
import com.zevra.android.data.local.room.ReviewDao
import com.zevra.android.data.local.room.ZevraDatabase
import com.zevra.android.data.remote.AuthInterceptor
import com.zevra.android.data.remote.ZevraApiService
import com.zevra.android.data.repository.LocalCityRepository
import com.zevra.android.data.repository.LocalSettingsRepository
import com.zevra.android.data.repository.RemoteAuthRepository
import com.zevra.android.data.repository.RemoteBookingRepository
import com.zevra.android.data.repository.RemoteBusinessRepository
import com.zevra.android.data.repository.RemoteFavoriteRepository
import com.zevra.android.data.repository.RemoteReviewRepository
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.BookingRepository
import com.zevra.android.domain.repository.BusinessRepository
import com.zevra.android.domain.repository.CityRepository
import com.zevra.android.domain.repository.FavoriteRepository
import com.zevra.android.domain.repository.ReviewRepository
import com.zevra.android.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ZevraDatabase {
        return Room.databaseBuilder(
            context,
            ZevraDatabase::class.java,
            "zevra_local.db"
        ).fallbackToDestructiveMigration().build()
    }

    @Provides
    fun provideBookingDao(database: ZevraDatabase): BookingDao = database.bookingDao()

    @Provides
    fun provideFavoriteDao(database: ZevraDatabase): FavoriteDao = database.favoriteDao()

    @Provides
    fun provideReviewDao(database: ZevraDatabase): ReviewDao = database.reviewDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()

    @Provides
    @Singleton
    fun provideOkHttpClient(authInterceptor: AuthInterceptor): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, gson: Gson): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @Provides
    @Singleton
    fun provideZevraApiService(retrofit: Retrofit): ZevraApiService {
        return retrofit.create(ZevraApiService::class.java)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthTokenStore(impl: EncryptedAuthTokenStore): AuthTokenStore

    @Binds
    @Singleton
    abstract fun bindSessionPreferences(impl: UserPreferencesDataStore): SessionPreferences

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: RemoteAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindCityRepository(impl: LocalCityRepository): CityRepository

    @Binds
    @Singleton
    abstract fun bindBusinessRepository(impl: RemoteBusinessRepository): BusinessRepository

    @Binds
    @Singleton
    abstract fun bindBookingRepository(impl: RemoteBookingRepository): BookingRepository

    @Binds
    @Singleton
    abstract fun bindFavoriteRepository(impl: RemoteFavoriteRepository): FavoriteRepository

    @Binds
    @Singleton
    abstract fun bindReviewRepository(impl: RemoteReviewRepository): ReviewRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: LocalSettingsRepository): SettingsRepository
}
