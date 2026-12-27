package com.example.data

import com.example.core.*
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

object FinovaAiTools {

    val readToolNames = setOf(
        "get_accounts",
        "get_balance",
        "get_transactions",
        "get_categories",
        "get_budgets",
        "get_recurring_payments",
        "get_debts",
        "get_financial_summary"
    )

    fun toolDisplayLabel(name: String, isEn: Boolean): String = when (name) {
        "get_accounts" -> if (isEn) "Checking accounts" else "Consultando cuentas"
        "get_balance" -> if (isEn) "Checking balance" else "Consultando balance"
        "get_transactions" -> if (isEn) "Searching transactions" else "Buscando movimientos"
        "create_transaction" -> if (isEn) "Preparing transaction" else "Preparando movimiento"
        "update_transaction" -> if (isEn) "Preparing edit" else "Preparando modificación"
        "delete_transaction" -> if (isEn) "Preparing deletion" else "Preparando eliminación"
        "get_categories" -> if (isEn) "Reading categories" else "Consultando categorías"
        "get_budgets" -> if (isEn) "Checking budgets" else "Consultando presupuestos"
        "create_budget" -> if (isEn) "Preparing budget" else "Preparando presupuesto"
        "get_recurring_payments" -> if (isEn) "Checking recurring bills" else "Consultando pagos recurrentes"
        "create_recurring_payment" -> if (isEn) "Preparing reminder" else "Preparando recordatorio"
        "update_recurring_payment" -> if (isEn) "Updating recurring bill" else "Actualizando recurrente"
        "get_debts" -> if (isEn) "Checking debts" else "Consultando deudas"
        "register_debt_payment" -> if (isEn) "Preparing debt payment" else "Preparando pago de deuda"
        "prepare_transfer" -> if (isEn) "Preparing transfer" else "Preparando transferencia"
        "get_financial_summary" -> if (isEn) "Building summary" else "Calculando resumen"
        else -> if (isEn) "Running tool" else "Ejecutando consulta"
    }

    val allDeclarations: List<FunctionDeclaration> = listOf(
        FunctionDeclaration(
            name = "get_accounts",
            description = "Lista todas las cuentas financieras activas (y opcionalmente archivadas) del usuario con sus saldos reales y monedas.",
            parameters = mapOf(
                "includeArchived" to Schema.boolean("Si es true incluye cuentas archivadas.")
            ),
            optionalParameters = listOf("includeArchived")
        ),
        FunctionDeclaration(
            name = "get_balance",
            description = "Obtiene el balance líquido total, patrimonio neto, deuda total y ahorros acumulados en la moneda principal.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "get_transactions",
            description = "Consulta los movimientos reales del usuario con filtros opcionales de tipo, categoría, texto, cuenta o mes (yyyy-MM).",
            parameters = mapOf(
                "type" to Schema.enumeration(
                    description = "Tipo de movimiento a filtrar.",
                    values = listOf("INCOME", "EXPENSE", "TRANSFER")
                ),
                "category" to Schema.string("Categoría a filtrar, ej. Alimentación, Servicios, Salario."),
                "query" to Schema.string("Texto a buscar en descripción o notas."),
                "accountNameOrId" to Schema.string("ID o nombre parcial de la cuenta."),
                "monthKey" to Schema.string("Mes en formato yyyy-MM."),
                "limit" to Schema.integer("Cantidad máxima de movimientos (1 a 30).")
            ),
            optionalParameters = listOf("type", "category", "query", "accountNameOrId", "monthKey", "limit")
        ),
        FunctionDeclaration(
            name = "create_transaction",
            description = "PREPARA (sin guardar aún) un ingreso o gasto real para que el usuario confirme con un botón. Pide primero los datos si falta monto o descripción.",
            parameters = mapOf(
                "type" to Schema.enumeration(
                    description = "INCOME para ingreso, EXPENSE para gasto.",
                    values = listOf("INCOME", "EXPENSE")
                ),
                "amount" to Schema.double("Monto positivo del movimiento."),
                "currency" to Schema.string("Código de moneda (DOP, USD, EUR, MXN, COP, GBP)."),
                "category" to Schema.string("Categoría financiera."),
                "description" to Schema.string("Descripción clara del movimiento."),
                "accountNameOrId" to Schema.string("Nombre o ID de la cuenta afectada."),
                "dateIso" to Schema.string("Fecha opcional en formato yyyy-MM-dd."),
                "notes" to Schema.string("Notas adicionales opcionales.")
            ),
            optionalParameters = listOf("currency", "accountNameOrId", "dateIso", "notes")
        ),
        FunctionDeclaration(
            name = "update_transaction",
            description = "PREPARA la modificación de un movimiento existente (por ID o el último movimiento que coincida con la descripción/categoría). Requiere confirmación.",
            parameters = mapOf(
                "transactionId" to Schema.string("ID exacto del movimiento si se conoce."),
                "matchQuery" to Schema.string("Texto para localizar el movimiento más reciente si no se conoce el ID."),
                "newAmount" to Schema.double("Nuevo monto positivo."),
                "newCategory" to Schema.string("Nueva categoría."),
                "newDescription" to Schema.string("Nueva descripción."),
                "newAccountNameOrId" to Schema.string("Nueva cuenta (nombre o ID)."),
                "newDateIso" to Schema.string("Nueva fecha yyyy-MM-dd."),
                "newNotes" to Schema.string("Nuevas notas.")
            ),
            optionalParameters = listOf(
                "transactionId", "matchQuery", "newAmount", "newCategory",
                "newDescription", "newAccountNameOrId", "newDateIso", "newNotes"
            )
        ),
        FunctionDeclaration(
            name = "delete_transaction",
            description = "PREPARA la eliminación de un movimiento existente. Acción de alto riesgo: requiere DOBLE confirmación del usuario.",
            parameters = mapOf(
                "transactionId" to Schema.string("ID exacto del movimiento a eliminar."),
                "matchQuery" to Schema.string("Descripción o categoría para ubicar el movimiento si no hay ID.")
            ),
            optionalParameters = listOf("transactionId", "matchQuery")
        ),
        FunctionDeclaration(
            name = "get_categories",
            description = "Lista las categorías de ingresos, gastos y categorías personalizadas disponibles en FINOVA.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "get_budgets",
            description = "Obtiene los presupuestos configurados y el porcentaje consumido real por categoría.",
            parameters = mapOf(
                "monthKey" to Schema.string("Mes en formato yyyy-MM (por defecto el mes actual).")
            ),
            optionalParameters = listOf("monthKey")
        ),
        FunctionDeclaration(
            name = "create_budget",
            description = "PREPARA la creación o actualización de un presupuesto mensual por categoría (o GENERAL).",
            parameters = mapOf(
                "category" to Schema.string("Categoría o GENERAL para presupuesto global."),
                "monthlyLimit" to Schema.double("Límite mensual positivo."),
                "currency" to Schema.string("Moneda del presupuesto (DOP, USD, etc.)."),
                "monthKey" to Schema.string("Mes en formato yyyy-MM.")
            ),
            optionalParameters = listOf("currency", "monthKey")
        ),
        FunctionDeclaration(
            name = "get_recurring_payments",
            description = "Consulta pagos recurrentes, obligaciones próximas, vencidas y suscripciones activas o pausadas.",
            parameters = mapOf(
                "includeInactive" to Schema.boolean("Incluir recurrentes inactivos o suscripciones canceladas.")
            ),
            optionalParameters = listOf("includeInactive")
        ),
        FunctionDeclaration(
            name = "create_recurring_payment",
            description = "PREPARA un recordatorio/obligación recurrente (NUNCA ejecuta movimientos bancarios automáticos). Soporta DAILY, WEEKLY, BIWEEKLY, MONTHLY, QUARTERLY, YEARLY.",
            parameters = mapOf(
                "name" to Schema.string("Nombre de la obligación o pago recurrente."),
                "category" to Schema.string("Categoría."),
                "amount" to Schema.double("Monto estimado positivo."),
                "currency" to Schema.string("Moneda (DOP, USD, etc.)."),
                "frequency" to Schema.enumeration(
                    description = "Frecuencia del recordatorio.",
                    values = listOf("DAILY", "WEEKLY", "BIWEEKLY", "MONTHLY", "QUARTERLY", "YEARLY")
                ),
                "startDateIso" to Schema.string("Fecha de inicio/próximo vencimiento en yyyy-MM-dd."),
                "endDateIso" to Schema.string("Fecha de finalización opcional en yyyy-MM-dd."),
                "accountNameOrId" to Schema.string("Cuenta sugerida opcional."),
                "reminderDaysBefore" to Schema.integer("Días de anticipación para el aviso (0 a 30)."),
                "notes" to Schema.string("Notas adicionales.")
            ),
            optionalParameters = listOf(
                "currency", "startDateIso", "endDateIso", "accountNameOrId", "reminderDaysBefore", "notes"
            )
        ),
        FunctionDeclaration(
            name = "update_recurring_payment",
            description = "PREPARA la actualización de un pago recurrente (monto, frecuencia, fecha, activar/desactivar) o cambiar estado de una suscripción. Desactivar o cancelar requiere DOBLE confirmación.",
            parameters = mapOf(
                "id" to Schema.string("ID del pago recurrente o suscripción."),
                "nameQuery" to Schema.string("Nombre para buscar el recurrente o suscripción."),
                "targetType" to Schema.enumeration(
                    description = "RECURRING o SUBSCRIPTION.",
                    values = listOf("RECURRING", "SUBSCRIPTION")
                ),
                "newAmount" to Schema.double("Nuevo monto positivo (solo recurrentes)."),
                "newFrequency" to Schema.enumeration(
                    description = "Nueva frecuencia.",
                    values = listOf("DAILY", "WEEKLY", "BIWEEKLY", "MONTHLY", "QUARTERLY", "YEARLY")
                ),
                "nextDueDateIso" to Schema.string("Nueva fecha de vencimiento yyyy-MM-dd."),
                "endDateIso" to Schema.string("Nueva fecha de fin yyyy-MM-dd."),
                "active" to Schema.boolean("true para activar, false para desactivar/pausar."),
                "subscriptionStatus" to Schema.enumeration(
                    description = "Estado para suscripciones.",
                    values = listOf("ACTIVE", "PAUSED", "CANCELLED")
                )
            ),
            optionalParameters = listOf(
                "id", "nameQuery", "targetType", "newAmount", "newFrequency",
                "nextDueDateIso", "endDateIso", "active", "subscriptionStatus"
            )
        ),
        FunctionDeclaration(
            name = "get_debts",
            description = "Lista todos los préstamos y deudas activas con saldo restante, tasa anual, cuota mensual, próximo pago y comparativa Avalancha vs Bola de Nieve.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "register_debt_payment",
            description = "PREPARA un pago o abono extraordinario a un préstamo activo desde una cuenta existente. Requiere confirmación.",
            parameters = mapOf(
                "loanNameOrId" to Schema.string("Nombre o ID del préstamo."),
                "amount" to Schema.double("Monto positivo del pago."),
                "accountNameOrId" to Schema.string("Nombre o ID de la cuenta origen."),
                "extraordinary" to Schema.boolean("true si es abono directo al capital."),
                "notes" to Schema.string("Notas opcionales.")
            ),
            optionalParameters = listOf("accountNameOrId", "extraordinary", "notes")
        ),
        FunctionDeclaration(
            name = "prepare_transfer",
            description = "PREPARA una transferencia interna entre dos cuentas propias distintas. Acción de alto riesgo: requiere DOBLE confirmación del usuario.",
            parameters = mapOf(
                "fromAccountNameOrId" to Schema.string("Cuenta origen (nombre o ID)."),
                "toAccountNameOrId" to Schema.string("Cuenta destino (nombre o ID)."),
                "amount" to Schema.double("Monto positivo a transferir."),
                "description" to Schema.string("Concepto de la transferencia."),
                "notes" to Schema.string("Notas opcionales.")
            ),
            optionalParameters = listOf("description", "notes")
        ),
        FunctionDeclaration(
            name = "get_financial_summary",
            description = "Devuelve el resumen financiero integral real del período actual: ingresos, gastos, flujo disponible, tasa de ahorro, liquidez, DTI, alertas de presupuesto y metas.",
            parameters = emptyMap()
        )
    )

    // -------------------------------------------------------------------------
    // READ TOOL EXECUTOR
    // -------------------------------------------------------------------------
    fun executeReadTool(
        name: String,
        args: Map<String, JsonElement>,
        snapshot: FinovaDataSnapshot,
        report: FinancialHealthReport
    ): JsonObject {
        val cur = snapshot.profile.primaryCurrency.ifBlank { "DOP" }
        return when (name) {
            "get_accounts" -> {
                val includeArchived = args.bool("includeArchived") == true
                val list = snapshot.accounts.filter { includeArchived || !it.archived }
                buildJsonObject {
                    put("primaryCurrency", cur)
                    put("count", list.size)
                    put("accounts", buildJsonArray {
                        list.forEach { a ->
                            add(buildJsonObject {
                                put("id", a.id)
                                put("name", a.name)
                                put("type", a.type)
                                put("balance", a.currentBalance)
                                put("currency", a.currency)
                                put("archived", a.archived)
                            })
                        }
                    })
                }
            }

            "get_balance" -> buildJsonObject {
                put("primaryCurrency", cur)
                put("liquidBalance", report.liquidBalance)
                put("totalNetWorth", report.totalNetWorth)
                put("totalDebt", report.totalDebt)
                put("totalSavingsGoals", report.totalSavingsGoals)
                put("availableCashflow", report.availableCashflow)
                put("note", "Datos reales calculados en la moneda principal.")
            }

            "get_transactions" -> {
                val typeFilter = args.str("type")?.uppercase()
                val categoryFilter = args.str("category")?.lowercase()
                val queryFilter = args.str("query")?.lowercase()
                val accountFilter = args.str("accountNameOrId")?.let { resolveAccount(snapshot.accounts, it)?.id }
                val monthFilter = args.str("monthKey")
                val limit = (args.lng("limit") ?: 15L).toInt().coerceIn(1, 30)

                val filtered = snapshot.transactions
                    .asSequence()
                    .filter { typeFilter == null || it.type.equals(typeFilter, ignoreCase = true) }
                    .filter { categoryFilter == null || it.category.lowercase().contains(categoryFilter) }
                    .filter {
                        queryFilter == null ||
                            it.description.lowercase().contains(queryFilter) ||
                            it.notes.orEmpty().lowercase().contains(queryFilter) ||
                            it.category.lowercase().contains(queryFilter)
                    }
                    .filter { accountFilter == null || it.accountId == accountFilter || it.toAccountId == accountFilter }
                    .filter { monthFilter == null || DateUtils.monthKey(it.dateMillis) == monthFilter }
                    .sortedByDescending { it.dateMillis }
                    .toList()

                val shown = filtered.take(limit)
                val totalAmount = filtered.sumOf {
                    CurrencyHelper.convert(it.amount, it.currency, cur)
                }
                buildJsonObject {
                    put("totalMatching", filtered.size)
                    put("totalAmountInPrimaryCurrency", totalAmount)
                    put("primaryCurrency", cur)
                    put("transactions", buildJsonArray {
                        shown.forEach { tx ->
                            val accName = snapshot.accounts.firstOrNull { it.id == tx.accountId }?.name ?: tx.accountId
                            add(buildJsonObject {
                                put("id", tx.id)
                                put("type", tx.type)
                                put("amount", tx.amount)
                                put("currency", tx.currency)
                                put("category", tx.category)
                                put("description", tx.description)
                                put("account", accName)
                                put("date", DateUtils.formatShortDate(tx.dateMillis, snapshot.profile.language))
                                if (!tx.notes.isNullOrBlank()) put("notes", tx.notes)
                            })
                        }
                    })
                }
            }

            "get_categories" -> buildJsonObject {
                put("income", buildJsonArray {
                    DefaultCategories.incomeEs.forEach { add(JsonPrimitive(it)) }
                    snapshot.customCategories.filter { it.type.equals("INCOME", true) }.forEach { add(JsonPrimitive(it.name)) }
                })
                put("expense", buildJsonArray {
                    DefaultCategories.expenseEs.forEach { add(JsonPrimitive(it)) }
                    snapshot.customCategories.filter { !it.type.equals("INCOME", true) }.forEach { add(JsonPrimitive(it.name)) }
                })
            }

            "get_budgets" -> {
                val month = args.str("monthKey") ?: DateUtils.monthKey()
                val budgets = snapshot.budgets.filter { it.monthKey == month || it.monthKey.isBlank() }
                val spentByCat = snapshot.transactions
                    .filter { it.transactionType() == TransactionType.EXPENSE && DateUtils.monthKey(it.dateMillis) == month }
                    .groupBy { it.category }
                    .mapValues { (_, list) -> list.sumOf { CurrencyHelper.convert(it.amount, it.currency, cur) } }
                val totalSpent = spentByCat.values.sum()
                buildJsonObject {
                    put("monthKey", month)
                    put("primaryCurrency", cur)
                    put("count", budgets.size)
                    put("budgets", buildJsonArray {
                        budgets.forEach { b ->
                            val limitPrimary = CurrencyHelper.convert(b.monthlyLimit, b.currency, cur)
                            val spent = if (b.category.equals(DefaultCategories.GENERAL_BUDGET, true)) totalSpent else (spentByCat[b.category] ?: 0.0)
                            val pct = if (limitPrimary > 0) (spent / limitPrimary * 100.0) else 0.0
                            add(buildJsonObject {
                                put("id", b.id)
                                put("category", b.category)
                                put("monthlyLimit", b.monthlyLimit)
                                put("currency", b.currency)
                                put("spentInPrimaryCurrency", spent)
                                put("percentUsed", pct)
                            })
                        }
                    })
                }
            }

            "get_recurring_payments" -> {
                val includeInactive = args.bool("includeInactive") == true
                val rec = snapshot.recurringPayments.filter { includeInactive || it.active }
                val subs = snapshot.subscriptions.filter {
                    includeInactive || it.subStatus() != SubscriptionStatus.CANCELLED
                }
                buildJsonObject {
                    put("recurringCount", rec.size)
                    put("recurringPayments", buildJsonArray {
                        rec.forEach { r ->
                            add(buildJsonObject {
                                put("id", r.id)
                                put("name", r.name)
                                put("category", r.category)
                                put("amount", r.amount)
                                put("currency", r.currency)
                                put("frequency", r.frequency)
                                put("status", r.status)
                                put("active", r.active)
                                put("dueDate", DateUtils.formatShortDate(r.dueDateMillis, snapshot.profile.language))
                                put("daysUntilDue", DateUtils.daysUntil(r.dueDateMillis))
                            })
                        }
                    })
                    put("subscriptionsCount", subs.size)
                    put("monthlySubscriptionEquivalent", report.monthlySubscriptionEquivalent)
                    put("subscriptions", buildJsonArray {
                        subs.forEach { sub ->
                            add(buildJsonObject {
                                put("id", sub.id)
                                put("name", sub.name)
                                put("price", sub.price)
                                put("currency", sub.currency)
                                put("frequency", sub.frequency)
                                put("status", sub.status)
                                put("nextBilling", DateUtils.formatShortDate(sub.nextBillingDateMillis, snapshot.profile.language))
                            })
                        }
                    })
                }
            }

            "get_debts" -> {
                val activeLoans = snapshot.loans.filter { it.loanStatus() == LoanStatus.ACTIVE }
                buildJsonObject {
                    put("primaryCurrency", cur)
                    put("totalDebt", report.totalDebt)
                    put("debtToIncomePercent", report.debtToIncomePercent)
                    put("avalancheMonths", report.avalancheResult.totalMonths)
                    put("avalancheInterestSaved", report.avalancheResult.interestSavedVsBaseline)
                    put("snowballMonths", report.snowballResult.totalMonths)
                    put("snowballInterestSaved", report.snowballResult.interestSavedVsBaseline)
                    put("loans", buildJsonArray {
                        activeLoans.forEach { l ->
                            add(buildJsonObject {
                                put("id", l.id)
                                put("name", l.name)
                                put("lender", l.lender)
                                put("remainingBalance", l.remainingBalance)
                                put("currency", l.currency)
                                put("annualInterestRate", l.annualInterestRate)
                                put("monthlyPayment", l.monthlyPayment)
                                put("nextPaymentDate", DateUtils.formatShortDate(l.nextPaymentDateMillis, snapshot.profile.language))
                            })
                        }
                    })
                }
            }

            "get_financial_summary" -> buildJsonObject {
                put("primaryCurrency", cur)
                put("liquidBalance", report.liquidBalance)
                put("totalNetWorth", report.totalNetWorth)
                put("totalDebt", report.totalDebt)
                put("totalSavingsGoals", report.totalSavingsGoals)
                put("periodIncome", report.periodIncome)
                put("periodExpenses", report.periodExpenses)
                put("availableCashflow", report.availableCashflow)
                put("savingsRatePercent", report.savingsRatePercent)
                put("debtToIncomePercent", report.debtToIncomePercent)
                put("committedIncomePercent", report.committedIncomePercent)
                put("liquidityRunwayMonths", report.liquidityRunwayMonths)
                put("recommendedMonthlySavings", report.recommendedMonthlySavings)
                put("upcomingPaymentsCount", report.upcomingPaymentsCount)
                put("overduePaymentsCount", report.overduePaymentsCount)
                put("monthlySubscriptions", report.monthlySubscriptionEquivalent)
                put("topExpenseCategories", buildJsonArray {
                    report.topExpenseCategories.take(6).forEach { (cat, amt) ->
                        add(buildJsonObject {
                            put("category", cat)
                            put("amount", amt)
                        })
                    }
                })
                put("goals", buildJsonArray {
                    snapshot.goals.forEach { g ->
                        add(buildJsonObject {
                            put("name", g.name)
                            put("saved", g.savedAmount)
                            put("target", g.targetAmount)
                            put("currency", g.currency)
                            put("progressPercent", g.progress * 100f)
                        })
                    }
                })
                put("budgetAlertsCount", report.budgetAlerts.size)
            }

            else -> buildJsonObject { put("error", "Herramienta desconocida: $name") }
        }
    }

    // -------------------------------------------------------------------------
    // WRITE / ACTION PREPARER (NEVER EXECUTES DIRECTLY!)
    // -------------------------------------------------------------------------
    fun prepareActionTool(
        name: String,
        args: Map<String, JsonElement>,
        snapshot: FinovaDataSnapshot
    ): Pair<JsonObject, PendingAiAction?> {
        val defaultCur = snapshot.profile.primaryCurrency.ifBlank { "DOP" }
        val lang = snapshot.profile.language
        val isEn = lang == "en"
        val activeAccounts = snapshot.accounts.filter { !it.archived }

        return when (name) {
            "create_transaction" -> {
                val type = args.str("type")?.uppercase()?.let { TransactionType.safeParse(it) }
                    ?.takeIf { it != TransactionType.TRANSFER }
                    ?: return missingError("Falta especificar el tipo (INCOME o EXPENSE).")
                val amount = args.dbl("amount")?.takeIf { it > 0.0 }
                    ?: return missingError("Falta un monto válido mayor que cero. Pide el monto al usuario.")
                val desc = args.str("description")?.takeIf { it.isNotBlank() }
                    ?: return missingError("Falta una descripción breve del movimiento. Pide la descripción al usuario.")
                val category = args.str("category") ?: if (type == TransactionType.INCOME) "Otros ingresos" else "Otros"
                val account = args.str("accountNameOrId")?.let { resolveAccount(activeAccounts, it) }
                    ?: activeAccounts.firstOrNull()
                    ?: return missingError("No existe ninguna cuenta activa en FINOVA. Sugiere al usuario crear una cuenta primero.")
                val currency = (args.str("currency") ?: account.currency.ifBlank { defaultCur }).uppercase()
                val dateMillis = parseIsoDate(args.str("dateIso")) ?: System.currentTimeMillis()
                val notes = args.str("notes")

                val tx = FinancialTransaction(
                    id = "",
                    type = type.name,
                    amount = amount,
                    currency = currency,
                    dateMillis = dateMillis,
                    accountId = account.id,
                    category = category,
                    description = desc,
                    notes = notes
                )
                val labelType = if (type == TransactionType.INCOME) {
                    if (isEn) "Income" else "Ingreso"
                } else {
                    if (isEn) "Expense" else "Gasto"
                }
                val action = PendingAiAction(
                    type = AiActionType.CREATE_TRANSACTION,
                    riskLevel = AiRiskLevel.CONFIRM_ONCE,
                    title = if (isEn) "Register $labelType" else "Registrar $labelType",
                    subtitle = desc,
                    summaryRows = listOf(
                        (if (isEn) "Amount" else "Monto") to CurrencyHelper.format(amount, currency),
                        (if (isEn) "Category" else "Categoría") to category,
                        (if (isEn) "Account" else "Cuenta") to account.name,
                        (if (isEn) "Date" else "Fecha") to DateUtils.formatShortDate(dateMillis, lang)
                    ),
                    txPayload = tx
                )
                preparedJson(name, action) to action
            }

            "update_transaction" -> {
                val target = resolveTransaction(snapshot.transactions, args.str("transactionId"), args.str("matchQuery"))
                    ?: return missingError("No se encontró el movimiento indicado. Pide al usuario que aclare cuál movimiento desea modificar.")
                val newAmount = args.dbl("newAmount") ?: target.amount
                if (newAmount <= 0.0) return missingError("El nuevo monto debe ser mayor que cero.")
                val newAccount = args.str("newAccountNameOrId")?.let { resolveAccount(activeAccounts, it) }
                val newDate = parseIsoDate(args.str("newDateIso")) ?: target.dateMillis
                val updated = target.copy(
                    amount = newAmount,
                    category = args.str("newCategory") ?: target.category,
                    description = args.str("newDescription") ?: target.description,
                    accountId = newAccount?.id ?: target.accountId,
                    dateMillis = newDate,
                    notes = args.str("newNotes") ?: target.notes
                )
                val accName = snapshot.accounts.firstOrNull { it.id == updated.accountId }?.name ?: updated.accountId
                val action = PendingAiAction(
                    type = AiActionType.UPDATE_TRANSACTION,
                    riskLevel = AiRiskLevel.CONFIRM_ONCE,
                    title = if (isEn) "Update transaction" else "Modificar movimiento",
                    subtitle = "${target.description} → ${updated.description}",
                    summaryRows = listOf(
                        (if (isEn) "Previous" else "Anterior") to CurrencyHelper.format(target.amount, target.currency),
                        (if (isEn) "New amount" else "Nuevo monto") to CurrencyHelper.format(updated.amount, updated.currency),
                        (if (isEn) "Category" else "Categoría") to updated.category,
                        (if (isEn) "Account" else "Cuenta") to accName
                    ),
                    txPayload = updated,
                    oldTxPayload = target
                )
                preparedJson(name, action) to action
            }

            "delete_transaction" -> {
                val target = resolveTransaction(snapshot.transactions, args.str("transactionId"), args.str("matchQuery"))
                    ?: return missingError("No se encontró el movimiento a eliminar. Pide más detalles al usuario.")
                val accName = snapshot.accounts.firstOrNull { it.id == target.accountId }?.name ?: target.accountId
                val action = PendingAiAction(
                    type = AiActionType.DELETE_TRANSACTION,
                    riskLevel = AiRiskLevel.CONFIRM_TWICE,
                    title = if (isEn) "Delete transaction" else "Eliminar movimiento",
                    subtitle = target.description,
                    summaryRows = listOf(
                        (if (isEn) "Amount" else "Monto") to CurrencyHelper.format(target.amount, target.currency),
                        (if (isEn) "Category" else "Categoría") to target.category,
                        (if (isEn) "Account" else "Cuenta") to accName,
                        (if (isEn) "Date" else "Fecha") to DateUtils.formatShortDate(target.dateMillis, lang)
                    ),
                    warningText = if (isEn)
                        "Sensitive action: deleting this transaction adjusts the account balance and requires double confirmation."
                    else
                        "Acción sensible: al eliminar este movimiento se revertirá su efecto en el saldo. Requiere doble confirmación.",
                    oldTxPayload = target
                )
                preparedJson(name, action) to action
            }

            "create_budget" -> {
                val category = args.str("category") ?: DefaultCategories.GENERAL_BUDGET
                val limit = args.dbl("monthlyLimit")?.takeIf { it > 0.0 }
                    ?: return missingError("Falta el límite mensual positivo del presupuesto.")
                val monthKey = args.str("monthKey") ?: DateUtils.monthKey()
                val currency = (args.str("currency") ?: defaultCur).uppercase()
                val existing = snapshot.budgets.firstOrNull {
                    it.category.equals(category, ignoreCase = true) && it.monthKey == monthKey
                }
                val budget = BudgetItem(
                    id = existing?.id.orEmpty(),
                    category = category,
                    monthlyLimit = limit,
                    monthKey = monthKey,
                    currency = currency
                )
                val action = PendingAiAction(
                    type = AiActionType.CREATE_BUDGET,
                    riskLevel = AiRiskLevel.CONFIRM_ONCE,
                    title = if (existing != null) {
                        if (isEn) "Update budget" else "Actualizar presupuesto"
                    } else {
                        if (isEn) "Create budget" else "Crear presupuesto"
                    },
                    subtitle = category,
                    summaryRows = listOf(
                        (if (isEn) "Monthly limit" else "Límite mensual") to CurrencyHelper.format(limit, currency),
                        (if (isEn) "Month" else "Mes") to DateUtils.formatMonthYear(monthKey, lang)
                    ),
                    budgetPayload = budget,
                    existingBudgetId = existing?.id
                )
                preparedJson(name, action) to action
            }

            "create_recurring_payment" -> {
                val recName = args.str("name")
                    ?: return missingError("Falta el nombre del pago recurrente.")
                val amount = args.dbl("amount")?.takeIf { it > 0.0 }
                    ?: return missingError("Falta un monto válido mayor que cero para el pago recurrente.")
                val freq = args.str("frequency")?.let { RecurrenceFrequency.safeParse(it) }
                    ?: RecurrenceFrequency.MONTHLY
                val category = args.str("category") ?: "Servicios"
                val acc = args.str("accountNameOrId")?.let { resolveAccount(activeAccounts, it) }
                    ?: activeAccounts.firstOrNull()
                val currency = (args.str("currency") ?: acc?.currency ?: defaultCur).uppercase()
                val startMillis = parseIsoDate(args.str("startDateIso")) ?: System.currentTimeMillis()
                val endMillis = parseIsoDate(args.str("endDateIso"))
                val reminderDays = (args.lng("reminderDaysBefore") ?: 3L).coerceIn(0L, 30L)
                val notes = args.str("notes")

                val recurring = RecurringPayment(
                    id = "",
                    name = recName,
                    category = category,
                    amount = amount,
                    currency = currency,
                    dueDateMillis = startMillis,
                    frequency = freq.name,
                    accountId = acc?.id.orEmpty(),
                    status = RecurringStatus.PENDING.name,
                    reminderDaysBefore = reminderDays,
                    notes = notes,
                    active = true,
                    startDateMillis = startMillis,
                    endDateMillis = endMillis
                )
                val rows = mutableListOf(
                    (if (isEn) "Amount" else "Monto estimado") to CurrencyHelper.format(amount, currency),
                    (if (isEn) "Frequency" else "Frecuencia") to (if (isEn) freq.labelEn else freq.labelEs),
                    (if (isEn) "Start / next due" else "Inicio / próximo aviso") to DateUtils.formatShortDate(startMillis, lang)
                )
                if (endMillis != null) {
                    rows += (if (isEn) "Ends" else "Finaliza") to DateUtils.formatShortDate(endMillis, lang)
                }
                val action = PendingAiAction(
                    type = AiActionType.CREATE_RECURRING,
                    riskLevel = AiRiskLevel.CONFIRM_ONCE,
                    title = if (isEn) "Create recurring reminder" else "Crear recordatorio recurrente",
                    subtitle = recName,
                    summaryRows = rows,
                    warningText = if (isEn)
                        "Reminder only: FINOVA will never execute automatic bank charges."
                    else
                        "Solo recordatorio: FINOVA nunca ejecuta cobros bancarios automáticos.",
                    recurringPayload = recurring
                )
                preparedJson(name, action) to action
            }

            "update_recurring_payment" -> {
                val targetType = args.str("targetType")?.uppercase()
                val idArg = args.str("id")
                val nameQuery = args.str("nameQuery")?.lowercase()

                if (targetType == "SUBSCRIPTION" || args.str("subscriptionStatus") != null) {
                    val sub = snapshot.subscriptions.firstOrNull {
                        (idArg != null && it.id == idArg) ||
                            (nameQuery != null && it.name.lowercase().contains(nameQuery))
                    } ?: return missingError("No se encontró la suscripción indicada.")
                    val newStatus = args.str("subscriptionStatus")?.let { SubscriptionStatus.safeParse(it) }
                        ?: if (args.bool("active") == false) SubscriptionStatus.CANCELLED else SubscriptionStatus.ACTIVE
                    val isDeactivating = newStatus != SubscriptionStatus.ACTIVE
                    val action = PendingAiAction(
                        type = AiActionType.DEACTIVATE_SUBSCRIPTION,
                        riskLevel = if (isDeactivating) AiRiskLevel.CONFIRM_TWICE else AiRiskLevel.CONFIRM_ONCE,
                        title = if (isEn) "Update subscription" else "Actualizar suscripción",
                        subtitle = sub.name,
                        summaryRows = listOf(
                            (if (isEn) "Current status" else "Estado actual") to sub.status,
                            (if (isEn) "New status" else "Nuevo estado") to newStatus.name,
                            (if (isEn) "Price" else "Precio") to CurrencyHelper.format(sub.price, sub.currency)
                        ),
                        warningText = if (isDeactivating) {
                            if (isEn) "Pausing or cancelling a subscription requires double confirmation."
                            else "Pausar o cancelar una suscripción requiere doble confirmación."
                        } else null,
                        subscriptionId = sub.id,
                        subscriptionNewStatus = newStatus
                    )
                    preparedJson(name, action) to action
                } else {
                    val rec = snapshot.recurringPayments.firstOrNull {
                        (idArg != null && it.id == idArg) ||
                            (nameQuery != null && it.name.lowercase().contains(nameQuery))
                    } ?: return missingError("No se encontró el pago recurrente indicado.")
                    val newActive = args.bool("active") ?: rec.active
                    val newFreq = args.str("newFrequency")?.let { RecurrenceFrequency.safeParse(it) } ?: rec.freq()
                    val updated = rec.copy(
                        amount = args.dbl("newAmount")?.takeIf { it > 0.0 } ?: rec.amount,
                        frequency = newFreq.name,
                        dueDateMillis = parseIsoDate(args.str("nextDueDateIso")) ?: rec.dueDateMillis,
                        endDateMillis = parseIsoDate(args.str("endDateIso")) ?: rec.endDateMillis,
                        active = newActive
                    )
                    val isDeactivating = rec.active && !newActive
                    val action = PendingAiAction(
                        type = AiActionType.UPDATE_RECURRING,
                        riskLevel = if (isDeactivating) AiRiskLevel.CONFIRM_TWICE else AiRiskLevel.CONFIRM_ONCE,
                        title = if (isDeactivating) {
                            if (isEn) "Deactivate recurring bill" else "Desactivar pago recurrente"
                        } else {
                            if (isEn) "Update recurring bill" else "Actualizar pago recurrente"
                        },
                        subtitle = updated.name,
                        summaryRows = listOf(
                            (if (isEn) "Amount" else "Monto") to CurrencyHelper.format(updated.amount, updated.currency),
                            (if (isEn) "Frequency" else "Frecuencia") to (if (isEn) newFreq.labelEn else newFreq.labelEs),
                            (if (isEn) "Active" else "Activo") to if (updated.active) (if (isEn) "Yes" else "Sí") else "No"
                        ),
                        warningText = if (isDeactivating) {
                            if (isEn) "Deactivating a recurring reminder requires double confirmation."
                            else "Desactivar un recordatorio recurrente requiere doble confirmación."
                        } else null,
                        recurringPayload = updated
                    )
                    preparedJson(name, action) to action
                }
            }

            "register_debt_payment" -> {
                val loanRef = args.str("loanNameOrId")
                    ?: return missingError("Falta indicar a qué préstamo se aplicará el pago.")
                val loan = snapshot.loans.firstOrNull {
                    it.loanStatus() == LoanStatus.ACTIVE &&
                        (it.id == loanRef || it.name.lowercase().contains(loanRef.lowercase()))
                } ?: return missingError("No se encontró un préstamo activo que coincida con '$loanRef'.")
                val amount = args.dbl("amount")?.takeIf { it > 0.0 }
                    ?: return missingError("Falta un monto válido mayor que cero para el pago del préstamo.")
                val account = args.str("accountNameOrId")?.let { resolveAccount(activeAccounts, it) }
                    ?: loan.accountId?.let { id -> activeAccounts.firstOrNull { it.id == id } }
                    ?: activeAccounts.firstOrNull()
                    ?: return missingError("No hay cuentas activas para descontar este pago.")
                val extraordinary = args.bool("extraordinary") == true
                val action = PendingAiAction(
                    type = AiActionType.REGISTER_DEBT_PAYMENT,
                    riskLevel = AiRiskLevel.CONFIRM_ONCE,
                    title = if (extraordinary) {
                        if (isEn) "Extraordinary principal payment" else "Abono extraordinario al capital"
                    } else {
                        if (isEn) "Register debt payment" else "Registrar pago de préstamo"
                    },
                    subtitle = loan.name,
                    summaryRows = listOf(
                        (if (isEn) "Amount" else "Monto") to CurrencyHelper.format(amount, loan.currency),
                        (if (isEn) "From account" else "Desde cuenta") to account.name,
                        (if (isEn) "Current balance" else "Saldo actual") to CurrencyHelper.format(loan.remainingBalance, loan.currency)
                    ),
                    loanPayload = loan,
                    loanAccountPayload = account,
                    loanPaymentAmount = amount,
                    loanExtraordinary = extraordinary,
                    loanNotes = args.str("notes")
                )
                preparedJson(name, action) to action
            }

            "prepare_transfer" -> {
                val fromRef = args.str("fromAccountNameOrId")
                    ?: return missingError("Falta la cuenta origen.")
                val toRef = args.str("toAccountNameOrId")
                    ?: return missingError("Falta la cuenta destino.")
                val fromAcc = resolveAccount(activeAccounts, fromRef)
                    ?: return missingError("No se encontró la cuenta origen '$fromRef'.")
                val toAcc = resolveAccount(activeAccounts, toRef)
                    ?: return missingError("No se encontró la cuenta destino '$toRef'.")
                if (fromAcc.id == toAcc.id) {
                    return missingError("La cuenta origen y la cuenta destino deben ser distintas.")
                }
                val amount = args.dbl("amount")?.takeIf { it > 0.0 }
                    ?: return missingError("Falta un monto positivo válido para la transferencia.")
                val desc = args.str("description") ?: "Transferencia ${fromAcc.name} → ${toAcc.name}"
                val tx = FinancialTransaction(
                    id = "",
                    type = TransactionType.TRANSFER.name,
                    amount = amount,
                    currency = fromAcc.currency.ifBlank { defaultCur },
                    dateMillis = System.currentTimeMillis(),
                    accountId = fromAcc.id,
                    toAccountId = toAcc.id,
                    category = "Transferencia",
                    description = desc,
                    notes = args.str("notes")
                )
                val action = PendingAiAction(
                    type = AiActionType.INTERNAL_TRANSFER,
                    riskLevel = AiRiskLevel.CONFIRM_TWICE,
                    title = if (isEn) "Internal transfer" else "Transferencia interna",
                    subtitle = "${fromAcc.name} → ${toAcc.name}",
                    summaryRows = listOf(
                        (if (isEn) "Amount" else "Monto") to CurrencyHelper.format(amount, tx.currency),
                        (if (isEn) "From" else "Origen") to fromAcc.name,
                        (if (isEn) "To" else "Destino") to toAcc.name
                    ),
                    warningText = if (isEn)
                        "High-risk operation: moving funds between accounts requires double confirmation."
                    else
                        "Operación sensible: mover fondos entre tus cuentas requiere doble confirmación.",
                    txPayload = tx
                )
                preparedJson(name, action) to action
            }

            else -> missingError("Acción no soportada: $name")
        }
    }

    private fun resolveAccount(accounts: List<FinancialAccount>, ref: String): FinancialAccount? {
        val clean = ref.trim().lowercase()
        return accounts.firstOrNull { it.id.equals(ref.trim(), ignoreCase = true) }
            ?: accounts.firstOrNull { it.name.lowercase() == clean }
            ?: accounts.firstOrNull { it.name.lowercase().contains(clean) }
    }

    private fun resolveTransaction(
        txs: List<FinancialTransaction>,
        id: String?,
        query: String?
    ): FinancialTransaction? {
        if (!id.isNullOrBlank()) {
            txs.firstOrNull { it.id == id }?.let { return it }
        }
        if (!query.isNullOrBlank()) {
            val q = query.lowercase()
            return txs
                .sortedByDescending { it.dateMillis }
                .firstOrNull {
                    it.description.lowercase().contains(q) ||
                        it.category.lowercase().contains(q) ||
                        it.notes.orEmpty().lowercase().contains(q)
                }
        }
        return txs.maxByOrNull { it.dateMillis }
    }

    private fun parseIsoDate(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(raw.trim())?.time
        }.getOrNull()
    }

    private fun missingError(message: String): Pair<JsonObject, PendingAiAction?> = buildJsonObject {
        put("status", "needs_clarification")
        put("error", message)
    } to null

    private fun preparedJson(toolName: String, action: PendingAiAction): JsonObject = buildJsonObject {
        put("status", "prepared_pending_confirmation")
        put("tool", toolName)
        put("actionId", action.id)
        put("riskLevel", action.riskLevel.name)
        put("title", action.title)
        put("instruction", "NO afirmes que ya se guardó. Explica claramente el resumen al usuario y pídele que pulse Confirmar (o Confirmar dos veces si es CONFIRM_TWICE) en la tarjeta interactiva.")
    }

    private fun Map<String, JsonElement>.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" }

    private fun Map<String, JsonElement>.dbl(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull ?: str(key)?.replace(",", "")?.toDoubleOrNull()

    private fun Map<String, JsonElement>.lng(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull ?: dbl(key)?.toLong()

    private fun Map<String, JsonElement>.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull ?: str(key)?.lowercase()?.let {
            when (it) {
                "true", "1", "yes", "si", "sí" -> true
                "false", "0", "no" -> false
                else -> null
            }
        }
}
