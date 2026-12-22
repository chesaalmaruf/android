package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.ReportStatus
import com.example.data.model.SeverityLevel
import com.example.data.model.SpaceCategory

@Entity(tableName = "reports")
data class ReportEntity(
    @PrimaryKey val id: String,
    val ticketCode: String,
    val deviceUid: String,
    val isOwnedByThisDevice: Boolean,
    val placeName: String,
    val district: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val spaceCategory: String,
    val barrierType: String,
    val severity: String,
    val affectedGroupsCsv: String,
    val description: String,
    val photoBeforePath: String?,
    val photoAfterPath: String?,
    val status: String,
    val adminNote: String,
    val assignedTeam: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val isSynced: Boolean = false
) {
    val categoryEnum: SpaceCategory
        get() = SpaceCategory.fromKey(spaceCategory)

    val severityEnum: SeverityLevel
        get() = SeverityLevel.fromKey(severity)

    val statusEnum: ReportStatus
        get() = ReportStatus.fromKey(status)

    val affectedGroups: List<String>
        get() = affectedGroupsCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }
}
