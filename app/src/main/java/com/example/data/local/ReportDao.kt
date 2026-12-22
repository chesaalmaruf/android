package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReportDao {
    @Query("SELECT * FROM reports ORDER BY createdAtMillis DESC")
    fun observeAllReports(): Flow<List<ReportEntity>>

    @Query("SELECT * FROM reports WHERE isOwnedByThisDevice = 1 ORDER BY createdAtMillis DESC")
    fun observeMyDeviceReports(): Flow<List<ReportEntity>>

    @Query("SELECT * FROM reports WHERE id = :reportId LIMIT 1")
    fun observeReportById(reportId: String): Flow<ReportEntity?>

    @Query("SELECT * FROM reports WHERE id = :reportId LIMIT 1")
    suspend fun getReportById(reportId: String): ReportEntity?

    @Query("SELECT COUNT(*) FROM reports")
    suspend fun countReports(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reports: List<ReportEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(report: ReportEntity)

    @Query("SELECT * FROM reports WHERE isSynced = 0")
    suspend fun getUnsyncedReports(): List<ReportEntity>

    @Query("DELETE FROM reports WHERE id = :reportId")
    suspend fun deleteById(reportId: String)

    @Query(
        """
        UPDATE reports 
        SET status = :status, 
            adminNote = :adminNote, 
            assignedTeam = :assignedTeam, 
            photoAfterPath = COALESCE(:photoAfterPath, photoAfterPath),
            updatedAtMillis = :updatedAtMillis 
        WHERE id = :reportId
        """
    )
    suspend fun updateAdminProgress(
        reportId: String,
        status: String,
        adminNote: String,
        assignedTeam: String,
        photoAfterPath: String?,
        updatedAtMillis: Long
    )

    @Query(
        """
        UPDATE reports
        SET latitude = :latitude,
            longitude = :longitude,
            address = :address
        WHERE id = :reportId
        """
    )
    suspend fun updateCoordinates(
        reportId: String,
        latitude: Double,
        longitude: Double,
        address: String
    )
}
