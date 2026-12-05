package com.clinical.offline.data.local

import kotlinx.coroutines.flow.Flow

class ClinicianVoiceRepository(
    private val dao: ClinicianVoiceDao,
) {
    val voicePrintFlow: Flow<ClinicianVoiceEntity?> = dao.observeVoicePrint()

    suspend fun saveVoicePrint(entity: ClinicianVoiceEntity) {
        dao.insertVoicePrint(entity)
    }

    suspend fun getVoicePrint(): ClinicianVoiceEntity? = dao.getVoicePrint()
}
