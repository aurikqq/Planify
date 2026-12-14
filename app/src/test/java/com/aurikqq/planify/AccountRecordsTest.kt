package com.aurikqq.planify

import com.aurikqq.planify.viewmodels.Note
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class AccountRecordsTest {
    private val date = "14_12_2026"
    private val oldNote = Note("guest-note", "Guest", "--* Keep the guest note", true, 1)
    private val oldActivity = ActivityDefinition("walk", "Walk", listOf(1), emptyList(), "2026-12-01")
    private val guest = AccountRecords(
        plans = mapOf(date to "--* Guest plan", "15_12_2026" to ""),
        notes = mapOf(oldNote.id to oldNote),
        history = mapOf("13_12_2026" to "-- Guest history"),
        activities = mapOf(oldActivity.id to oldActivity),
        drafts = mapOf(KEY_TEMP_NOTE_TITLE to "Guest draft", KEY_TEMP_NOTE_TEXT to "--* Draft body"),
        generatedActivities = mapOf("activity_origin_walk_$date" to "-- Walk")
    )

    @Test
    fun mergeIntoEmptyAccountKeepsEveryGuestRecord() {
        for (choice in listOf(SignInRecords.MERGE_ACCOUNT_FIRST, SignInRecords.MERGE_GUEST_FIRST)) {
            assertEquals(guest, chooseSignInRecords(guest, AccountRecords(), choice))
        }
    }

    @Test
    fun mergePriorityAppliesToMatchingDatesAndRecordIds() {
        val remoteNote = oldNote.copy(text = "-- Account version")
        val remoteActivity = oldActivity.copy(title = "Cloud walk")
        val remote = AccountRecords(
            plans = mapOf(date to "-- Account plan", "16_12_2026" to "Account only"),
            notes = mapOf(oldNote.id to remoteNote),
            history = mapOf("13_12_2026" to "Account history", "12_12_2026" to "Older history"),
            activities = mapOf(oldActivity.id to remoteActivity)
        )
        val accountFirst = chooseSignInRecords(guest, remote, SignInRecords.MERGE_ACCOUNT_FIRST)
        val guestFirst = chooseSignInRecords(guest, remote, SignInRecords.MERGE_GUEST_FIRST)
        assertEquals(remote.plans.getValue(date), accountFirst.plans[date])
        assertEquals(guest.plans.getValue(date), guestFirst.plans[date])
        assertEquals("Account only", guestFirst.plans["16_12_2026"])
        assertEquals("", accountFirst.plans["15_12_2026"])
        assertEquals(remoteNote, accountFirst.notes[oldNote.id])
        assertEquals(oldNote, guestFirst.notes[oldNote.id])
        assertEquals(remoteActivity, accountFirst.activities[oldActivity.id])
        assertEquals(oldActivity, guestFirst.activities[oldActivity.id])
        assertEquals("Account history", accountFirst.history["13_12_2026"])
        assertEquals("-- Guest history", guestFirst.history["13_12_2026"])
        assertEquals("Older history", guestFirst.history["12_12_2026"])
    }

    @Test
    fun emptySelectedDayCannotErasePlansWhenMerging() {
        val account = AccountRecords(plans = mapOf("15_12_2026" to "An existing plan"))
        val result = chooseSignInRecords(guest, account, SignInRecords.MERGE_GUEST_FIRST)
        assertEquals("An existing plan", result.plans["15_12_2026"])
    }

    @Test
    fun replacingUsesTheSelectedSetAndKeepsChecklistCompletion() {
        val account = AccountRecords(plans = mapOf(date to "++ Account plan"), prefix = "++")
        assertEquals(account, chooseSignInRecords(guest, account, SignInRecords.ACCOUNT_ONLY))
        val replaced = chooseSignInRecords(guest, account, SignInRecords.GUEST_ONLY)
        assertEquals("++", replaced.prefix)
        assertEquals("++* Guest plan", replaced.plans[date])
        assertEquals("++* Keep the guest note", replaced.notes[oldNote.id]?.text)
        assertEquals("++ Guest history", replaced.history["13_12_2026"])
        assertEquals("++* Draft body", replaced.drafts[KEY_TEMP_NOTE_TEXT])
        assertEquals("++ Walk", replaced.generatedActivities["activity_origin_walk_$date"])
        assertEquals(oldNote.text, guest.notes[oldNote.id]?.text)
    }

    @Test
    fun mergeKeepsBothPiecesOfThePreferredNoteDraftTogether() {
        val account = AccountRecords(drafts = mapOf(KEY_TEMP_NOTE_TITLE to "Account title"))
        val result = chooseSignInRecords(guest, account, SignInRecords.MERGE_ACCOUNT_FIRST)
        assertEquals(mapOf(KEY_TEMP_NOTE_TITLE to "Account title"), result.drafts)
    }

    @Test
    fun signOutChoicesKeepAccountAndOriginalGuestIndependent() {
        val account = AccountRecords(notes = mapOf("new" to oldNote.copy(id = "new", title = "Account")))
        val snapshot = chooseSignInRecords(guest, account, SignInRecords.MERGE_ACCOUNT_FIRST)
        assertEquals(snapshot, chooseSignOutRecords(guest, snapshot, SignOutRecords.COPY_ACCOUNT))
        assertEquals(guest, chooseSignOutRecords(guest, snapshot, SignOutRecords.RESTORE_GUEST))
        assertEquals(AccountRecords(), chooseSignOutRecords(guest, snapshot, SignOutRecords.CLEAR_GUEST))
        assertEquals(setOf("new", oldNote.id), snapshot.notes.keys)
    }

    @Test
    fun newYearEffectsAreSeasonalAndSpanTheYearBoundary() {
        assertFalse(isHolidaySeason(LocalDate.of(2026, 11, 30)))
        assertTrue(isHolidaySeason(LocalDate.of(2026, 12, 1)))
        assertTrue(isHolidaySeason(LocalDate.of(2026, 12, 31)))
        assertTrue(isHolidaySeason(LocalDate.of(2027, 1, 1)))
        assertTrue(isHolidaySeason(LocalDate.of(2027, 1, 14)))
        assertFalse(isHolidaySeason(LocalDate.of(2027, 1, 15)))
    }
}
