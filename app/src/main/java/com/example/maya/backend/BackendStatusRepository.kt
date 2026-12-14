package com.example.maya.backend

data class BackendStatusSnapshot(
    val localVaultEncrypted: Boolean = true,
    val cloudSyncConnected: Boolean = false,
    val geminiCloudConnected: Boolean = false,
    val statusSummary: String = "Local Encrypted Vault Active • Cloud AI & Sync require Firebase",
    val lastLocalBackupTime: Long? = null
)

/**
 * Reports transparent backend and synchronization state.
 * Because Firebase setup was declined, all storage operates in local encrypted Room + DataStore mode,
 * with manual SAF encrypted backup/restore available anytime.
 */
class BackendStatusRepository {
    fun getStatus(lastBackupAt: Long?): BackendStatusSnapshot {
        return BackendStatusSnapshot(
            localVaultEncrypted = true,
            cloudSyncConnected = false,
            geminiCloudConnected = false,
            statusSummary = "Local AES-256 Vault Active • Enable Firebase to connect Gemini AI & Firestore cloud sync",
            lastLocalBackupTime = lastBackupAt
        )
    }
}
