package com.example.sync

import java.security.MessageDigest
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Independent adapter contract for each supported bank.
 * Adapters only interpret text structure; they never invent package names or sender credentials.
 */
interface BankAdapter {
    val bankId: BankId
    fun parseNotification(
        title: String,
        body: String,
        packageName: String,
        timestampMillis: Long
    ): DetectedTransaction?

    fun parseEmail(
        subject: String,
        snippet: String,
        sender: String,
        source: DetectionSource,
        timestampMillis: Long
    ): DetectedTransaction?
}

object SharedFinancialTextExtractor {

    private val PROMO_KEYWORDS = listOf(
        "promoción", "promocion", "oferta", "descuento", "participa", "sorteo",
        "preaprobado", "pre-aprobado", "publicidad", "newsletter", "boletín",
        "boletin", "unsubscribe", "cancelar suscripción", "cashback extra",
        "solicita tu", "aplica ahora", "conoce más", "beneficios exclusivos"
    )

    private val TRANSACTION_KEYWORDS = listOf(
        "compra", "consumo", "pago", "transferencia", "depósito", "deposito",
        "retiro", "crédito", "credito", "débito", "debito", "abono", "cargo",
        "recibiste", "enviaste", "pagaste", "reverso", "reversa", "devolución", "devolucion"
    )

    private val AMOUNT_REGEX = Regex(
        """(?i)(RD\$|DOP|US\$|USD|EUR|€|MX\$|MXN)?\s*([0-9]{1,3}(?:[,.][0-9]{3})*(?:[.,][0-9]{2})|[0-9]+(?:[.,][0-9]{2})?)\s*(DOP|USD|EUR|RD\$|US\$)?"""
    )

    private val LABELED_AMOUNT_REGEX = Regex(
        """(?i)(?:monto|importe|valor|total|por)\s*[:\-]?\s*(RD\$|DOP|US\$|USD|EUR|€)?\s*([0-9]{1,3}(?:[,.][0-9]{3})*(?:[.,][0-9]{2})|[0-9]+(?:[.,][0-9]{2})?)"""
    )

    private val REF_REGEX = Regex(
        """(?i)(?:ref(?:erencia)?|autorizaci[oó]n|auth|comprobante|transacci[oó]n|n[uú]mero|no\.)\s*[:#\-]?\s*([A-Z0-9\-]{5,24})"""
    )

    private val MERCHANT_REGEX = Regex(
        """(?i)(?:en|comercio|establecimiento|beneficiario|destinatario|a favor de|de parte de|hacia)\s+([A-Za-z0-9ÁÉÍÓÚáéíóúÑñ&.'\- ]{2,40})"""
    )

    private val HIDDEN_MASK_REGEX = Regex("""\*{3,}|XXXX|oculto|privado""", RegexOption.IGNORE_CASE)

    fun isPromotionalOrNonFinancial(subject: String, body: String): Boolean {
        val combined = "$subject $body".lowercase()
        val hasTxKeyword = TRANSACTION_KEYWORDS.any { it in combined }
        val hasPromo = PROMO_KEYWORDS.any { it in combined }
        return !hasTxKeyword || (hasPromo && !LABELED_AMOUNT_REGEX.containsMatchIn(combined) && !REF_REGEX.containsMatchIn(combined))
    }

    fun extractCurrency(text: String): String {
        val upper = text.uppercase()
        return when {
            "US$" in upper || "USD" in upper || "DÓLAR" in upper || "DOLAR" in upper -> "USD"
            "EUR" in upper || "€" in upper -> "EUR"
            "MX$" in upper || "MXN" in upper -> "MXN"
            else -> "DOP"
        }
    }

    fun extractAmount(text: String): Double? {
        if (text.isBlank()) return null
        val labeled = LABELED_AMOUNT_REGEX.find(text)?.groupValues?.getOrNull(2)
        if (!labeled.isNullOrBlank()) {
            parseLocalizedNumber(labeled)?.takeIf { it > 0.0 }?.let { return it }
        }
        // Fallback: prefer match with an explicit currency symbol
        val allMatches = AMOUNT_REGEX.findAll(text).toList()
        val withCurrency = allMatches.firstOrNull { m ->
            m.groupValues[1].isNotBlank() || m.groupValues[3].isNotBlank()
        }
        if (withCurrency != null) {
            parseLocalizedNumber(withCurrency.groupValues[2])?.takeIf { it > 0.0 }?.let { return it }
        }
        return null
    }

    fun parseLocalizedNumber(raw: String): Double? {
        val cleaned = raw.trim().replace(" ", "")
        if (cleaned.isEmpty()) return null
        val lastDot = cleaned.lastIndexOf('.')
        val lastComma = cleaned.lastIndexOf(',')
        val normalized = when {
            lastDot > lastComma && lastComma >= 0 -> cleaned.replace(",", "")
            lastComma > lastDot && lastDot >= 0 -> cleaned.replace(".", "").replace(",", ".")
            lastComma >= 0 && cleaned.length - lastComma == 3 -> cleaned.replace(",", ".")
            lastComma >= 0 -> cleaned.replace(",", "")
            else -> cleaned
        }
        return normalized.toDoubleOrNull()
    }

    fun extractReference(text: String): String? {
        val raw = REF_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim() ?: return null
        return raw.takeIf { it.any { c -> c.isDigit() } }
    }

    fun extractMerchant(text: String): String {
        val m = MERCHANT_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return m.split(Regex("""(?i)\b(por|con|el|la|ref|fecha|monto|desde|mediante)\b"""))
            .firstOrNull()
            ?.trim(' ', '.', ',', ':', '-')
            ?.take(48)
            .orEmpty()
    }

    fun detectOperationType(text: String): Pair<DetectedOperationType, Boolean> {
        val lower = normalize(text)
        val isReversal = "revers" in lower || "devolucion" in lower || "anulada" in lower || "cancelada" in lower
        val type = when {
            "retiro" in lower || "cajero" in lower || "atm" in lower -> DetectedOperationType.WITHDRAWAL
            "transferencia" in lower || "traspaso" in lower || "lbtr" in lower || "ach" in lower -> DetectedOperationType.TRANSFER
            "deposito" in lower || "abono" in lower || "recibiste" in lower || "credito a cuenta" in lower || "nomina" in lower -> DetectedOperationType.INCOME
            "compra" in lower || "consumo" in lower || "pago" in lower || "cargo" in lower || "debito" in lower || "factur" in lower -> DetectedOperationType.EXPENSE
            else -> DetectedOperationType.UNKNOWN
        }
        return type to isReversal
    }

    fun suggestCategory(merchant: String, text: String, type: DetectedOperationType): String {
        if (type == DetectedOperationType.TRANSFER) return "Transferencia"
        if (type == DetectedOperationType.INCOME) {
            return if ("nomina" in normalize(text) || "salario" in normalize(text)) "Salario" else "Otros ingresos"
        }
        val combined = normalize("$merchant $text")
        return when {
            listOf("super", "mercado", "restaur", "cafe", "pizza", "uber eats", "pedidosya", "sirena", "nacional", "bravo", "jumbo").any { it in combined } -> "Alimentación"
            listOf("uber", "combustible", "gasolina", "texaco", "shell", "sunix", "peaje", "transp").any { it in combined } -> "Transporte"
            listOf("edenorte", "edesur", "edeeste", "claro", "altice", "internet", "agua", "caasd", "luz").any { it in combined } -> "Servicios"
            listOf("farmacia", "clinica", "hospital", "laboratorio", "medico", "salud").any { it in combined } -> "Salud"
            listOf("netflix", "spotify", "disney", "apple", "google", "amazon prime", "suscrip").any { it in combined } -> "Suscripciones"
            listOf("prestamo", "cuota", "tarjeta").any { it in combined } -> "Préstamos"
            else -> "Otros"
        }
    }

    fun computeFingerprint(
        bankId: BankId,
        amount: Double?,
        currency: String,
        dateMillis: Long,
        reference: String?,
        merchant: String
    ): String {
        val dayBucket = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(dateMillis))
        val amtPart = if (amount != null) String.format(Locale.US, "%.2f", amount) else "NA"
        val keyPart = if (!reference.isNullOrBlank()) {
            "ref:${reference.uppercase()}"
        } else {
            "m:${normalize(merchant).replace(Regex("[^a-z0-9]"), "").take(20)}"
        }
        val raw = "${bankId.name}|$amtPart|${currency.uppercase()}|$dayBucket|$keyPart"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(28)
    }

    fun isIncompleteNotification(amount: Double?, text: String): Boolean =
        amount == null || HIDDEN_MASK_REGEX.containsMatchIn(text) && amount == null

    fun normalize(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .trim()

    fun sanitizeSnippet(raw: String): String =
        raw.replace(Regex("\\s+"), " ").trim().take(220)
}

abstract class BaseDominicanBankAdapter : BankAdapter {
    override fun parseNotification(
        title: String,
        body: String,
        packageName: String,
        timestampMillis: Long
    ): DetectedTransaction? {
        val combined = "$title $body".trim()
        if (combined.isBlank()) return null
        if (SharedFinancialTextExtractor.isPromotionalOrNonFinancial(title, body)) return null
        return buildDetection(
            title = title,
            body = body,
            source = DetectionSource.NOTIFICATION,
            sourceOrigin = packageName,
            timestampMillis = timestampMillis
        )
    }

    override fun parseEmail(
        subject: String,
        snippet: String,
        sender: String,
        source: DetectionSource,
        timestampMillis: Long
    ): DetectedTransaction? {
        val combined = "$subject $snippet".trim()
        if (combined.isBlank()) return null
        if (SharedFinancialTextExtractor.isPromotionalOrNonFinancial(subject, snippet)) return null
        return buildDetection(
            title = subject,
            body = snippet,
            source = source,
            sourceOrigin = sender,
            timestampMillis = timestampMillis
        )
    }

    protected open fun buildDetection(
        title: String,
        body: String,
        source: DetectionSource,
        sourceOrigin: String,
        timestampMillis: Long
    ): DetectedTransaction {
        val full = "$title. $body"
        val amount = SharedFinancialTextExtractor.extractAmount(full)
        val currency = SharedFinancialTextExtractor.extractCurrency(full)
        val (opType, isReversal) = SharedFinancialTextExtractor.detectOperationType(full)
        val merchant = SharedFinancialTextExtractor.extractMerchant(full)
        val ref = SharedFinancialTextExtractor.extractReference(full)
        val incomplete = SharedFinancialTextExtractor.isIncompleteNotification(amount, full) ||
            opType == DetectedOperationType.UNKNOWN
        val fp = SharedFinancialTextExtractor.computeFingerprint(
            bankId = bankId,
            amount = amount,
            currency = currency,
            dateMillis = timestampMillis,
            reference = ref,
            merchant = merchant.ifBlank { title }
        )
        return DetectedTransaction(
            fingerprint = fp,
            bankId = bankId,
            source = source,
            sourceOrigin = sourceOrigin,
            operationType = opType,
            amount = amount,
            currency = currency,
            dateMillis = timestampMillis,
            merchantOrBeneficiary = merchant.ifBlank { title.take(40) },
            bankReference = ref,
            category = SharedFinancialTextExtractor.suggestCategory(merchant, full, opType),
            briefSnippet = SharedFinancialTextExtractor.sanitizeSnippet(body.ifBlank { title }),
            incomplete = incomplete,
            isReversal = isReversal,
            status = if (isReversal) DetectionStatus.REVERTED else DetectionStatus.PENDING,
            createdAtMillis = System.currentTimeMillis()
        )
    }
}

class PopularBankAdapter : BaseDominicanBankAdapter() {
    override val bankId: BankId = BankId.POPULAR
}

class BanreservasAdapter : BaseDominicanBankAdapter() {
    override val bankId: BankId = BankId.BANRESERVAS
}

class BhdLeonAdapter : BaseDominicanBankAdapter() {
    override val bankId: BankId = BankId.BHD
}

class QikBankAdapter : BaseDominicanBankAdapter() {
    override val bankId: BankId = BankId.QIK
}

object BankAdapterRegistry {
    private val adapters: Map<BankId, BankAdapter> = mapOf(
        BankId.POPULAR to PopularBankAdapter(),
        BankId.BANRESERVAS to BanreservasAdapter(),
        BankId.BHD to BhdLeonAdapter(),
        BankId.QIK to QikBankAdapter()
    )

    fun forBank(bankId: BankId): BankAdapter = adapters.getValue(bankId)
}
