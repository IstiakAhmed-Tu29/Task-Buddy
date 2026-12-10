package com.example

import com.example.data.local.JournalEntryEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TaskEntity
import com.example.data.model.FirestoreAppVersionConfig
import com.example.data.model.ProjectProgressInfo
import com.example.data.model.ProjectStatus
import com.example.data.model.TaskNoteCodec
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.ThemeMode
import com.example.data.model.sanitizeFirestoreId
import com.example.data.update.AppUpdateManager
import com.example.i18n.AppLanguage
import com.example.ui.DateUtils
import com.example.ui.ReportCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductivityTests {

    @Test
    fun `project progress calculation handles zero and partial milestones`() {
        val zero = ProjectProgressInfo("p1", totalMilestones = 0, completedMilestones = 0)
        assertEquals(0, zero.progressPercent)

        val partial = ProjectProgressInfo("p1", totalMilestones = 4, completedMilestones = 3)
        assertEquals(75, partial.progressPercent)

        val full = ProjectProgressInfo("p1", totalMilestones = 3, completedMilestones = 3)
        assertEquals(100, full.progressPercent)
    }

    @Test
    fun `daily weekly and monthly reports compute accurate statistics`() {
        val today = DateUtils.todayIso()
        val tasks = listOf(
            TaskEntity("t1", "u1", "A", "", today, priority = TaskPriority.HIGH.name, status = TaskStatus.COMPLETED.name),
            TaskEntity("t2", "u1", "B", "", today, priority = TaskPriority.NORMAL.name, status = TaskStatus.PENDING.name),
            TaskEntity("t3", "u1", "C", "", today, priority = TaskPriority.LOW.name, status = TaskStatus.COMPLETED.name)
        )
        val journals = listOf(
            JournalEntryEntity("j1", "u1", "p1", today, "Worked on DB", hoursSpent = 2.5),
            JournalEntryEntity("j2", "u1", "p2", today, "Worked on UI", hoursSpent = 1.5)
        )
        val projects = listOf(
            ProjectEntity("p1", "u1", "App", "", today, today, status = ProjectStatus.ACTIVE.name)
        )
        val progress = mapOf("p1" to ProjectProgressInfo("p1", 4, 2))

        val daily = ReportCalculator.computeDailyReport(today, tasks, journals)
        assertEquals(3, daily.totalTasks)
        assertEquals(2, daily.completedTasks)
        assertEquals(1, daily.pendingTasks)
        assertEquals(66, daily.completionPercent)
        assertEquals(2, daily.activeProjectsWorkedCount)
        assertEquals(4.0, daily.journalHours, 0.01)

        val weekly = ReportCalculator.computeWeeklyReport(tasks, journals, progress)
        assertEquals(3, weekly.totalTasks)
        assertEquals(2, weekly.completedTasks)
        assertEquals(4.0, weekly.totalJournalHours, 0.01)
        assertEquals(2, weekly.completedMilestonesCount)

        val (ymYear, ymMonth) = DateUtils.currentYearMonth()
        val monthly = ReportCalculator.computeMonthlyReport(ymYear, ymMonth, tasks, projects, progress, journals)
        assertEquals(3, monthly.totalTasks)
        assertEquals(2, monthly.completedTasks)
        assertEquals(50, monthly.avgProjectProgressPercent)
        assertEquals(4.0, monthly.totalJournalHours, 0.01)
    }

    @Test
    fun `calendar grid aligns weeks and enum fallbacks stay crash-safe`() {
        val grid = DateUtils.daysInMonthGrid(2026, 11) // Dec 2026
        assertTrue(grid.size % 7 == 0)
        assertTrue(grid.contains("2026-12-03"))
        assertTrue(grid.contains("2026-12-31"))

        assertEquals(TaskPriority.NORMAL, TaskPriority.fromRaw("UNKNOWN_VALUE"))
        assertEquals(TaskStatus.PENDING, TaskStatus.fromRaw(null))
        assertEquals(ProjectStatus.ACTIVE, ProjectStatus.fromRaw("LEGACY"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromRaw("INVALID"))

        val cleanId = sanitizeFirestoreId("bad/id with spaces!@#")
        assertTrue(cleanId.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
    }

    @Test
    fun `task note codec safely combines and splits task descriptions and optional notes`() {
        val combined = TaskNoteCodec.combine("Prepare slides", "Checked charts with team")
        val (desc, note) = TaskNoteCodec.split(combined)
        assertEquals("Prepare slides", desc)
        assertEquals("Checked charts with team", note)

        val noteOnly = TaskNoteCodec.combine("", "Only note")
        val (emptyDesc, extractedNote) = TaskNoteCodec.split(noteOnly)
        assertEquals("", emptyDesc)
        assertEquals("Only note", extractedNote)

        val clearedNote = TaskNoteCodec.combine("Prepare slides", "   ")
        val (descAfterClear, emptyNote) = TaskNoteCodec.split(clearedNote)
        assertEquals("Prepare slides", descAfterClear)
        assertEquals("", emptyNote)
    }

    @Test
    fun `app update manager detects newer version codes and semver strings safely`() {
        val sameConfig = FirestoreAppVersionConfig(latestVersionCode = 1L, latestVersionName = "1.0")
        assertNull(AppUpdateManager.evaluateUpdate(sameConfig, currentVersionCode = 1, currentVersionName = "1.0"))

        val newerByCode = FirestoreAppVersionConfig(
            latestVersionCode = 2L,
            latestVersionName = "1.1.0",
            releaseNotes = "Added task update note popup"
        )
        val detected = AppUpdateManager.evaluateUpdate(newerByCode, currentVersionCode = 1, currentVersionName = "1.0")
        assertNotNull(detected)
        assertEquals("1.1.0", detected?.latestVersionName)
        assertEquals("Added task update note popup", detected?.releaseNotes)

        val newerByNameOnly = FirestoreAppVersionConfig(latestVersionCode = 1L, latestVersionName = "1.2.0")
        assertNotNull(AppUpdateManager.evaluateUpdate(newerByNameOnly, currentVersionCode = 1, currentVersionName = "1.1.5"))

        assertTrue(AppUpdateManager.compareVersionNames("1.10.0", "1.2.9") > 0)
        assertEquals(0, AppUpdateManager.compareVersionNames("v1.0", "1.0.0"))
        assertNull(AppUpdateManager.evaluateUpdate(null, currentVersionCode = 1, currentVersionName = "1.0"))
    }

    @Test
    fun `app language mapping and localized enum resource ids are valid`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.BANGLA, AppLanguage.fromCode("bn"))
        assertEquals(AppLanguage.BANGLA, AppLanguage.fromCode("BN"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("unknown"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(null))

        TaskPriority.entries.forEach { assertTrue(it.labelRes != 0) }
        TaskStatus.entries.forEach { assertTrue(it.labelRes != 0) }
        ProjectStatus.entries.forEach { assertTrue(it.labelRes != 0) }
        ThemeMode.entries.forEach { assertTrue(it.labelRes != 0) }
    }
}
