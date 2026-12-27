package com.example.sync

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class EmailSyncSummary(
    val messagesChecked: Int = 0,
    val detectionsAdded: Int = 0,
    val errors: List<String> = emptyList()
)

/**
 * Real REST clients for Gmail API (Google OAuth 2.0) and Microsoft Graph (Outlook OAuth 2.0).
 * - Uses Bearer tokens encrypted in Android Keystore via [SecureTokenStore].
 * - Never requests or stores email passwords.
 * - Never persists full email bodies; only extracts structured transaction fields + brief snippet.
 */
object EmailSyncEngine {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun syncAllEnabled(context: Context): EmailSyncSummary = withContext(Dispatchers.IO) {
        val state = BankSyncHub.ensureLoaded(context)
        val enabledBanks = state.bankConfigs.filter { it.enabled && it.allowedSenders.isNotEmpty() }
        if (enabledBanks.isEmpty()) {
            return@withContext EmailSyncSummary(
                errors = listOf("Configura al menos un remitente bancario autorizado antes de sincronizar correo.")
            )
        }

        BankSyncHub.setSyncing(true)
        var checked = 0
        var added = 0
        val errors = mutableListOf<String>()

        try {
            state.emailConfigs.filter { it.enabled }.forEach { emailCfg ->
                when (emailCfg.provider) {
                    EmailProviderType.GMAIL -> {
                        val token = SecureTokenStore.getToken(context, EmailProviderType.GMAIL)
                        if (token.isNullOrBlank()) {
                            val msg = "Gmail no tiene un token OAuth 2.0 activo. Conecta tu cuenta para sincronizar."
                            errors += msg
                            BankSyncHub.updateEmailConfig(context, EmailProviderType.GMAIL) { it.copy(lastError = msg) }
                        } else {
                            val res = syncGmail(context, token, enabledBanks)
                            checked += res.messagesChecked
                            added += res.detectionsAdded
                            errors += res.errors
                            BankSyncHub.updateEmailConfig(context, EmailProviderType.GMAIL) {
                                it.copy(lastSyncMillis = System.currentTimeMillis(), lastError = res.errors.firstOrNull())
                            }
                        }
                    }

                    EmailProviderType.OUTLOOK -> {
                        val token = SecureTokenStore.getToken(context, EmailProviderType.OUTLOOK)
                        if (token.isNullOrBlank()) {
                            val msg = "Outlook no tiene un token OAuth 2.0 activo. Conecta tu cuenta Microsoft."
                            errors += msg
                            BankSyncHub.updateEmailConfig(context, EmailProviderType.OUTLOOK) { it.copy(lastError = msg) }
                        } else {
                            val res = syncOutlook(context, token, enabledBanks)
                            checked += res.messagesChecked
                            added += res.detectionsAdded
                            errors += res.errors
                            BankSyncHub.updateEmailConfig(context, EmailProviderType.OUTLOOK) {
                                it.copy(lastSyncMillis = System.currentTimeMillis(), lastError = res.errors.firstOrNull())
                            }
                        }
                    }

                    EmailProviderType.IMAP -> {
                        val msg = "IMAP sin contraseña requiere XOAUTH2 o pasarela segura en servidor. Configura el host para dejarlo listo."
                        errors += msg
                        BankSyncHub.updateEmailConfig(context, EmailProviderType.IMAP) { it.copy(lastError = msg) }
                    }
                }
            }
            errors.forEach { BankSyncHub.logError(context, "EmailSync", it) }
        } finally {
            BankSyncHub.setSyncing(false, lastSyncMillis = System.currentTimeMillis())
        }

        EmailSyncSummary(messagesChecked = checked, detectionsAdded = added, errors = errors)
    }

    private fun syncGmail(
        context: Context,
        bearerToken: String,
        banks: List<BankSyncConfig>
    ): EmailSyncSummary {
        var checked = 0
        var added = 0
        val errors = mutableListOf<String>()

        banks.forEach { bank ->
            val fromQuery = bank.allowedSenders.joinToString(" OR ") { "from:$it" }
            val encodedQ = URLEncoder.encode("($fromQuery) newer_than:14d", "UTF-8")
            val listUrl = "https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=12&q=$encodedQ"
            val listReq = Request.Builder()
                .url(listUrl)
                .header("Authorization", "Bearer $bearerToken")
                .build()

            runCatching {
                client.newCall(listReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        errors += "Gmail HTTP ${resp.code} para ${bank.bankId.shortName}"
                        return@use
                    }
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val messages = json.optJSONArray("messages") ?: return@use
                    val adapter = BankAdapterRegistry.forBank(bank.bankId)

                    for (i in 0 until messages.length()) {
                        val msgId = messages.getJSONObject(i).optString("id")
                        if (msgId.isBlank()) continue
                        val detailUrl = "https://gmail.googleapis.com/gmail/v1/users/me/messages/$msgId?format=metadata&metadataHeaders=Subject&metadataHeaders=From&metadataHeaders=Date"
                        val detailReq = Request.Builder()
                            .url(detailUrl)
                            .header("Authorization", "Bearer $bearerToken")
                            .build()
                        client.newCall(detailReq).execute().use { dResp ->
                            if (!dResp.isSuccessful) return@use
                            val dJson = JSONObject(dResp.body?.string().orEmpty())
                            val snippet = dJson.optString("snippet")
                            val internalDate = dJson.optLong("internalDate", System.currentTimeMillis())
                            val headers = dJson.optJSONObject("payload")?.optJSONArray("headers")
                            var subject = ""
                            var sender = ""
                            if (headers != null) {
                                for (h in 0 until headers.length()) {
                                    val ho = headers.getJSONObject(h)
                                    when (ho.optString("name").lowercase()) {
                                        "subject" -> subject = ho.optString("value")
                                        "from" -> sender = ho.optString("value")
                                    }
                                }
                            }
                            checked++
                            if (isSenderAuthorized(sender, bank.allowedSenders)) {
                                val det = adapter.parseEmail(subject, snippet, sender, DetectionSource.EMAIL_GMAIL, internalDate)
                                if (det != null && BankSyncHub.enqueueDetection(context, det, markRealEmail = true)) {
                                    added++
                                }
                            }
                        }
                    }
                }
            }.onFailure { err ->
                errors += "Error Gmail (${bank.bankId.shortName}): ${err.localizedMessage ?: "fallo de red"}"
            }
        }

        return EmailSyncSummary(checked, added, errors)
    }

    private fun syncOutlook(
        context: Context,
        bearerToken: String,
        banks: List<BankSyncConfig>
    ): EmailSyncSummary {
        var checked = 0
        var added = 0
        val errors = mutableListOf<String>()
        val url = "https://graph.microsoft.com/v1.0/me/messages?\$top=20&\$select=subject,bodyPreview,from,receivedDateTime"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $bearerToken")
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    errors += "Outlook Graph HTTP ${resp.code}"
                    return@use
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val values = json.optJSONArray("value") ?: return@use
                for (i in 0 until values.length()) {
                    val m = values.getJSONObject(i)
                    val subject = m.optString("subject")
                    val snippet = m.optString("bodyPreview")
                    val sender = m.optJSONObject("from")?.optJSONObject("emailAddress")?.optString("address").orEmpty()
                    checked++
                    val matchedBank = banks.firstOrNull { isSenderAuthorized(sender, it.allowedSenders) } ?: continue
                    val det = BankAdapterRegistry.forBank(matchedBank.bankId)
                        .parseEmail(subject, snippet, sender, DetectionSource.EMAIL_OUTLOOK, System.currentTimeMillis())
                    if (det != null && BankSyncHub.enqueueDetection(context, det, markRealEmail = true)) {
                        added++
                    }
                }
            }
        }.onFailure { err ->
            errors += "Error Outlook: ${err.localizedMessage ?: "fallo de red"}"
        }

        return EmailSyncSummary(checked, added, errors)
    }

    fun isSenderAuthorized(senderHeader: String, allowedSenders: List<String>): Boolean {
        if (senderHeader.isBlank() || allowedSenders.isEmpty()) return false
        val lower = senderHeader.lowercase()
        return allowedSenders.any { pattern ->
            val clean = pattern.trim().lowercase()
            clean.isNotEmpty() && lower.contains(clean)
        }
    }
}
