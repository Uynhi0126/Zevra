package com.zevra.android.data.auth

import kotlinx.coroutines.flow.Flow

interface SessionPreferences {
    val preferredCityId: Flow<Int>
    suspend fun setLoggedInUserId(userId: String?)
}
