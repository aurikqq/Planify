package com.aurikqq.planify

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ExampleUnitTest {
    @Test
    fun generationTracksOnlyInsertedLinesAndPreservesCheckedAndSkippedActivities() {
        val existing = "  --* Школа\n-- Работа"
        val activities = listOf("школа", "РАБОТА", "Парк", "парк", "Концерт").mapIndexed { i, title ->
            ActivityDefinition("$i", title, emptyList(), emptyList(), "2026-01-01")
        }
        val origins = mutableMapOf<String, String>()
        val (text, ids) = addActivityLines(existing, "--", activities, setOf("4")) { id, line ->
            origins[id] = line
        }
        assertEquals("$existing\n-- Парк", text)
        assertEquals(mapOf("2" to "-- Парк"), origins)
        assertEquals(activities.map { it.id }.toSet(), ids)
        assertEquals(text to ids, addActivityLines(text, "--", activities, ids))
    }

    @Test
    fun fingerprintsRemainCompatibleAndUnchangedRecordsSkipLocalHashing() {
        val records = (0 until 1000).associate { it.toString() to "Пример $it 😀" }
        val baseline = records.mapValues { storageFingerprint(it.value) }
        for (value in listOf("", "Пример 😀", "a".repeat(8192))) {
            val original = java.security.MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
                .joinToString("") { "%02x".format(it) }
            assertEquals(original, storageFingerprint(value))
        }
        var calls = 0
        assertEquals(records, mergeCloudSnapshot(records, records.toMap(), baseline, emptySet()) {
            calls++
            storageFingerprint(it)
        })
        assertEquals(0, calls)
    }

    @Test
    fun changedKeysSurviveCoalescedEventsAndHistoryRetainsDuplicates() {
        val keys = ChangedKeys()
        keys.mark("a")
        keys.mark("b")
        keys.mark("a")
        val first = keys.take()
        keys.mark("c")
        assertEquals(setOf("a", "b"), first)
        assertEquals(setOf("c"), keys.take())
        val history = indexHistory(mapOf("01_12_2026" to "earlier", "02_12_2026#abc" to "copy",
            "02_12_2026" to "main", "unknown" to "legacy"), java.time.format.DateTimeFormatter.ofPattern("dd_MM_uuuu"))
        assertEquals(4, history.rows.size)
        assertEquals("legacy", history.rows.last().first)
        assertEquals("main", history.byDate[LocalDate.of(2026, 12, 2)]?.first)
        val edited = history.withEdits(mapOf("02_12_2026" to "edited", "02_12_2026#abc" to "second"))
        assertEquals("edited", edited.byDate[LocalDate.of(2026, 12, 2)]?.first)
        assertEquals(history.rows.map { it.second }, edited.rows.map { it.second })
        assertEquals("second", edited.rows.single { it.second.endsWith("#abc") }.first)
        assertSame(edited, edited.withEdits(emptyMap()))
    }

    @Test
    fun compactBetaVersionsHaveNumericPrecedence() {
        assertTrue(isNewVersionAvailable("0.5.0", "v1.0.0-beta1"))
        assertTrue(isNewVersionAvailable("1.0.0-beta9", "1.0.0-beta10"))
        assertFalse(isNewVersionAvailable("1.0.0-beta10", "1.0.0-beta9"))
        assertFalse(isNewVersionAvailable("1.0.0-beta1", "1.0.0-beta.1+build"))
        assertTrue(isNewVersionAvailable("1.0.0-beta10", "1.0.0-rc1"))
        assertTrue(isNewVersionAvailable("1.0.0-beta10", "1.0.0"))
        assertFalse(isNewVersionAvailable("1.0.0", "1.0.0-beta99"))
    }

    @Test
    fun togglingAPlanOnlyChangesItsLeadingMarker() {
        val line = "  -- Text mentions --*"
        assertEquals("  --* Text mentions --*", togglePlanLine(line, "--"))
        assertEquals(line, togglePlanLine(togglePlanLine(line, "--"), "--"))
        assertEquals("Mention -- here", togglePlanLine("Mention -- here", "--"))
        assertEquals("Unmarked", togglePlanLine("Unmarked", ""))
    }

    @Test
    fun cloudChangesApplyWhenLocalCopyIsUnchanged() {
        val baseline = mapOf("edit" to "old", "delete" to "gone", "conflict" to "old", "pendingDelete" to "old")
        val local = mapOf("edit" to "old", "delete" to "gone", "conflict" to "my edit", "localOnly" to "draft")
        val remote = mapOf("edit" to "remote edit", "conflict" to "their edit", "pendingDelete" to "old",
            "new" to "new remotely")
        val merged = mergeCloudSnapshot(local, remote, baseline, setOf("pendingDelete")) { it }
        assertEquals(mapOf("edit" to "remote edit", "conflict" to "my edit",
            "localOnly" to "draft", "new" to "new remotely"), merged)
    }

    @Test
    fun onlyUnambiguousTrackedActivityOccurrencesAreRewritten() {
        assertEquals("--* New\n-- Different", changeTrackedActivityLine("--* Old\n-- Different", "-- Old", "-- New", "--", false))
        assertNull(changeTrackedActivityLine("--* Old", "-- Old", "-- New", "--", true))
        assertNull(changeTrackedActivityLine("-- Old\n-- Old", "-- Old", "-- New", "--", false))
        assertNull(changeTrackedActivityLine("-- Old with details", "-- Old", "-- New", "--", false))
        assertEquals("-- Other", changeTrackedActivityLine("-- Old\n-- Other", "-- Old", "-- New", "--", true))
    }

    @Test
    fun allActivityPresetsCountAsScheduledAndInvalidStartDatesAreIgnored() {
        val activity = ActivityDefinition("id", "Run", emptyList(), emptyList(), "2026-11-01")
        assertFalse(activity.hasSchedule)
        listOf(activity.copy(workdays = true), activity.copy(weekends = true),
            activity.copy(evenDays = true), activity.copy(oddDays = true)).forEach { assertTrue(it.hasSchedule) }
        assertFalse(activityOccursOn(activity.copy(workdays = true, startDate = "corrupt"), LocalDate.of(2026, 11, 27)))
    }

    @Test
    fun versionsAreComparedFromMostSignificantPart() {
        assertFalse(isNewVersionAvailable("2.1.0", "1.9.9"))
        assertTrue(isNewVersionAvailable("1.0", "1.0.1"))
        assertFalse(isNewVersionAvailable("1.0.0", "v1.0.0-beta"))
        assertTrue(isNewVersionAvailable("1.0.0-beta", "v1.0.0"))
        assertFalse(isNewVersionAvailable("1.0.0", "invalid"))
    }

    @Test
    fun historyUpdatesTheExistingDateAndRemovesDuplicates() {
        val history = listOf("old" to "today", "other" to "yesterday", "duplicate" to "today")
        assertEquals(listOf("new" to "today", "other" to "yesterday"), upsertHistory(history, "today", "new"))
    }

    @Test
    fun activityScheduleHonoursStartDateAndMonthDays() {
        val activity = ActivityDefinition("id", "Read", listOf(1), listOf(1), "2026-11-28")
        assertFalse(activityOccursOn(activity, LocalDate.parse("2026-11-23")))
        assertTrue(activityOccursOn(activity, LocalDate.parse("2026-11-30")))
        assertTrue(activityOccursOn(activity, LocalDate.parse("2026-12-01")))
        assertFalse(activityOccursOn(activity, LocalDate.parse("2026-12-02")))
    }

    @Test
    fun activityPresetsStayIndependent() {
        val activity = ActivityDefinition("id", "Read", emptyList(), listOf(30), "2026-11-01",
            weekends = true, oddDays = true)
        assertTrue(activityOccursOn(activity, LocalDate.of(2026, 11, 29)))
        assertTrue(activityOccursOn(activity.copy(oddDays = false), LocalDate.of(2026, 11, 29)))
        assertFalse(activityOccursOn(activity.copy(oddDays = false), LocalDate.of(2026, 11, 27)))
        assertTrue(activityOccursOn(activity.copy(oddDays = false), LocalDate.of(2026, 11, 30)))
    }

    @Test
    fun inlineActivityCompletionPreservesTypedSpaces() {
        assertEquals("book", activityCompletion("Earlier\n-- Read ", "--", "Read book"))
        assertEquals("ad book", activityCompletion("-- Re", "--", "Read book"))
        assertEquals("", activityCompletion("-- Read ", "--", "Reading"))
    }

    @Test
    fun modifiedOrDuplicateGeneratedItemsArePreserved() {
        assertEquals("-- Run\n-- Other", reconcileGeneratedPlans("-- Walk\n-- Other", "-- Walk", "-- Run"))
        assertNull(reconcileGeneratedPlans("--* Walk", "-- Walk", null))
        assertNull(reconcileGeneratedPlans("-- Walk\n-- Walk", "-- Walk", null))
    }

    @Test
    fun activitySuggestionReplacesOnlyTextBeforeCursor() {
        assertEquals("-- Read\n-- Other", replaceActivityInputAtCursor("-- Re\n-- Other", 5, "--", "Read"))
        assertEquals("-- Read later", replaceActivityInputAtCursor("-- Re later", 5, "--", "Read"))
    }

    @Test
    fun summaryShowsHistoryForPastAndCurrentPlansForToday() {
        val today = LocalDate.of(2026, 11, 28)
        assertEquals(today.minusDays(1), summaryDate(today, SUMMARY_TODAY_INDEX - 1))
        assertEquals("archived", summaryPlans(today.minusDays(1), today, "stored", "archived"))
        assertEquals("current", summaryPlans(today, today, "current", "archived"))
    }
    @Test
    fun bottomNavigationDirectionFollowsTabOrder() {
        assertEquals(-1, bottomNavigationDirection(SETTINGS_SCREEN, SUMMARY_SCREEN))
        assertEquals(-1, bottomNavigationDirection(SUMMARY_SCREEN, ACTIVITIES_SCREEN))
        assertEquals(1, bottomNavigationDirection(ACTIVITIES_SCREEN, SETTINGS_SCREEN))
        assertEquals(0, bottomNavigationDirection(MAIN_SCREEN, MAIN_SCREEN))
    }

    @Test
    fun summaryCurveSlowsDownAndOvershootsBeforeSettling() {
        for (frameNanos in listOf(8_333_333L, 16_666_667L, 33_333_333L)) {
            for (direction in listOf(1f, -1f)) {
                val motion = SummaryCurveSpring(maxLag = 120f)
                val frameSeconds = frameNanos / 1_000_000_000f
                var lag = 0f
                for (elapsed in 0L until 800_000_000L step frameNanos) {
                    val speed = 220f + 1280f * (1f - elapsed / 800_000_000f)
                    lag = motion.advance(frameNanos, direction * speed * frameSeconds)
                }

                val lagAtRelease = lag * direction
                val lagAfterRelease = motion.advance(frameNanos, 0f) * direction
                assertTrue(lagAfterRelease in 0f..<lagAtRelease)
                var overshoot = 0f
                repeat((1_200_000_000L / frameNanos).toInt()) {
                    overshoot = minOf(overshoot, motion.advance(frameNanos, 0f) * direction)
                }
                assertTrue(overshoot < -0.5f)
                assertTrue(motion.isAtRest)
            }
        }
    }

    @Test
    fun summaryCurveRespondsToSinglePixelScrolls() {
        val motion = SummaryCurveSpring(maxLag = 120f)
        val frameNanos = 8_333_333L
        repeat(30) {
            motion.advance(frameNanos, 1f)
        }
        assertTrue(motion.advance(frameNanos, 0f) > 0.5f)
    }

    @Test
    fun summaryCurveHasStraightEdgesAndMovesWithLag() {
        assertEquals(0f, summaryCurveOffset(24f, 100f, 0f, 20f), 0.001f)
        assertEquals(20f, summaryCurveOffset(50f, 100f, 0f, 20f), 0.001f)
        assertEquals(0f, summaryCurveOffset(76f, 100f, 0f, 20f), 0.001f)
        assertTrue(summaryCurveOffset(60f, 100f, 10f, 20f) > summaryCurveOffset(60f, 100f, 0f, 20f))
        assertEquals(0f, summaryCurveOffset(10f, 100f, -10f, 20f), 0.001f)
        assertEquals(20f, summaryCurveOffset(60f, 100f, 10f, 20f), 0.001f)
    }

}
