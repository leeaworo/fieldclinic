package com.clinical.offline.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClinicianVoiceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoicePrint(entity: ClinicianVoiceEntity)

    @Query("SELECT * FROM clinician_voice_prints WHERE id = 1 LIMIT 1")
    fun observeVoicePrint(): Flow<ClinicianVoiceEntity?>

    @Query("SELECT * FROM clinician_voice_prints WHERE id = 1 LIMIT 1")
    suspend fun getVoicePrint(): ClinicianVoiceEntity?
}
