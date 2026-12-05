
package com.karthik.glassmusic.data.repository

import com.karthik.glassmusic.data.api.AuthApi
import com.karthik.glassmusic.data.model.LoginRequest
import com.karthik.glassmusic.data.model.RegisterRequest

class AuthRepository(
    private val authApi: AuthApi,
    private val sessionManager: SessionManager
) {

    suspend fun login(
        email: String,
        password: String
    ): Result<String> {
        return try {
            val response = authApi.login(
                LoginRequest(email, password)
            )

            if (response.isSuccessful) {
                val result = response.body()
                    ?: return Result.failure(
                        Exception("Empty server response")
                    )

                sessionManager.saveSession(
                    token = result.token,
                    userId = result.user.id,
                    name = result.user.name,
                    email = result.user.email
                )

                Result.success(result.message)
            } else {
                Result.failure(
                    Exception("Login failed: ${response.code()}")
                )
            }
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun register(
        name: String,
        email: String,
        password: String
    ): Result<String> {
        return try {
            val response = authApi.register(
                RegisterRequest(name, email, password)
            )

            if (response.isSuccessful) {
                val result = response.body()
                    ?: return Result.failure(
                        Exception("Empty server response")
                    )

                sessionManager.saveSession(
                    token = result.token,
                    userId = result.user.id,
                    name = result.user.name,
                    email = result.user.email
                )

                Result.success(result.message)
            } else {
                Result.failure(
                    Exception("Registration failed: ${response.code()}")
                )
            }
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun logout() {
        sessionManager.clearSession()
    }
}
