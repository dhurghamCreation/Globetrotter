package com.globetrotter.app.expense

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.globetrotter.app.db.GlobetrotterDatabase
import com.globetrotter.app.model.Expense
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class ExpenseRepository(private val db: GlobetrotterDatabase) {

    fun observeExpenses(): Flow<List<Expense>> =
        db.globetrotterQueries.selectAllExpenses()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows ->
                rows.map {
                    Expense(
                        id = it.id,
                        label = it.label,
                        amount = it.amount,
                        currencyCode = it.currencyCode,
                        paidBy = it.paidBy,
                        createdAtEpochMillis = it.createdAtEpochMillis,
                    )
                }
            }

    suspend fun addExpense(expense: Expense) = withContext(Dispatchers.Default) {
        db.globetrotterQueries.insertExpense(
            expense.id,
            expense.label,
            expense.amount,
            expense.currencyCode,
            expense.paidBy,
            expense.createdAtEpochMillis,
        )
    }

    suspend fun removeExpense(id: String) = withContext(Dispatchers.Default) {
        db.globetrotterQueries.deleteExpense(id)
    }
}
