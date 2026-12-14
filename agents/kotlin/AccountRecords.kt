package com.aurikqq.planify

import com.aurikqq.planify.viewmodels.Note

internal enum class SignInRecords { ACCOUNT_ONLY, GUEST_ONLY, MERGE_ACCOUNT_FIRST, MERGE_GUEST_FIRST }
internal enum class SignOutRecords { COPY_ACCOUNT, RESTORE_GUEST, CLEAR_GUEST }

internal data class AccountRecords(
    val plans: Map<String, String> = emptyMap(),
    val notes: Map<String, Note> = emptyMap(),
    val history: Map<String, String> = emptyMap(),
    val activities: Map<String, ActivityDefinition> = emptyMap(),
    val prefix: String = "--",
    val drafts: Map<String, Any> = emptyMap(),
    val generatedActivities: Map<String, Any> = emptyMap()
) {
    fun withPrefix(target: String): AccountRecords {
        if (prefix == target || prefix.isEmpty()) return copy(prefix = target)
        fun rewrite(text: String): String = text.lineSequence().joinToString("\n") { line ->
            val start = line.trimStart()
            if (start.startsWith(prefix)) line.take(line.length - start.length) + target + start.removePrefix(prefix)
            else line
        }
        return copy(
            plans = plans.mapValues { rewrite(it.value) },
            notes = notes.mapValues { it.value.copy(text = rewrite(it.value.text)) },
            history = history.mapValues { rewrite(it.value) },
            drafts = drafts.mapValues { (key, value) ->
                if (value is String && key != KEY_TEMP_NOTE_TITLE) rewrite(value) else value
            },
            generatedActivities = generatedActivities.mapValues { (key, value) ->
                if (value is String && key.startsWith("activity_origin_")) rewrite(value) else value
            },
            prefix = target
        )
    }
}

internal fun chooseSignInRecords(
    guest: AccountRecords,
    account: AccountRecords,
    choice: SignInRecords
): AccountRecords = when (choice) {
    SignInRecords.ACCOUNT_ONLY -> account
    SignInRecords.GUEST_ONLY -> guest.withPrefix(account.prefix)
    SignInRecords.MERGE_ACCOUNT_FIRST -> mergeAccountRecords(guest.withPrefix(account.prefix), account)
    SignInRecords.MERGE_GUEST_FIRST -> mergeAccountRecords(account, guest.withPrefix(account.prefix))
}

internal fun chooseSignOutRecords(
    guest: AccountRecords,
    account: AccountRecords,
    choice: SignOutRecords
): AccountRecords = when (choice) {
    SignOutRecords.COPY_ACCOUNT -> account
    SignOutRecords.RESTORE_GUEST -> guest
    SignOutRecords.CLEAR_GUEST -> AccountRecords(prefix = guest.prefix)
}

private fun mergeAccountRecords(secondary: AccountRecords, preferred: AccountRecords): AccountRecords {
    // A selected day with no plans should never erase plans from the other set.
    val plans = secondary.plans + preferred.plans.filter { (date, text) ->
        text.isNotBlank() || secondary.plans[date].isNullOrBlank()
    }
    val draftKeys = setOf(KEY_TEMP_NOTE_TITLE, KEY_TEMP_NOTE_TEXT)
    val secondaryDrafts = if (preferred.drafts.keys.any { it in draftKeys }) {
        secondary.drafts - draftKeys
    } else secondary.drafts
    val preferredPlanDraftDays = preferred.drafts.keys.mapNotNull(::planDraftDay).toSet()
    val drafts = secondaryDrafts.filterKeys { planDraftDay(it) !in preferredPlanDraftDays } + preferred.drafts

    // A merged plan can retain the tracking information only for the side supplying its text.
    val secondaryTracking = secondary.generatedActivities.filterKeys { key ->
        val day = key.takeLast(10)
        day !in preferred.plans || plans[day] != preferred.plans[day]
    }
    val preferredTracking = preferred.generatedActivities.filterKeys { key ->
        val day = key.takeLast(10)
        day !in preferred.plans || plans[day] == preferred.plans[day]
    }
    return preferred.copy(
        plans = plans,
        notes = secondary.notes + preferred.notes,
        history = secondary.history + preferred.history,
        activities = secondary.activities + preferred.activities,
        drafts = drafts,
        generatedActivities = secondaryTracking + preferredTracking
    )
}

private fun planDraftDay(key: String): String? = when {
    key == KEY_TEMP_PLANS -> ""
    key.startsWith("${KEY_TEMP_PLANS}_") -> key.removePrefix("${KEY_TEMP_PLANS}_").removePrefix("editing_")
    else -> null
}

internal data class AccountSignInReview(
    val email: String,
    val guest: AccountRecords,
    val account: AccountRecords,
    val cachedAccount: AccountRecords,
    val remote: AccountRecords
)

internal class AccountReviewChanged : IllegalStateException()
