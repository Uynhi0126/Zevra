package com.zevra.android.data.secure

interface SessionStore {
    fun getAccessToken(): String?
    fun saveAccessToken(token: String)
    fun clearAccessToken(expectedToken: String? = null): Boolean
}
