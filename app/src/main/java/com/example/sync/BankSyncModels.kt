package com.example.sync

import java.util.UUID

enum class BankId(
    val displayName: String,
    val shortName: String
) {
    POPULAR("Banco Popular Dominicano", "Popular"),
    BANRESERVAS("Banreservas", "Banreservas"),
    BHD("BHD León", "BHD"),
    QIK("Qik Banco Digital", "Qik");

    companion object {
        fun safeParse(raw: String): BankId =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: POPULAR
    }
}

enum class DetectionSource(val labelEs: String, val labelEn: String) {
    NOTIFICATION("Notificación Android", "Android Notification"),
    EMAIL_GMAIL("Correo (Gmail)", "Email (Gmail)"),
    EMAIL_OUTLOOK("Correo (Outlook)", "Email (Outlook)"),
    EMAIL_IMAP("Correo (IMAP)", "Email (IMAP)");

    val isEmail: Boolean get() = this != NOTIFICATION

    companion object {
        fun safeParse(raw: String): DetectionSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NOTIFICATION
    }
}

enum class DetectedOperationType(val labelEs: String, val labelEn: String) {
    INCOME("Depósito / Ingreso", "Deposit / Income"),
    EXPENSE("Compra / Pago", "Purchase / Payment"),
    TRANSFER("Transferencia", "Transfer"),
    WITHDRAWAL("Retiro", "Withdrawal"),
    UNKNOWN("Por clasificar", "Unclassified");

    companion object {
        fun safeParse(raw: String): DetectedOperationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNKNOWN
    }
}

enum class DetectionStatus(val labelEs: String, val labelEn: String) {
    PENDING("Pendiente", "Pending"),
    CONFIRMED("Contabilizada", "Confirmed"),
    REJECTED("Rechazada", "Rejected"),
    REVERTED("Revertida", "Reverted");

    companion object {
        fun safeParse(raw: String): DetectionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class EmailProviderType(
    val displayName: String,
    val shortLabel: String,
    val authModeLabelEs: String
) {
    GMAIL("Gmail (Google OAuth 2.0)", "Gmail", "OAuth 2.0 · Solo lectura"),
    OUTLOOK("Outlook (Microsoft Graph)", "Outlook", "OAuth 2.0 · Mail.Read"),
    IMAP("IMAP (Solo lectura)", "IMAP", "Sin contraseñas almacenadas");

    companion object {
        fun safeParse(raw: String): EmailProviderType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GMAIL
    }
}

data class BankSyncConfig(
    val bankId: BankId,
    val enabled: Boolean = true,
    // Intentionally empty by default: never invent bank package IDs; user selects from installed apps.
    val packageName: String = "",
    // User-configurable authorized sender addresses or domains (never hardcoded guesses).
    val allowedSenders: List<String> = emptyList(),
    val verifiedRealNotification: Boolean = false,
    val verifiedRealEmail: Boolean = false,
    val lastDetectedAtMillis: Long? = null
) {
    val isVerified: Boolean get() = verifiedRealNotification || verifiedRealEmail
}

data class EmailProviderConfig(
    val provider: EmailProviderType,
    val enabled: Boolean = false,
    val connectedAccountEmail: String? = null,
    val hasSecureToken: Boolean = false,
    val imapHost: String = "",
    val imapPort: Int = 993,
    val lastSyncMillis: Long? = null,
    val lastError: String? = null
)

data class DetectedTransaction(
    val id: String = "det_${UUID.randomUUID().toString().replace("-", "").take(16)}",
    val fingerprint: String,
    val bankId: BankId,
    val source: DetectionSource,
    val sourceOrigin: String, // Package name or sender address
    val operationType: DetectedOperationType,
    val amount: Double?, // Null when notification hides or omits amount
    val currency: String = "DOP",
    val dateMillis: Long = System.currentTimeMillis(),
    val merchantOrBeneficiary: String = "",
    val bankReference: String? = null,
    val relatedAccountId: String? = null,
    val toAccountId: String? = null, // Filled when user classifies as internal transfer
    val category: String = "Otros",
    val briefSnippet: String = "", // Minimal sanitized snippet; never stores full email body
    val incomplete: Boolean = false,
    val isReversal: Boolean = false,
    val status: DetectionStatus = DetectionStatus.PENDING,
    val linkedTransactionId: String? = null,
    val notes: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class SyncErrorEntry(
    val id: String = UUID.randomUUID().toString().take(8),
    val timestampMillis: Long = System.currentTimeMillis(),
    val origin: String,
    val message: String
)

data class InstalledAppInfo(
    val packageName: String,
    val appLabel: String
)

data class BankSyncState(
    val notificationPermissionGranted: Boolean = false,
    val bankConfigs: List<BankSyncConfig> = BankId.entries.map { BankSyncConfig(bankId = it) },
    val emailConfigs: List<EmailProviderConfig> = EmailProviderType.entries.map { EmailProviderConfig(provider = it) },
    val detections: List<DetectedTransaction> = emptyList(),
    val rejectedFingerprints: Set<String> = emptySet(),
    val errors: List<SyncErrorEntry> = emptyList(),
    val lastSyncMillis: Long? = null,
    val isSyncing: Boolean = false
) {
    val pendingDetections: List<DetectedTransaction>
        get() = detections.filter { it.status == DetectionStatus.PENDING }.sortedByDescending { it.dateMillis }

    val historyDetections: List<DetectedTransaction>
        get() = detections.filter { it.status != DetectionStatus.PENDING }.sortedByDescending { it.createdAtMillis }

    val lastDetected: DetectedTransaction?
        get() = detections.maxByOrNull { it.createdAtMillis }

    val activeBanksCount: Int
        get() = bankConfigs.count { it.enabled && (it.packageName.isNotBlank() || it.allowedSenders.isNotEmpty()) }

    val connectedEmailsCount: Int
        get() = emailConfigs.count { it.enabled && it.hasSecureToken }
}
