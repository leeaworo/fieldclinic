package com.clinical.offline.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clinician_voice_prints")
data class ClinicianVoiceEntity(
    @PrimaryKey val id: Int = 1,
    val clinicianName: String,
    val role: String,
    val facilityName: String,
    val regionCode: String,
    val wavFilePath: String,
    val embeddingJson: String,
    val enrolledAtTimestamp: Long,
)
