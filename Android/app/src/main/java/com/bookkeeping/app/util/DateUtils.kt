package com.bookkeeping.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    private val apiFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val displayFormat = SimpleDateFormat("yyyy年MM月dd日", Locale.getDefault())
    private val shortFormat = SimpleDateFormat("MM月dd日", Locale.getDefault())
    private val monthFormat = SimpleDateFormat("yyyy年MM月", Locale.getDefault())

    fun toApiDate(date: Date): String = apiFormat.format(date)
    fun toDisplayDate(dateStr: String): String = try { displayFormat.format(apiFormat.parse(dateStr) ?: Date()) } catch (e: Exception) { dateStr }
    fun toShortDate(dateStr: String): String = try { shortFormat.format(apiFormat.parse(dateStr) ?: Date()) } catch (e: Exception) { dateStr }
    fun toMonthLabel(dateStr: String): String = try { monthFormat.format(apiFormat.parse(dateStr) ?: Date()) } catch (e: Exception) { dateStr }
    fun today(): String = apiFormat.format(Date())

    fun startOfMonth(): String { val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }; return apiFormat.format(cal.time) }
    fun endOfMonth(): String { val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) }; return apiFormat.format(cal.time) }
    fun startOfWeek(): String { val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, firstDayOfWeek) }; return apiFormat.format(cal.time) }
    fun endOfWeek(): String { val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, firstDayOfWeek); add(Calendar.DAY_OF_WEEK, 6) }; return apiFormat.format(cal.time) }
    fun startOfYear(): String { val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_YEAR, 1) }; return apiFormat.format(cal.time) }
    fun endOfYear(): String { val cal = Calendar.getInstance().apply { set(Calendar.MONTH, 11); set(Calendar.DAY_OF_MONTH, 31) }; return apiFormat.format(cal.time) }
    fun parse(dateStr: String): Date? = try { apiFormat.parse(dateStr) } catch (e: Exception) { null }
}
