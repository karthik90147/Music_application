
package com.karthik.glassmusic.data.api

import com.karthik.glassmusic.data.model.AuthResponse
import com.karthik.glassmusic.data.model.LoginRequest
import com.karthik.glassmusic.data.model.RegisterRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {

    @POST("api/auth/register")
    suspend fun register(
        @Body request: RegisterRequest
    ): Response<AuthResponse>

    @POST("api/auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<AuthResponse>
}
