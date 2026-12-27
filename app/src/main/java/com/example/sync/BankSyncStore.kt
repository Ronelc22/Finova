package com.example.sync

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

/**
 * Local reactive store for FINOVA Bank Sync & Email Sync.
 *
 * SECURITY RULE:
 * Detected items stored here are ALWAYS isolated from FinancialEngine, accounts,
 * balances, income, expenses, and statistics until explicitly confirmed by the user.
 */
object BankSyncHub {
    private const val FILE_NAME = "finova_bank_sync_v1.json"
    private const val DEDUP_WINDOW_MS = 24L * 60L * 60L * 1000L

    private val _state = MutableStateFlow(BankSyncState())
    val state: StateFlow<BankSyncState> = _state.asStateFlow()

    @Volatile
    private var initialized = false

    @Synchronized
    fun ensureLoaded(context: Context): BankSyncState {
        if (!initialized) {
            val loaded = loadFromDisk(context)
            _state.value = loaded.copy(
                notificationPermissionGranted = BankNotificationListenerService.isListenerEnabled(context),
                emailConfigs = loaded.emailConfigs.map { cfg ->
                    cfg.copy(hasSecureToken = SecureTokenStore.hasToken(context, cfg.provider))
                }
            )
            initialized = true
        } else {
            refreshPermissionState(context)
        }
        return _state.value
    }

    fun refreshPermissionState(context: Context) {
        val granted = BankNotificationListenerService.isListenerEnabled(context)
        val cur = _state.value
        val updatedEmails = cur.emailConfigs.map { cfg ->
            cfg.copy(hasSecureToken = SecureTokenStore.hasToken(context, cfg.provider))
        }
        if (cur.notificationPermissionGranted != granted || updatedEmails != cur.emailConfigs) {
            _state.value = cur.copy(
                notificationPermissionGranted = granted,
                emailConfigs = updatedEmails
            )
        }
    }

    /**
     * Checks cross-channel deduplication (notification vs email) using bank reference
     * or SHA-256 fingerprint + 24h amount/currency window, and ignores rejected fingerprints.
     */
    fun isDuplicateOrRejected(candidate: DetectedTransaction, current: BankSyncState = _state.value): Boolean {
        if (candidate.fingerprint in current.rejectedFingerprints) return true
        return current.detections.any { existing ->
            if (existing.fingerprint == candidate.fingerprint) return@any true
            if (!candidate.bankReference.isNullOrBlank() &&
                existing.bankId == candidate.bankId &&
                candidate.bankReference.equals(existing.bankReference, ignoreCase = true)
            ) return@any true
            if (existing.bankId == candidate.bankId &&
                candidate.amount != null &&
                existing.amount != null &&
                abs(existing.amount - candidate.amount) < 0.01 &&
                existing.currency.equals(candidate.currency, ignoreCase = true) &&
                abs(existing.dateMillis - candidate.dateMillis) <= DEDUP_WINDOW_MS
            ) return@any true
            false
        }
    }

    @Synchronized
    fun enqueueDetection(
        context: Context,
        candidate: DetectedTransaction,
        markRealNotification: Boolean = false,
        markRealEmail: Boolean = false
    ): Boolean {
        val cur = ensureLoaded(context)
        if (isDuplicateOrRejected(candidate, cur)) {
            return false
        }
        val safeCandidate = if (candidate.isReversal) {
            candidate.copy(status = DetectionStatus.REVERTED)
        } else {
            candidate.copy(status = DetectionStatus.PENDING)
        }
        val updatedBanks = cur.bankConfigs.map { cfg ->
            if (cfg.bankId == safeCandidate.bankId) {
                cfg.copy(
                    verifiedRealNotification = cfg.verifiedRealNotification || markRealNotification,
                    verifiedRealEmail = cfg.verifiedRealEmail || markRealEmail,
                    lastDetectedAtMillis = safeCandidate.createdAtMillis
                )
            } else cfg
        }
        val updated = cur.copy(
            bankConfigs = updatedBanks,
            detections = (listOf(safeCandidate) + cur.detections).take(250),
            lastSyncMillis = System.currentTimeMillis()
        )
        _state.value = updated
        persistToDisk(context, updated)
        return true
    }

    @Synchronized
    fun updateBankConfig(context: Context, bankId: BankId, transform: (BankSyncConfig) -> BankSyncConfig) {
        val cur = ensureLoaded(context)
        val updated = cur.copy(
            bankConfigs = cur.bankConfigs.map { if (it.bankId == bankId) transform(it) else it }
        )
        _state.value = updated
        persistToDisk(context, updated)
    }

    @Synchronized
    fun updateEmailConfig(context: Context, provider: EmailProviderType, transform: (EmailProviderConfig) -> EmailProviderConfig) {
        val cur = ensureLoaded(context)
        val updated = cur.copy(
            emailConfigs = cur.emailConfigs.map { if (it.provider == provider) transform(it) else it }
        )
        _state.value = updated
        persistToDisk(context, updated)
    }

    @Synchronized
    fun markConfirmed(
        context: Context,
        detectionId: String,
        linkedTransactionId: String,
        edited: DetectedTransaction? = null
    ) {
        val cur = ensureLoaded(context)
        val updated = cur.copy(
            detections = cur.detections.map { det ->
                if (det.id == detectionId) {
                    (edited ?: det).copy(
                        status = DetectionStatus.CONFIRMED,
                        linkedTransactionId = linkedTransactionId
                    )
                } else det
            }
        )
        _state.value = updated
        persistToDisk(context, updated)
    }

    @Synchronized
    fun updatePendingDetection(context: Context, edited: DetectedTransaction) {
        val cur = ensureLoaded(context)
        val updated = cur.copy(
            detections = cur.detections.map { det ->
                if (det.id == edited.id && det.status == DetectionStatus.PENDING) {
                    edited.copy(incomplete = edited.amount == null || edited.operationType == DetectedOperationType.UNKNOWN)
                } else det
            }
        )
        _state.value = updated
        persistToDisk(context, updated)
    }

    @Synchronized
    fun markRejected(context: Context, detectionId: String) {
        val cur = ensureLoaded(context)
        val target = cur.detections.firstOrNull { it.id == detectionId } ?: return
        val updated = cur.copy(
            detections = cur.detections.map { det ->
                if (det.id == detectionId) det.copy(status = DetectionStatus.REJECTED) else det
            },
            rejectedFingerprints = cur.rejectedFingerprints + target.fingerprint
        )
        _state.value = updated
        persistToDisk(context, updated)
    }

    @Synchronized
    fun logError(context: Context, origin: String, message: String) {
        val cur = ensureLoaded(context)
        val entry = SyncErrorEntry(origin = origin, message = message.take(260))
        val updated = cur.copy(errors = (listOf(entry) + cur.errors).take(25))
        _state.value = updated
        persistToDisk(context, updated)
    }

    @Synchronized
    fun clearErrors(context: Context) {
        val cur = ensureLoaded(context)
        val updated = cur.copy(errors = emptyList())
        _state.value = updated
        persistToDisk(context, updated)
    }

    fun setSyncing(syncing: Boolean, lastSyncMillis: Long? = null) {
        val cur = _state.value
        _state.value = cur.copy(
            isSyncing = syncing,
            lastSyncMillis = lastSyncMillis ?: cur.lastSyncMillis
        )
    }

    fun listInstalledApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return runCatching {
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .map { ri ->
                    InstalledAppInfo(
                        packageName = ri.activityInfo.packageName,
                        appLabel = ri.loadLabel(pm).toString()
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.appLabel.lowercase() }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun resetForTest(context: Context) {
        initialized = false
        File(context.filesDir, FILE_NAME).delete()
        _state.value = BankSyncState()
    }

    private fun loadFromDisk(context: Context): BankSyncState {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return BankSyncState()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val banksArr = root.optJSONArray("banks") ?: JSONArray()
            val bankMap = BankId.entries.associateWith { BankSyncConfig(bankId = it) }.toMutableMap()
            for (i in 0 until banksArr.length()) {
                val o = banksArr.getJSONObject(i)
                val id = BankId.safeParse(o.optString("bankId"))
                val sendersArr = o.optJSONArray("allowedSenders") ?: JSONArray()
                val senders = (0 until sendersArr.length()).mapNotNull { idx ->
                    sendersArr.optString(idx).trim().takeIf { it.isNotEmpty() }
                }
                bankMap[id] = BankSyncConfig(
                    bankId = id,
                    enabled = o.optBoolean("enabled", true),
                    packageName = o.optString("packageName"),
                    allowedSenders = senders,
                    verifiedRealNotification = o.optBoolean("verifiedRealNotification", false),
                    verifiedRealEmail = o.optBoolean("verifiedRealEmail", false),
                    lastDetectedAtMillis = o.optLong("lastDetectedAtMillis", -1L).takeIf { it > 0L }
                )
            }

            val emailsArr = root.optJSONArray("emails") ?: JSONArray()
            val emailMap = EmailProviderType.entries.associateWith { EmailProviderConfig(provider = it) }.toMutableMap()
            for (i in 0 until emailsArr.length()) {
                val o = emailsArr.getJSONObject(i)
                val p = EmailProviderType.safeParse(o.optString("provider"))
                emailMap[p] = EmailProviderConfig(
                    provider = p,
                    enabled = o.optBoolean("enabled", false),
                    connectedAccountEmail = o.optString("connectedAccountEmail").takeIf { it.isNotBlank() },
                    hasSecureToken = false,
                    imapHost = o.optString("imapHost"),
                    imapPort = o.optInt("imapPort", 993),
                    lastSyncMillis = o.optLong("lastSyncMillis", -1L).takeIf { it > 0L },
                    lastError = o.optString("lastError").takeIf { it.isNotBlank() }
                )
            }

            val detArr = root.optJSONArray("detections") ?: JSONArray()
            val detections = (0 until detArr.length()).mapNotNull { i ->
                val o = detArr.optJSONObject(i) ?: return@mapNotNull null
                DetectedTransaction(
                    id = o.optString("id"),
                    fingerprint = o.optString("fingerprint"),
                    bankId = BankId.safeParse(o.optString("bankId")),
                    source = DetectionSource.safeParse(o.optString("source")),
                    sourceOrigin = o.optString("sourceOrigin"),
                    operationType = DetectedOperationType.safeParse(o.optString("operationType")),
                    amount = if (o.has("amount") && !o.isNull("amount")) o.optDouble("amount") else null,
                    currency = o.optString("currency", "DOP"),
                    dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                    merchantOrBeneficiary = o.optString("merchantOrBeneficiary"),
                    bankReference = o.optString("bankReference").takeIf { it.isNotBlank() },
                    relatedAccountId = o.optString("relatedAccountId").takeIf { it.isNotBlank() },
                    toAccountId = o.optString("toAccountId").takeIf { it.isNotBlank() },
                    category = o.optString("category", "Otros"),
                    briefSnippet = o.optString("briefSnippet"),
                    incomplete = o.optBoolean("incomplete", false),
                    isReversal = o.optBoolean("isReversal", false),
                    status = DetectionStatus.safeParse(o.optString("status")),
                    linkedTransactionId = o.optString("linkedTransactionId").takeIf { it.isNotBlank() },
                    notes = o.optString("notes").takeIf { it.isNotBlank() },
                    createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }

            val rejArr = root.optJSONArray("rejectedFingerprints") ?: JSONArray()
            val rejected = (0 until rejArr.length()).mapNotNull { rejArr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()

            val errArr = root.optJSONArray("errors") ?: JSONArray()
            val errors = (0 until errArr.length()).mapNotNull { i ->
                val o = errArr.optJSONObject(i) ?: return@mapNotNull null
                SyncErrorEntry(
                    id = o.optString("id"),
                    timestampMillis = o.optLong("ts", System.currentTimeMillis()),
                    origin = o.optString("origin"),
                    message = o.optString("msg")
                )
            }

            BankSyncState(
                bankConfigs = BankId.entries.map { bankMap.getValue(it) },
                emailConfigs = EmailProviderType.entries.map { emailMap.getValue(it) },
                detections = detections,
                rejectedFingerprints = rejected,
                errors = errors,
                lastSyncMillis = root.optLong("lastSyncMillis", -1L).takeIf { it > 0L }
            )
        }.getOrDefault(BankSyncState())
    }

    private fun persistToDisk(context: Context, state: BankSyncState) {
        runCatching {
            val root = JSONObject().apply {
                state.lastSyncMillis?.let { put("lastSyncMillis", it) }
                put("banks", JSONArray().apply {
                    state.bankConfigs.forEach { b ->
                        put(JSONObject().apply {
                            put("bankId", b.bankId.name)
                            put("enabled", b.enabled)
                            put("packageName", b.packageName)
                            put("allowedSenders", JSONArray(b.allowedSenders))
                            put("verifiedRealNotification", b.verifiedRealNotification)
                            put("verifiedRealEmail", b.verifiedRealEmail)
                            b.lastDetectedAtMillis?.let { put("lastDetectedAtMillis", it) }
                        })
                    }
                })
                put("emails", JSONArray().apply {
                    state.emailConfigs.forEach { e ->
                        put(JSONObject().apply {
                            put("provider", e.provider.name)
                            put("enabled", e.enabled)
                            e.connectedAccountEmail?.let { put("connectedAccountEmail", it) }
                            put("imapHost", e.imapHost)
                            put("imapPort", e.imapPort)
                            e.lastSyncMillis?.let { put("lastSyncMillis", it) }
                            e.lastError?.let { put("lastError", it) }
                        })
                    }
                })
                put("detections", JSONArray().apply {
                    state.detections.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id)
                            put("fingerprint", d.fingerprint)
                            put("bankId", d.bankId.name)
                            put("source", d.source.name)
                            put("sourceOrigin", d.sourceOrigin)
                            put("operationType", d.operationType.name)
                            if (d.amount != null) put("amount", d.amount)
                            put("currency", d.currency)
                            put("dateMillis", d.dateMillis)
                            put("merchantOrBeneficiary", d.merchantOrBeneficiary)
                            d.bankReference?.let { put("bankReference", it) }
                            d.relatedAccountId?.let { put("relatedAccountId", it) }
                            d.toAccountId?.let { put("toAccountId", it) }
                            put("category", d.category)
                            put("briefSnippet", d.briefSnippet)
                            put("incomplete", d.incomplete)
                            put("isReversal", d.isReversal)
                            put("status", d.status.name)
                            d.linkedTransactionId?.let { put("linkedTransactionId", it) }
                            d.notes?.let { put("notes", it) }
                            put("createdAtMillis", d.createdAtMillis)
                        })
                    }
                })
                put("rejectedFingerprints", JSONArray(state.rejectedFingerprints.toList()))
                put("errors", JSONArray().apply {
                    state.errors.forEach { e ->
                        put(JSONObject().apply {
                            put("id", e.id)
                            put("ts", e.timestampMillis)
                            put("origin", e.origin)
                            put("msg", e.message)
                        })
                    }
                })
            }
            File(context.filesDir, FILE_NAME).writeText(root.toString(), Charsets.UTF_8)
        }
    }
}
