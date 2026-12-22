package com.example.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {
    @GET("api/health")
    suspend fun checkHealth(): Response<HealthResponse>

    @GET("api/reports")
    suspend fun getReports(): Response<List<ReportDto>>

    @POST("api/reports")
    suspend fun createReport(
        @Body request: CreateReportRequest
    ): Response<ReportDto>

    @POST("api/admin/login")
    suspend fun adminLogin(
        @Body request: AdminLoginRequest
    ): Response<AdminLoginResponse>

    @PATCH("api/reports/{id}")
    suspend fun updateReport(
        @Header("Authorization") bearerToken: String,
        @Path("id") reportId: String,
        @Body request: UpdateReportRequest
    ): Response<ReportDto>
}
