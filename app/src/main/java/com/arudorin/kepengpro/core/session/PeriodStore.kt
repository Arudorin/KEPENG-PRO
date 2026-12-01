package com.arudorin.kepengpro.core.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.YearMonth

/**
 * Shared period navigation state.
 *
 * Every feature ViewModel derives its own `currentPeriod` by combining
 * [currentPeriodMonth] with the start-day preference, so pressing prev/next in
 * the report screen moves every other screen to the same period.
 */
object PeriodStore {
    private val _currentPeriodMonth = MutableStateFlow(YearMonth.now())
    val currentPeriodMonth = _currentPeriodMonth.asStateFlow()

    fun previousPeriod() { _currentPeriodMonth.value = _currentPeriodMonth.value.minusMonths(1) }
    fun nextPeriod() { _currentPeriodMonth.value = _currentPeriodMonth.value.plusMonths(1) }

    /** Test-only: set an explicit month. */
    fun setMonthForTest(month: YearMonth) { _currentPeriodMonth.value = month }
}