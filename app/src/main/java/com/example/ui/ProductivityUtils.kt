package com.example.ui

import com.example.data.local.JournalEntryEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TaskEntity
import com.example.data.model.ProjectProgressInfo
import com.example.data.model.ProjectStatus
import com.example.data.model.TaskStatus
import com.example.i18n.AppLanguageHolder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    private fun isoFormatter() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun displayFormatter(locale: Locale) = SimpleDateFormat("EEE, MMM d, yyyy", locale)
    private fun shortDayFormatter(locale: Locale) = SimpleDateFormat("EEE", locale)
    private fun monthYearFormatter(locale: Locale) = SimpleDateFormat("MMMM yyyy", locale)
    private fun timeFormatter(locale: Locale) = SimpleDateFormat("h:mm a", locale)
    private fun dateTimeFormatter(locale: Locale) = SimpleDateFormat("MMM d, h:mm a", locale)

    fun todayIso(): String = isoFormatter().format(Date())

    fun formatIso(millis: Long): String = isoFormatter().format(Date(millis))

    fun parseIsoToMillis(iso: String): Long? {
        return try {
            isoFormatter().parse(iso)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun formatDisplayDate(
        millis: Long = System.currentTimeMillis(),
        locale: Locale = AppLanguageHolder.current.locale
    ): String = displayFormatter(locale).format(Date(millis))

    fun formatShortDate(
        iso: String,
        locale: Locale = AppLanguageHolder.current.locale
    ): String {
        val millis = parseIsoToMillis(iso) ?: return iso
        return SimpleDateFormat("MMM d", locale).format(Date(millis))
    }

    fun formatDateTime(
        millis: Long,
        locale: Locale = AppLanguageHolder.current.locale
    ): String = dateTimeFormatter(locale).format(Date(millis))

    fun formatTimeOnly(
        millis: Long,
        locale: Locale = AppLanguageHolder.current.locale
    ): String = timeFormatter(locale).format(Date(millis))

    fun formatMonthYear(
        year: Int,
        monthZeroBased: Int,
        locale: Locale = AppLanguageHolder.current.locale
    ): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return monthYearFormatter(locale).format(cal.time)
    }

    fun formatMonthName(
        year: Int,
        monthZeroBased: Int,
        locale: Locale = AppLanguageHolder.current.locale
    ): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM", locale).format(cal.time)
    }

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun daysInMonthGrid(year: Int, monthZeroBased: Int): List<String?> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0..6
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val result = mutableListOf<String?>()
        repeat(firstDayOfWeek) { result.add(null) }
        for (day in 1..maxDays) {
            cal.set(Calendar.DAY_OF_MONTH, day)
            result.add(isoFormatter().format(cal.time))
        }
        while (result.size % 7 != 0) result.add(null)
        return result
    }

    fun last7DaysIso(locale: Locale = AppLanguageHolder.current.locale): List<Pair<String, String>> {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        val list = mutableListOf<Pair<String, String>>()
        repeat(7) {
            val iso = isoFormatter().format(cal.time)
            val label = shortDayFormatter(locale).format(cal.time)
            list.add(iso to label)
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return list
    }

    fun formatShortDayFromIso(
        iso: String,
        locale: Locale = AppLanguageHolder.current.locale
    ): String {
        val millis = parseIsoToMillis(iso) ?: return iso
        return shortDayFormatter(locale).format(Date(millis))
    }

    fun monthPrefix(year: Int, monthZeroBased: Int): String {
        val monthOneBased = monthZeroBased + 1
        return String.format(Locale.US, "%04d-%02d", year, monthOneBased)
    }

    fun greetingForHour(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    fun combineDateAndTime(isoDate: String, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance()
        val parsed = parseIsoToMillis(isoDate)
        if (parsed != null) cal.timeInMillis = parsed
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}

data class DailyReportStats(
    val dateIso: String,
    val totalTasks: Int,
    val completedTasks: Int,
    val pendingTasks: Int,
    val completionPercent: Int,
    val activeProjectsWorkedCount: Int,
    val journalHours: Double
)

data class DayBreakdownPoint(
    val dateIso: String,
    val label: String,
    val completedCount: Int,
    val totalCount: Int,
    val journalHours: Double
)

data class WeeklyReportStats(
    val totalTasks: Int,
    val completedTasks: Int,
    val pendingTasks: Int,
    val completionPercent: Int,
    val dailyBreakdown: List<DayBreakdownPoint>,
    val totalJournalHours: Double,
    val completedMilestonesCount: Int,
    val totalMilestonesCount: Int
)

data class MonthlyReportStats(
    val monthLabel: String,
    val totalTasks: Int,
    val completedTasks: Int,
    val completionPercent: Int,
    val bestDayLabel: String,
    val bestDayCompletedCount: Int,
    val activeProjectsCount: Int,
    val avgProjectProgressPercent: Int,
    val totalJournalHours: Double,
    val journalEntriesCount: Int,
    val year: Int = 2026,
    val monthZeroBased: Int = 11
)

object ReportCalculator {
    fun computeDailyReport(
        dateIso: String,
        tasks: List<TaskEntity>,
        journals: List<JournalEntryEntity>
    ): DailyReportStats {
        val dayTasks = tasks.filter { it.dueDate == dateIso }
        val completed = dayTasks.count { it.status == TaskStatus.COMPLETED.name }
        val pending = dayTasks.size - completed
        val pct = if (dayTasks.isEmpty()) 0 else ((completed * 100f) / dayTasks.size).toInt()
        val dayJournals = journals.filter { it.activityDate == dateIso }
        return DailyReportStats(
            dateIso = dateIso,
            totalTasks = dayTasks.size,
            completedTasks = completed,
            pendingTasks = pending,
            completionPercent = pct,
            activeProjectsWorkedCount = dayJournals.map { it.projectId }.distinct().size,
            journalHours = dayJournals.sumOf { it.hoursSpent }
        )
    }

    fun computeWeeklyReport(
        tasks: List<TaskEntity>,
        journals: List<JournalEntryEntity>,
        progressMap: Map<String, ProjectProgressInfo>
    ): WeeklyReportStats {
        val days = DateUtils.last7DaysIso()
        val dayIsos = days.map { it.first }.toSet()
        val weekTasks = tasks.filter { it.dueDate in dayIsos }
        val completed = weekTasks.count { it.status == TaskStatus.COMPLETED.name }
        val total = weekTasks.size
        val pct = if (total == 0) 0 else ((completed * 100f) / total).toInt()

        val breakdown = days.map { (iso, label) ->
            val dt = weekTasks.filter { it.dueDate == iso }
            val dj = journals.filter { it.activityDate == iso }
            DayBreakdownPoint(
                dateIso = iso,
                label = label,
                completedCount = dt.count { it.status == TaskStatus.COMPLETED.name },
                totalCount = dt.size,
                journalHours = dj.sumOf { it.hoursSpent }
            )
        }
        val totalHours = journals.filter { it.activityDate in dayIsos }.sumOf { it.hoursSpent }
        val completedMilestones = progressMap.values.sumOf { it.completedMilestones }
        val totalMilestones = progressMap.values.sumOf { it.totalMilestones }

        return WeeklyReportStats(
            totalTasks = total,
            completedTasks = completed,
            pendingTasks = total - completed,
            completionPercent = pct,
            dailyBreakdown = breakdown,
            totalJournalHours = totalHours,
            completedMilestonesCount = completedMilestones,
            totalMilestonesCount = totalMilestones
        )
    }

    fun computeMonthlyReport(
        year: Int,
        monthZeroBased: Int,
        tasks: List<TaskEntity>,
        projects: List<ProjectEntity>,
        progressMap: Map<String, ProjectProgressInfo>,
        journals: List<JournalEntryEntity>
    ): MonthlyReportStats {
        val prefix = DateUtils.monthPrefix(year, monthZeroBased)
        val monthTasks = tasks.filter { it.dueDate.startsWith(prefix) }
        val completed = monthTasks.count { it.status == TaskStatus.COMPLETED.name }
        val total = monthTasks.size
        val pct = if (total == 0) 0 else ((completed * 100f) / total).toInt()

        val bestDayEntry = monthTasks
            .filter { it.status == TaskStatus.COMPLETED.name }
            .groupBy { it.dueDate }
            .maxByOrNull { it.value.size }

        val activeProjects = projects.filter { it.status == ProjectStatus.ACTIVE.name }
        val avgProgress = if (activeProjects.isEmpty()) 0 else {
            activeProjects.map { progressMap[it.id]?.progressPercent ?: 0 }.average().toInt()
        }

        val monthJournals = journals.filter { it.activityDate.startsWith(prefix) }

        return MonthlyReportStats(
            monthLabel = DateUtils.formatMonthYear(year, monthZeroBased),
            totalTasks = total,
            completedTasks = completed,
            completionPercent = pct,
            bestDayLabel = bestDayEntry?.key?.let { DateUtils.formatShortDate(it) } ?: "No completions yet",
            bestDayCompletedCount = bestDayEntry?.value?.size ?: 0,
            activeProjectsCount = activeProjects.size,
            avgProjectProgressPercent = avgProgress,
            totalJournalHours = monthJournals.sumOf { it.hoursSpent },
            journalEntriesCount = monthJournals.size,
            year = year,
            monthZeroBased = monthZeroBased
        )
    }
}
