package com.finance.app.android

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

data class DashboardResponse(val username: String)

interface DashboardApiService {
    @GET("api/dashboard")
    suspend fun getDashboard(): DashboardResponse
}

object ApiClient {
    private const val BASE_URL = "https://finance-app-unique-name.azurewebsites.net/"

    val service: DashboardApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DashboardApiService::class.java)
    }
}
