package com.example.core

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

@Immutable
data class FinovaStrings(
    val isEnglish: Boolean = false
) {
    fun t(es: String, en: String): String = if (isEnglish) en else es

    val navDashboard get() = t("Inicio", "Home")
    val navTransactions get() = t("Movimientos", "Activity")
    val navAccounts get() = t("Cuentas", "Accounts")
    val navStats get() = t("Estadísticas", "Stats")
    val navProfile get() = t("Perfil", "Profile")

    val netWorth get() = t("Patrimonio Neto", "Net Worth")
    val availableCash get() = t("Disponible", "Available")
    val income get() = t("Ingresos", "Income")
    val expenses get() = t("Gastos", "Expenses")
    val debts get() = t("Deudas", "Debts")
    val savings get() = t("Ahorros", "Savings")
    val transfers get() = t("Transferencia", "Transfer")

    val upcomingPayments get() = t("Próximos pagos", "Upcoming bills")
    val activeSubscriptions get() = t("Suscripciones activas", "Active subscriptions")
    val incomeVsExpenses get() = t("Ingresos vs Gastos", "Income vs Expenses")
    val expensesByCategory get() = t("Gastos por categoría", "Spending by category")
    val balanceEvolution get() = t("Evolución del patrimonio", "Net worth trend")
    val savingsEvolution get() = t("Evolución del ahorro", "Savings trend")
    val debtAllocation get() = t("Ingreso destinado a deudas", "Income to debt")

    val quickIncome get() = t("Ingreso", "Income")
    val quickExpense get() = t("Gasto", "Expense")
    val quickTransfer get() = t("Transferir", "Transfer")
    val quickPayDebt get() = t("Pagar deuda", "Pay debt")

    val signInGoogle get() = t("Continuar con Google", "Continue with Google")
    val continueWithoutAccount get() = t("Continuar sin cuenta", "Continue without account")
    val authTagline get() = t("Control total de tu dinero, deudas e inteligencia financiera en tiempo real.", "Total control of your money, debt payoff, and intelligent insights in real time.")
    val save get() = t("Guardar", "Save")
    val cancel get() = t("Cancelar", "Cancel")
    val delete get() = t("Eliminar", "Delete")
    val edit get() = t("Editar", "Edit")
    val archive get() = t("Archivar", "Archive")
    val close get() = t("Cerrar", "Close")
    val add get() = t("Agregar", "Add")
    val search get() = t("Buscar", "Search")
    val all get() = t("Todos", "All")
    val emptyTitle get() = t("Aún no tienes registros", "No records yet")
    val loadDemo get() = t("Cargar datos de ejemplo (DOP)", "Load sample data (DOP)")
}

val LocalFinovaStrings = staticCompositionLocalOf { FinovaStrings(isEnglish = false) }
