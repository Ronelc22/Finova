package com.example.core

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AccountType(val labelEs: String, val labelEn: String) {
    CASH("Efectivo", "Cash"),
    BANK("Cuenta bancaria", "Bank account"),
    DEBIT("Tarjeta de débito", "Debit card"),
    CREDIT("Tarjeta de crédito", "Credit card"),
    WALLET("Billetera electrónica", "Digital wallet"),
    SAVINGS("Cuenta de ahorro", "Savings account"),
    OTHER("Otra", "Other");

    companion object {
        fun safeParse(raw: String): AccountType =
            entries.firstOrNull { it.name == raw.uppercase() } ?: OTHER
    }
}

enum class TransactionType(val labelEs: String, val labelEn: String) {
    INCOME("Ingreso", "Income"),
    EXPENSE("Gasto", "Expense"),
    TRANSFER("Transferencia", "Transfer");

    companion object {
        fun safeParse(raw: String): TransactionType =
            entries.firstOrNull { it.name == raw.uppercase() } ?: EXPENSE
    }
}

enum class RecurrenceFrequency(val labelEs: String, val labelEn: String, val monthsEquivalent: Double) {
    DAILY("Diaria", "Daily", 0.0329),
    WEEKLY("Semanal", "Weekly", 0.2301),
    BIWEEKLY("Quincenal", "Biweekly", 0.4603),
    MONTHLY("Mensual", "Monthly", 1.0),
    QUARTERLY("Trimestral", "Quarterly", 3.0),
    YEARLY("Anual", "Yearly", 12.0);

    companion object {
        fun safeParse(raw: String): RecurrenceFrequency =
            entries.firstOrNull { it.name == raw.uppercase() } ?: MONTHLY
    }
}

enum class RecurringStatus(val labelEs: String, val labelEn: String) {
    PENDING("Pendiente", "Pending"),
    PAID("Pagado", "Paid"),
    OVERDUE("Vencido", "Overdue");

    companion object {
        fun safeParse(raw: String): RecurringStatus =
            entries.firstOrNull { it.name == raw.uppercase() } ?: PENDING
    }
}

enum class SubscriptionStatus(val labelEs: String, val labelEn: String) {
    ACTIVE("Activa", "Active"),
    PAUSED("Pausada", "Paused"),
    CANCELLED("Cancelada", "Cancelled");

    companion object {
        fun safeParse(raw: String): SubscriptionStatus =
            entries.firstOrNull { it.name == raw.uppercase() } ?: ACTIVE
    }
}

enum class AmortizationMethod(val labelEs: String, val labelEn: String) {
    FRENCH("Francés (Cuota fija)", "French (Fixed payment)"),
    GERMAN("Alemán (Capital fijo)", "German (Fixed principal)");

    companion object {
        fun safeParse(raw: String): AmortizationMethod =
            entries.firstOrNull { it.name == raw.uppercase() } ?: FRENCH
    }
}

enum class LoanStatus(val labelEs: String, val labelEn: String) {
    ACTIVE("Activo", "Active"),
    PAID_OFF("Saldado", "Paid off");

    companion object {
        fun safeParse(raw: String): LoanStatus =
            entries.firstOrNull { it.name == raw.uppercase() } ?: ACTIVE
    }
}

enum class TimePeriod(val labelEs: String, val labelEn: String) {
    WEEKLY("Semanal", "Weekly"),
    MONTHLY("Mensual", "Monthly"),
    QUARTERLY("Trimestral", "Quarterly"),
    YEARLY("Anual", "Yearly")
}

object DefaultCategories {
    val incomeEs = listOf("Salario", "Comisiones", "Negocios", "Inversiones", "Ingresos adicionales", "Otros ingresos")
    val expenseEs = listOf(
        "Alimentación", "Transporte", "Vivienda", "Servicios", "Entretenimiento",
        "Compras", "Salud", "Educación", "Préstamos", "Ahorro", "Suscripciones", "Otros"
    )
    const val GENERAL_BUDGET = "GENERAL"
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val primaryCurrency: String = "DOP",
    val language: String = "es",
    val themeMode: String = "LIGHT",
    val biometricsEnabled: Boolean = false,
    val hideBalances: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val visualStyle: String = "PREMIUM",
    val accentColorHex: String = "#124B38",
    val customAccentColors: List<String> = emptyList(),
    val glassIntensity: Double = 0.68,
    val surfaceTransparency: Double = 0.58,
    val blurRadiusDp: Double = 14.0,
    val cardCornerRadiusDp: Double = 24.0,
    val buttonStyle: String = "PILL",
    val chartStyle: String = "SOLID",
    val visualDensity: String = "COMFORTABLE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancialAccount(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = AccountType.BANK.name,
    val initialBalance: Double = 0.0,
    val currentBalance: Double = 0.0,
    val currency: String = "DOP",
    val colorHex: String = "#10B981",
    val iconName: String = "AccountBalance",
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun accountType(): AccountType = AccountType.safeParse(type)
}

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val amount: Double = 0.0,
    val currency: String = "DOP",
    val dateMillis: Long = System.currentTimeMillis(),
    val accountId: String = "",
    val toAccountId: String? = null,
    val category: String = "Otros",
    val description: String = "",
    val notes: String? = null,
    val tags: List<String> = emptyList(),
    val receiptUri: String? = null,
    val recurring: Boolean = false,
    val frequency: String? = null,
    val loanId: String? = null,
    val goalId: String? = null,
    val idempotencyKey: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun transactionType(): TransactionType = TransactionType.safeParse(type)
}

@Keep
@IgnoreExtraProperties
data class BudgetItem(
    @DocumentId val id: String = "",
    val category: String = DefaultCategories.GENERAL_BUDGET,
    val monthlyLimit: Double = 0.0,
    val monthKey: String = "",
    val currency: String = "DOP",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LoanItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val lender: String = "",
    val initialPrincipal: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val annualInterestRate: Double = 0.0,
    val monthlyPayment: Double = 0.0,
    val startDateMillis: Long = System.currentTimeMillis(),
    val dueDateMillis: Long = System.currentTimeMillis(),
    val paymentFrequency: String = RecurrenceFrequency.MONTHLY.name,
    val totalInstallments: Long = 12L,
    val paidInstallments: Long = 0L,
    val amortizationMethod: String = AmortizationMethod.FRENCH.name,
    val extraFees: Double = 0.0,
    val interestPaid: Double = 0.0,
    val totalPaid: Double = 0.0,
    val nextPaymentDateMillis: Long = System.currentTimeMillis(),
    val accountId: String? = null,
    val currency: String = "DOP",
    val status: String = LoanStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun loanStatus(): LoanStatus = LoanStatus.safeParse(status)
    fun method(): AmortizationMethod = AmortizationMethod.safeParse(amortizationMethod)
    val completionProgress: Float
        get() = if (initialPrincipal <= 0.0) 1f
        else ((initialPrincipal - remainingBalance) / initialPrincipal).toFloat().coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class LoanPayment(
    @DocumentId val id: String = "",
    val loanId: String = "",
    val accountId: String = "",
    val amount: Double = 0.0,
    val principalPortion: Double = 0.0,
    val interestPortion: Double = 0.0,
    val feesPortion: Double = 0.0,
    val extraordinary: Boolean = false,
    val dateMillis: Long = System.currentTimeMillis(),
    val notes: String? = null,
    val transactionId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecurringPayment(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "Servicios",
    val amount: Double = 0.0,
    val currency: String = "DOP",
    val dueDateMillis: Long = System.currentTimeMillis(),
    val frequency: String = RecurrenceFrequency.MONTHLY.name,
    val accountId: String = "",
    val status: String = RecurringStatus.PENDING.name,
    val reminderDaysBefore: Long = 3L,
    val notes: String? = null,
    val active: Boolean = true,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun recurringStatus(): RecurringStatus = RecurringStatus.safeParse(status)
    fun freq(): RecurrenceFrequency = RecurrenceFrequency.safeParse(frequency)
}

@Keep
@IgnoreExtraProperties
data class SubscriptionItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val currency: String = "USD",
    val frequency: String = RecurrenceFrequency.MONTHLY.name,
    val nextBillingDateMillis: Long = System.currentTimeMillis(),
    val accountId: String = "",
    val status: String = SubscriptionStatus.ACTIVE.name,
    val reminderEnabled: Boolean = true,
    val reminderDaysBefore: Long = 2L,
    val totalSpent: Double = 0.0,
    val category: String = "Entretenimiento",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun subStatus(): SubscriptionStatus = SubscriptionStatus.safeParse(status)
    fun freq(): RecurrenceFrequency = RecurrenceFrequency.safeParse(frequency)
}

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val name: String = "",
    val targetAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val currency: String = "DOP",
    val deadlineDateMillis: Long = System.currentTimeMillis(),
    val monthlyContribution: Double = 0.0,
    val accountId: String? = null,
    val iconName: String = "Savings",
    val colorHex: String = "#10B981",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val progress: Float
        get() = if (targetAmount <= 0.0) 0f else (savedAmount / targetAmount).toFloat().coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class CustomCategory(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val iconName: String = "Category",
    val colorHex: String = "#3B82F6",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMessageRecord(
    @DocumentId val id: String = "",
    val role: String = "user",
    val text: String = "",
    val toolsUsed: List<String> = emptyList(),
    val contentKind: String = "INFO",
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class FinovaDataSnapshot(
    val profile: UserProfile = UserProfile(),
    val accounts: List<FinancialAccount> = emptyList(),
    val transactions: List<FinancialTransaction> = emptyList(),
    val budgets: List<BudgetItem> = emptyList(),
    val loans: List<LoanItem> = emptyList(),
    val loanPayments: List<LoanPayment> = emptyList(),
    val recurringPayments: List<RecurringPayment> = emptyList(),
    val subscriptions: List<SubscriptionItem> = emptyList(),
    val goals: List<SavingsGoal> = emptyList(),
    val customCategories: List<CustomCategory> = emptyList()
)
