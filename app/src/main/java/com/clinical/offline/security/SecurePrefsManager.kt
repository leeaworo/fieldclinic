package com.clinical.offline.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

enum class OnboardingStep {
    ACTIVATION,
    PROFILE_SETUP,
    FINGERPRINT_SETUP,
    VOICE_SETUP,
    COMPLETED,
}

enum class ClinicalRole(val code: String, val displayLabel: String, val badgeLabel: String) {
    DOC(code = "DOC", displayLabel = "Doctor", badgeLabel = "DOCTOR"),
    CHW(code = "CHW", displayLabel = "Community Health Worker", badgeLabel = "CHW");

    companion object {
        fun fromCode(code: String?): ClinicalRole? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

data class ProvisionedClinicProfile(
    val countryCode: String,
    val stateCode: String,
    val facilityId: String,
    val facilityName: String,
    val facilityLga: String,
    val role: ClinicalRole,
    val clinicianName: String,
    val fingerprintEnrolled: Boolean,
    val onboardingStep: OnboardingStep,
    val prunedRegionsCount: Int,
) {
    val regionCode: String
        get() = "${countryCode}_$stateCode"

    val regionDisplay: String
        get() = "$countryCode-$stateCode"
}

class SecurePrefsManager(context: Context) {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            PREFS_FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    var onboardingStep: OnboardingStep
        get() {
            val raw = prefs.getString(KEY_ONBOARDING_STEP, OnboardingStep.ACTIVATION.name)
            return runCatching { OnboardingStep.valueOf(raw ?: OnboardingStep.ACTIVATION.name) }
                .getOrDefault(OnboardingStep.ACTIVATION)
        }
        set(value) {
            prefs.edit().putString(KEY_ONBOARDING_STEP, value.name).apply()
        }

    var countryCode: String
        get() = prefs.getString(KEY_COUNTRY_CODE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_COUNTRY_CODE, value).apply()

    var stateCode: String
        get() = prefs.getString(KEY_STATE_CODE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STATE_CODE, value).apply()

    var facilityId: String
        get() = prefs.getString(KEY_FACILITY_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FACILITY_ID, value).apply()

    var facilityName: String
        get() = prefs.getString(KEY_FACILITY_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FACILITY_NAME, value).apply()

    var facilityLga: String
        get() = prefs.getString(KEY_FACILITY_LGA, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FACILITY_LGA, value).apply()

    var role: ClinicalRole?
        get() = ClinicalRole.fromCode(prefs.getString(KEY_CLINICAL_ROLE, null))
        set(value) = prefs.edit().putString(KEY_CLINICAL_ROLE, value?.code).apply()

    var clinicianName: String
        get() = prefs.getString(KEY_CLINICIAN_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CLINICIAN_NAME, value).apply()

    var fingerprintEnrolled: Boolean
        get() = prefs.getBoolean(KEY_FINGERPRINT_ENROLLED, false)
        set(value) = prefs.edit().putBoolean(KEY_FINGERPRINT_ENROLLED, value).apply()

    var assetsUnpacked: Boolean
        get() = prefs.getBoolean(KEY_ASSETS_UNPACKED, false)
        set(value) = prefs.edit().putBoolean(KEY_ASSETS_UNPACKED, value).apply()

    var prunedRegionsCount: Int
        get() = prefs.getInt(KEY_PRUNED_REGIONS_COUNT, 0)
        set(value) = prefs.edit().putInt(KEY_PRUNED_REGIONS_COUNT, value).apply()

    fun saveActivationDetails(
        countryCode: String,
        stateCode: String,
        facilityId: String,
        facilityName: String,
        facilityLga: String,
        role: ClinicalRole,
        prunedCount: Int,
    ) {
        prefs.edit()
            .putString(KEY_COUNTRY_CODE, countryCode)
            .putString(KEY_STATE_CODE, stateCode)
            .putString(KEY_FACILITY_ID, facilityId)
            .putString(KEY_FACILITY_NAME, facilityName)
            .putString(KEY_FACILITY_LGA, facilityLga)
            .putString(KEY_CLINICAL_ROLE, role.code)
            .putInt(KEY_PRUNED_REGIONS_COUNT, prunedCount)
            .putString(KEY_ONBOARDING_STEP, OnboardingStep.PROFILE_SETUP.name)
            .commit()
    }

    fun clearProvisioning() {
        prefs.edit()
            .remove(KEY_COUNTRY_CODE)
            .remove(KEY_STATE_CODE)
            .remove(KEY_FACILITY_ID)
            .remove(KEY_FACILITY_NAME)
            .remove(KEY_FACILITY_LGA)
            .remove(KEY_CLINICAL_ROLE)
            .remove(KEY_CLINICIAN_NAME)
            .putBoolean(KEY_FINGERPRINT_ENROLLED, false)
            .putBoolean(KEY_ASSETS_UNPACKED, false)
            .putInt(KEY_PRUNED_REGIONS_COUNT, 0)
            .putString(KEY_ONBOARDING_STEP, OnboardingStep.ACTIVATION.name)
            .commit()
    }

    fun getProvisionedProfile(): ProvisionedClinicProfile? {
        val currentRole = role ?: return null
        if (countryCode.isBlank() || stateCode.isBlank() || facilityId.isBlank()) return null
        return ProvisionedClinicProfile(
            countryCode = countryCode,
            stateCode = stateCode,
            facilityId = facilityId,
            facilityName = facilityName.ifBlank { "$stateCode Health Facility ($facilityId)" },
            facilityLga = facilityLga,
            role = currentRole,
            clinicianName = clinicianName,
            fingerprintEnrolled = fingerprintEnrolled,
            onboardingStep = onboardingStep,
            prunedRegionsCount = prunedRegionsCount,
        )
    }

    companion object {
        private const val PREFS_FILE_NAME = "clinical_offline_secure_prefs"
        private const val KEY_ONBOARDING_STEP = "onboarding_step"
        private const val KEY_COUNTRY_CODE = "country_code"
        private const val KEY_STATE_CODE = "state_code"
        private const val KEY_FACILITY_ID = "facility_id"
        private const val KEY_FACILITY_NAME = "facility_name"
        private const val KEY_FACILITY_LGA = "facility_lga"
        private const val KEY_CLINICAL_ROLE = "clinical_role"
        private const val KEY_CLINICIAN_NAME = "clinician_name"
        private const val KEY_FINGERPRINT_ENROLLED = "fingerprint_enrolled"
        private const val KEY_ASSETS_UNPACKED = "assets_unpacked"
        private const val KEY_PRUNED_REGIONS_COUNT = "pruned_regions_count"
    }
}
