package com.sentecheck.v2.domain.auth

import com.sentecheck.v2.data.prefs.SecurePrefs
import com.sentecheck.v2.domain.model.LocalUser

// Contract — always returns local user in v1, real login in v2
interface AuthRepository {
    suspend fun getCurrentUser(): LocalUser
    suspend fun isAuthenticated(): Boolean
    suspend fun getAuthToken(): String?
}

class LocalAuthRepository(private val securePrefs: SecurePrefs) : AuthRepository {
    override suspend fun getCurrentUser() = LocalUser(deviceId = securePrefs.deviceId)
    override suspend fun isAuthenticated() = true
    override suspend fun getAuthToken(): String? = null
}
