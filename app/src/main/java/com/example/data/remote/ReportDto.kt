package com.example.data.remote

import com.google.gson.annotations.SerializedName

data class HealthResponse(
    val ok: Boolean = false,
    val database: String? = null,
    val timestamp: String? = null
)

data class ReportDto(
    @SerializedName("_id") val id: String? = null,
    val ticketCode: String = "",
    val deviceUid: String = "",
    val placeName: String = "",
    val district: String = "",
    val address: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val spaceCategory: String = "public_space",
    val barrierType: String = "",
    val severity: String = "moderate",
    val affectedGroups: List<String> = emptyList(),
    val description: String = "",
    val photoBeforeUrl: String? = null,
    val photoAfterUrl: String? = null,
    val status: String = "pending",
    val adminNote: String = "",
    val assignedTeam: String = "",
    val createdAt: String? = null,
    val updatedAt: String? = null
)

data class CreateReportRequest(
    val ticketCode: String,
    val deviceUid: String,
    val placeName: String,
    val district: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val spaceCategory: String,
    val barrierType: String,
    val severity: String,
    val affectedGroups: List<String>,
    val description: String,
    val photoBeforeUrl: String?
)

data class UpdateReportRequest(
    val status: String,
    val adminNote: String,
    val assignedTeam: String,
    val photoAfterUrl: String? = null
)

data class AdminLoginRequest(
    val username: String,
    val password: String
)

data class AdminLoginResponse(
    val token: String = "",
    val expiresInHours: Int = 12
)
