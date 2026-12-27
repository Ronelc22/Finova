package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.*
import com.example.data.FinovaLocalAiRouter
import com.example.sync.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinovaSyncAndSpeedTest {

    private lateinit var context: Context
    private val baseTime = 1_765_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        BankSyncHub.resetForTest(context)
    }

    @Test
    fun bankAdapters_parseCoreOperationsAndFilterPromotions() {
        // Banco Popular - Purchase
        val popular = BankAdapterRegistry.forBank(BankId.POPULAR)
            .parseNotification(
                title = "Compra aprobada",
                body = "Consumo por RD$ 2,450.00 en Supermercado Nacional. Ref: POP99881",
                packageName = "test.popular",
                timestampMillis = baseTime
            )
        assertNotNull(popular)
        assertEquals(BankId.POPULAR, popular!!.bankId)
        assertEquals(DetectedOperationType.EXPENSE, popular.operationType)
        assertEquals(2450.0, popular.amount!!, 0.01)
        assertEquals("DOP", popular.currency)
        assertEquals("POP99881", popular.bankReference)
        assertEquals(DetectionStatus.PENDING, popular.status)
        assertFalse(popular.incomplete)

        // Banreservas - Deposit / Income
        val banreservas = BankAdapterRegistry.forBank(BankId.BANRESERVAS)
            .parseEmail(
                subject = "Notificación de depósito recibido",
                snippet = "Recibiste un depósito por monto RD$ 45,000.00 de parte de Nomina Empresa. Ref: BR44120",
                sender = "notificaciones@ejemplo.invalid",
                source = DetectionSource.EMAIL_GMAIL,
                timestampMillis = baseTime + 1000L
            )
        assertNotNull(banreservas)
        assertEquals(DetectedOperationType.INCOME, banreservas!!.operationType)
        assertEquals(45000.0, banreservas.amount!!, 0.01)
        assertEquals("BR44120", banreservas.bankReference)

        // BHD León - Internal Transfer
        val bhd = BankAdapterRegistry.forBank(BankId.BHD)
            .parseNotification(
                title = "Transferencia realizada",
                body = "Transferencia por US$ 150.00 hacia Cuenta Ahorro USD. Comprobante: BHD77123",
                packageName = "test.bhd",
                timestampMillis = baseTime + 2000L
            )
        assertNotNull(bhd)
        assertEquals(DetectedOperationType.TRANSFER, bhd!!.operationType)
        assertEquals("USD", bhd.currency)
        assertEquals(150.0, bhd.amount!!, 0.01)
        assertEquals("Transferencia", bhd.category)

        // Qik Banco Digital - ATM Withdrawal
        val qik = BankAdapterRegistry.forBank(BankId.QIK)
            .parseNotification(
                title = "Retiro en cajero",
                body = "Retiro ATM por RD$ 3,000.00. Ref: QIK55012",
                packageName = "test.qik",
                timestampMillis = baseTime + 3000L
            )
        assertNotNull(qik)
        assertEquals(DetectedOperationType.WITHDRAWAL, qik!!.operationType)
        assertEquals(3000.0, qik.amount!!, 0.01)

        // Incomplete / hidden notification stays marked incomplete
        val hidden = BankAdapterRegistry.forBank(BankId.POPULAR)
            .parseNotification(
                title = "Pago procesado",
                body = "Se realizó un pago por monto **** oculto",
                packageName = "test.popular",
                timestampMillis = baseTime + 4000L
            )
        assertNotNull(hidden)
        assertNull(hidden!!.amount)
        assertTrue(hidden.incomplete)

        // Promotional email MUST be ignored
        val promo = BankAdapterRegistry.forBank(BankId.QIK)
            .parseEmail(
                subject = "Promoción especial de temporada",
                snippet = "Participa en el sorteo de cashback extra y solicita tu tarjeta preaprobada.",
                sender = "marketing@ejemplo.invalid",
                source = DetectionSource.EMAIL_GMAIL,
                timestampMillis = baseTime + 5000L
            )
        assertNull(promo)
    }

    @Test
    fun bankSyncHub_crossChannelDedup_andRejectedSuppression() {
        val notif = BankAdapterRegistry.forBank(BankId.POPULAR)
            .parseNotification(
                title = "Compra",
                body = "Compra por RD$ 1,200.00 en Farmacia Carol. Ref: REF12345",
                packageName = "test.popular",
                timestampMillis = baseTime
            )!!
        assertTrue(BankSyncHub.enqueueDetection(context, notif, markRealNotification = false, markRealEmail = false))

        // Same movement arriving via email with matching reference -> deduplicated
        val emailSameRef = BankAdapterRegistry.forBank(BankId.POPULAR)
            .parseEmail(
                subject = "Alerta de compra",
                snippet = "Consumo por RD$ 1,200.00 en Farmacia Carol. Ref: REF12345",
                sender = "alertas@ejemplo.invalid",
                source = DetectionSource.EMAIL_GMAIL,
                timestampMillis = baseTime + 60_000L
            )!!
        assertFalse(BankSyncHub.enqueueDetection(context, emailSameRef))

        // Same bank + same amount + same currency within 24h without ref -> deduplicated
        val emailSameAmt = BankAdapterRegistry.forBank(BankId.POPULAR)
            .parseEmail(
                subject = "Consumo tarjeta",
                snippet = "Compra aprobada por RD$ 1,200.00 en Carol",
                sender = "alertas@ejemplo.invalid",
                source = DetectionSource.EMAIL_OUTLOOK,
                timestampMillis = baseTime + 120_000L
            )!!
        assertFalse(BankSyncHub.enqueueDetection(context, emailSameAmt))

        // Reject first detection -> fingerprint must never reappear
        BankSyncHub.markRejected(context, notif.id)
        val afterReject = BankSyncHub.state.value
        assertEquals(DetectionStatus.REJECTED, afterReject.detections.first().status)
        assertTrue(afterReject.pendingDetections.isEmpty())
        assertFalse(BankSyncHub.enqueueDetection(context, notif.copy(id = "new_id_retry")))
    }

    @Test
    fun bankSyncHub_reversalAndEditConfirmTransitions_keepPendingIsolatedFromBalances() {
        val acc = FinancialAccount(id = "acc1", name = "Principal", currentBalance = 10_000.0, currency = "DOP")
        val snapshot = FinovaDataSnapshot(
            profile = UserProfile(primaryCurrency = "DOP", language = "es"),
            accounts = listOf(acc),
            transactions = listOf(
                FinancialTransaction(
                    id = "tx1",
                    type = TransactionType.EXPENSE.name,
                    amount = 500.0,
                    currency = "DOP",
                    dateMillis = baseTime,
                    accountId = "acc1",
                    category = "Alimentación",
                    description = "Café"
                )
            )
        )
        val reportBefore = FinancialEngine.buildHealthReport(snapshot, TimePeriod.MONTHLY)

        // Enqueue pending detection (MUST NOT alter FinancialEngine report)
        val det = BankAdapterRegistry.forBank(BankId.BHD)
            .parseNotification(
                title = "Compra",
                body = "Consumo por RD$ 3,500.00 en Sirena. Ref: BHD88001",
                packageName = "test.bhd",
                timestampMillis = baseTime
            )!!
        assertTrue(BankSyncHub.enqueueDetection(context, det))
        val reportWithPending = FinancialEngine.buildHealthReport(snapshot, TimePeriod.MONTHLY)
        assertEquals(reportBefore.liquidBalance, reportWithPending.liquidBalance, 0.001)
        assertEquals(reportBefore.periodExpenses, reportWithPending.periodExpenses, 0.001)

        // Edit and confirm
        val edited = det.copy(amount = 3400.0, category = "Alimentación")
        BankSyncHub.updatePendingDetection(context, edited)
        assertEquals(3400.0, BankSyncHub.state.value.pendingDetections.first().amount!!, 0.01)
        BankSyncHub.markConfirmed(context, det.id, "sync_${det.id}", edited)
        val confirmed = BankSyncHub.state.value.detections.first { it.id == det.id }
        assertEquals(DetectionStatus.CONFIRMED, confirmed.status)
        assertEquals("sync_${det.id}", confirmed.linkedTransactionId)

        // Reversal notification is categorized as REVERTED, not PENDING
        val rev = BankAdapterRegistry.forBank(BankId.BANRESERVAS)
            .parseNotification(
                title = "Reverso de compra",
                body = "Reverso aplicado por RD$ 800.00 en Comercio XYZ. Ref: REV9901",
                packageName = "test.banreservas",
                timestampMillis = baseTime + 5000L
            )!!
        assertTrue(rev.isReversal)
        assertTrue(BankSyncHub.enqueueDetection(context, rev))
        val storedRev = BankSyncHub.state.value.detections.first { it.id == rev.id }
        assertEquals(DetectionStatus.REVERTED, storedRev.status)
    }

    @Test
    fun bankSyncConfig_startsUnverifiedWithoutInventedPackageNames() {
        val fresh = BankSyncHub.ensureLoaded(context)
        assertEquals(4, fresh.bankConfigs.size)
        fresh.bankConfigs.forEach { cfg ->
            assertTrue("Package name must not be invented for ${cfg.bankId}", cfg.packageName.isBlank())
            assertFalse("${cfg.bankId} must start unverified", cfg.verifiedRealNotification)
            assertFalse("${cfg.bankId} must start unverified", cfg.verifiedRealEmail)
        }
    }

    @Test
    fun localAiRouter_solvesSimpleQueriesFastAndDelegatesWritesToGemini() {
        val acc = FinancialAccount(id = "acc1", name = "Ahorros", currentBalance = 25_000.0, currency = "DOP")
        val loan = LoanItem(id = "l1", name = "Préstamo Auto", remainingBalance = 120_000.0, annualInterestRate = 14.5, currency = "DOP")
        val sub = SubscriptionItem(id = "s1", name = "Streaming", price = 600.0, currency = "DOP", status = SubscriptionStatus.ACTIVE.name)
        val snapshot = FinovaDataSnapshot(
            profile = UserProfile(primaryCurrency = "DOP", language = "es"),
            accounts = listOf(acc),
            loans = listOf(loan),
            subscriptions = listOf(sub),
            transactions = listOf(
                FinancialTransaction(
                    id = "t1",
                    type = TransactionType.EXPENSE.name,
                    amount = 1500.0,
                    currency = "DOP",
                    dateMillis = System.currentTimeMillis(),
                    accountId = "acc1",
                    category = "Alimentación",
                    description = "Supermercado"
                )
            )
        )
        val report = FinancialEngine.buildHealthReport(snapshot, TimePeriod.MONTHLY)
        val pending = listOf(
            DetectedTransaction(
                fingerprint = "fp_test",
                bankId = BankId.POPULAR,
                source = DetectionSource.NOTIFICATION,
                sourceOrigin = "test",
                operationType = DetectedOperationType.EXPENSE,
                amount = 950.0,
                merchantOrBeneficiary = "Café",
                dateMillis = baseTime
            )
        )

        val bal = FinovaLocalAiRouter.tryAnswerLocally("¿Cuál es mi balance total?", snapshot, report, pending)
        assertNotNull(bal)
        assertTrue(bal!!.elapsedMs <= 200L)
        assertTrue(bal.text.contains("25"))

        val spent = FinovaLocalAiRouter.tryAnswerLocally("¿Cuánto gasté este mes?", snapshot, report, pending)
        assertNotNull(spent)
        assertTrue(spent!!.toolsUsed.contains("get_financial_summary"))

        val debts = FinovaLocalAiRouter.tryAnswerLocally("¿Cuánto debo en mis deudas?", snapshot, report, pending)
        assertNotNull(debts)
        assertTrue(debts!!.text.contains("Préstamo Auto"))

        val pendAns = FinovaLocalAiRouter.tryAnswerLocally("¿Qué movimientos pendientes por confirmar tengo?", snapshot, report, pending)
        assertNotNull(pendAns)
        assertTrue(pendAns!!.text.contains("Café"))

        val subsAns = FinovaLocalAiRouter.tryAnswerLocally("Muéstrame mis suscripciones", snapshot, report, pending)
        assertNotNull(subsAns)
        assertTrue(subsAns!!.text.contains("1"))

        val recentAns = FinovaLocalAiRouter.tryAnswerLocally("Últimos movimientos", snapshot, report, pending)
        assertNotNull(recentAns)
        assertTrue(recentAns!!.text.contains("Supermercado"))

        val debtAnalysis = FinovaLocalAiRouter.tryAnswerLocally("Analiza mis deudas", snapshot, report, pending)
        assertNotNull(debtAnalysis)
        assertTrue(debtAnalysis!!.text.contains("Préstamo Auto"))
        assertTrue(debtAnalysis.toolsUsed.contains("simulate_payoff"))

        val diag = FinovaLocalAiRouter.tryAnswerLocally("Diagnóstico financiero", snapshot, report, pending)
        assertNotNull(diag)
        assertTrue(diag!!.text.contains("Patrimonio neto"))

        // Write and strategic intents MUST go to Gemini (return null here)
        assertNull(FinovaLocalAiRouter.tryAnswerLocally("Registra un gasto de 500 en café", snapshot, report, pending))
        assertNull(FinovaLocalAiRouter.tryAnswerLocally("Crea un plan avalancha para pagar mis deudas", snapshot, report, pending))
    }
}
