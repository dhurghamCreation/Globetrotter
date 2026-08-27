package com.globetrotter.app.di

import com.globetrotter.app.alert.AlertRepository
import com.globetrotter.app.alert.AlertsViewModel
import com.globetrotter.app.alert.LocalAlarmScheduler
import com.globetrotter.app.currency.CurrencyApi
import com.globetrotter.app.currency.CurrencyRepository
import com.globetrotter.app.currency.CurrencyViewModel
import com.globetrotter.app.currency.createHttpClient
import com.globetrotter.app.db.DatabaseDriverFactory
import com.globetrotter.app.db.createDatabase
import com.globetrotter.app.expense.ExpenseRepository
import com.globetrotter.app.expense.ExpenseSplitter
import com.globetrotter.app.expense.ExpenseViewModel
import com.globetrotter.app.meeting.MeetingPlannerViewModel
import com.globetrotter.app.timezone.TimeZoneRepository
import com.globetrotter.app.timezone.TimeZoneViewModel

/**
 * Hand-rolled composition root. Deliberately avoids a DI framework (Koin/Hilt) to keep
 * the sample easy to read end-to-end — swap this for Koin's `koinApplication {}` once
 * the app grows past a handful of screens.
 */
class AppContainer(driverFactory: DatabaseDriverFactory) {
    private val database = createDatabase(driverFactory)
    private val httpClient = createHttpClient()

    private val timeZoneRepository = TimeZoneRepository(database)
    private val currencyApi = CurrencyApi(httpClient)
    private val currencyRepository = CurrencyRepository(currencyApi, database)
    private val expenseRepository = ExpenseRepository(database)
    private val expenseSplitter = ExpenseSplitter(currencyRepository)
    private val alertRepository = AlertRepository(database)
    private val alarmScheduler = LocalAlarmScheduler()

    fun timeZoneViewModel() = TimeZoneViewModel(timeZoneRepository)
    fun alertsViewModel() = AlertsViewModel(alertRepository, timeZoneRepository, alarmScheduler)
    fun currencyViewModel() = CurrencyViewModel(currencyRepository)
    fun expenseViewModel() = ExpenseViewModel(expenseRepository, expenseSplitter)
    fun meetingPlannerViewModel() = MeetingPlannerViewModel()
}
