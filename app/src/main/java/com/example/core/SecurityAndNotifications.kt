package com.example.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.example.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom

object SecurityUtils {
    private const val PREFS_NAME = "finova_security_prefs"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_LOCK_ENABLED = "lock_enabled"
    private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun savePinLocally(context: Context, pin: String): Pair<String, String> {
        val salt = generateSalt()
        val hash = hashPin(pin, salt)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .putBoolean(KEY_LOCK_ENABLED, true)
            .apply()
        return hash to salt
    }

    fun clearPinLocally(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .putBoolean(KEY_LOCK_ENABLED, false)
            .putBoolean(KEY_BIOMETRIC_ENABLED, false)
            .apply()
    }

    fun isLockEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_LOCK_ENABLED, false)

    fun isBiometricEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_BIOMETRIC_ENABLED, false)

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val savedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return hashPin(pin, salt) == savedHash
    }

    fun showBiometricPrompt(
        context: Context,
        title: String,
        subtitle: String,
        cancelLabel: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("Biometría requiere Android 9 o superior.")
            return
        }
        try {
            val prompt = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButton(cancelLabel, context.mainExecutor) { _, _ -> }
                .build()
            prompt.authenticate(
                CancellationSignal(),
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString().orEmpty())
                    }
                }
            )
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "No se pudo iniciar biometría.")
        }
    }
}

object FinovaNotifier {
    private const val CHANNEL_ID = "finova_alerts"

    fun sendAlert(context: Context, id: Int, title: String, message: String) {
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Alertas Financieras Finova",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                manager.createNotificationChannel(channel)
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .build()
            manager.notify(id, notification)
        } catch (_: Exception) {
            // Permission may not be granted yet; ignore safely
        }
    }
}

object ReportExporter {
    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun exportCsv(context: Context, data: FinovaDataSnapshot): File {
        val file = File(exportsDir(context), "finova_movimientos_${DateUtils.monthKey()}.csv")
        val sb = StringBuilder()
        sb.appendLine("Fecha,Tipo,Categoria,Descripcion,Monto,Moneda,Etiquetas,Notas")
        data.transactions.forEach { tx ->
            val date = DateUtils.formatShortDate(tx.dateMillis, data.profile.language)
            val tags = tx.tags.joinToString("|")
            val desc = tx.description.replace(",", " ").replace("\n", " ")
            val note = tx.notes.orEmpty().replace(",", " ").replace("\n", " ")
            sb.appendLine("$date,${tx.type},${tx.category},$desc,${tx.amount},${tx.currency},$tags,$note")
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun exportPdf(context: Context, data: FinovaDataSnapshot, report: FinancialHealthReport): File {
        val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
        val file = File(exportsDir(context), "finova_informe_${DateUtils.monthKey()}.pdf")
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = AndroidColor.rgb(16, 185, 129)
            textSize = 24f
            isFakeBoldText = true
        }
        val headerPaint = Paint().apply {
            color = AndroidColor.rgb(15, 23, 42)
            textSize = 14f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = AndroidColor.rgb(51, 65, 85)
            textSize = 11f
        }

        var y = 52f
        canvas.drawText("FINOVA — Informe Financiero", 40f, y, titlePaint)
        y += 22f
        canvas.drawText("Fecha: ${DateUtils.formatShortDate(System.currentTimeMillis(), data.profile.language)}  |  Moneda: $cur", 40f, y, bodyPaint)
        y += 30f

        canvas.drawText("Resumen Ejecutivo", 40f, y, headerPaint)
        y += 18f
        listOf(
            "Patrimonio Neto: ${CurrencyHelper.format(report.totalNetWorth, cur)}",
            "Liquidez Disponible: ${CurrencyHelper.format(report.liquidBalance, cur)}",
            "Ingresos del período: ${CurrencyHelper.format(report.periodIncome, cur)}",
            "Gastos del período: ${CurrencyHelper.format(report.periodExpenses, cur)}",
            "Deuda Total Pendiente: ${CurrencyHelper.format(report.totalDebt, cur)}",
            "Ahorros Acumulados: ${CurrencyHelper.format(report.totalSavingsGoals, cur)}",
            "Tasa de ahorro: ${String.format("%.1f%%", report.savingsRatePercent)}  |  DTI: ${String.format("%.1f%%", report.debtToIncomePercent)}",
            "Suscripciones (eq. mensual / anual): ${CurrencyHelper.format(report.monthlySubscriptionEquivalent, cur)} / ${CurrencyHelper.format(report.annualSubscriptionProjection, cur)}"
        ).forEach { line ->
            canvas.drawText(line, 44f, y, bodyPaint)
            y += 16f
        }

        y += 18f
        canvas.drawText("Principales Categorías de Gasto", 40f, y, headerPaint)
        y += 18f
        report.topExpenseCategories.take(8).forEach { (cat, amt) ->
            canvas.drawText("• $cat: ${CurrencyHelper.format(amt, cur)}", 44f, y, bodyPaint)
            y += 15f
        }

        y += 18f
        canvas.drawText("Préstamos Activos", 40f, y, headerPaint)
        y += 18f
        data.loans.filter { it.loanStatus() == LoanStatus.ACTIVE }.take(6).forEach { loan ->
            canvas.drawText("• ${loan.name} (${loan.annualInterestRate}%): ${CurrencyHelper.format(loan.remainingBalance, loan.currency)}", 44f, y, bodyPaint)
            y += 15f
        }

        y += 18f
        canvas.drawText("Últimos Movimientos", 40f, y, headerPaint)
        y += 18f
        data.transactions.take(15).forEach { tx ->
            if (y < 810f) {
                val sign = if (tx.transactionType() == TransactionType.INCOME) "+" else "-"
                canvas.drawText(
                    "${DateUtils.formatDayMonth(tx.dateMillis)}  $sign${CurrencyHelper.format(tx.amount, tx.currency)}  ${tx.category} — ${tx.description.take(28)}",
                    44f, y, bodyPaint
                )
                y += 14f
            }
        }

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun exportBackupJson(context: Context, data: FinovaDataSnapshot): File {
        val file = File(exportsDir(context), "finova_backup_${DateUtils.monthKey()}.json")
        val root = JSONObject().apply {
            put("app", "Finova")
            put("exportedAt", System.currentTimeMillis())
            put("primaryCurrency", data.profile.primaryCurrency)
            put("accounts", JSONArray(data.accounts.map {
                JSONObject().put("name", it.name).put("type", it.type).put("balance", it.currentBalance).put("currency", it.currency)
            }))
            put("transactionsCount", data.transactions.size)
            put("loansCount", data.loans.size)
            put("goalsCount", data.goals.size)
        }
        file.writeText(root.toString(2), Charsets.UTF_8)
        return file
    }
}
