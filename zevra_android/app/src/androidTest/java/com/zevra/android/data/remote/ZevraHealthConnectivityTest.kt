package com.zevra.android.data.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zevra.android.di.NetworkModule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class ZevraHealthConnectivityTest {

    @Test
    fun healthEndpointReturnsBackendResponse() = runBlocking {
        val service = NetworkModule.provideZevraApiService(
            NetworkModule.provideRetrofit(NetworkModule.provideOkHttpClient())
        )

        val response = service.getHealth()

        assertEquals("UP", response.status)
        assertEquals("UP", response.database)
        Instant.parse(response.timestamp)
    }
}
