package com.aurikqq.planify

val mainScreenTabs = arrayOf(PLANS_SCREEN, NOTES_SCREEN)

const val PREFERENCES_NAME = "com.aurikqq.planify.AppPreferences"
const val KEY_PLANS = "user_plans"
const val KEY_DAILY_PLANS_HISTORY = "daily_plans_history"
const val KEY_NOTES_LIST = "notes_list"
const val KEY_DAILY_PLANS_LIST = "daily_plans_list"

const val KEY_IS_UPDATE_CHANGELOG_SHOWN = "is_update_changelog_shown"

const val KEY_TEMP_PLANS = "temp_plans"
const val KEY_TEMP_NOTE_TITLE = "temp_note_title"
const val KEY_TEMP_NOTE_TEXT = "temp_note_text"

const val KEY_HAVE_PLANS = "does_user_have_plans"
const val KEY_IS_FIRST_LAUNCH = "is_first_launch"

const val MAIN_SCREEN = "main"
const val PLANS_SCREEN = "plans"
const val NOTES_SCREEN = "notes"
const val HISTORY_SCREEN = "history"
const val SETTINGS_SCREEN = "settings"
const val ACTIVITIES_SCREEN = "activities"
const val SUMMARY_SCREEN = "summary"

fun bottomNavigationDirection(from: String?, to: String?): Int {
    val screens = listOf(MAIN_SCREEN, ACTIVITIES_SCREEN, SUMMARY_SCREEN, SETTINGS_SCREEN)
    val start = screens.indexOf(from)
    val end = screens.indexOf(to)
    if (start < 0 || end < 0) return 1
    return end.compareTo(start)
}

const val PLANS_NOTIFICATIONS_ENABLED = "plans_notifications_enabled"
const val RESET_NOTIFICATIONS_ENABLED = "notes_notifications_enabled"
const val MAX_PLANS_NOTIFICATION_HOURS = 12f
const val PLANS_NOTIFICATIONS_COOLDOWN = "plans_notifications_cooldown"
const val IS_DARK_THEME_ON = "is_dark_theme_on"
const val USER_EMAIL = "user_email"
//const val TEXT_WIDGET_TEXT = "text_widget_text"
//const val TEXT_WIDGET_TITLE = "text_widget_title"
//const val TEXT_WIDGET_DATA = "text_widget_data"
const val PLANS_PREFIX = "plans_prefix"
const val IS_PREFIX_HINT_SHOWN = "is_prefix_hint_shown"
const val NOTES_BUTTON_PLACEMENT_AT_END = "notes_button_placement_at_end"
val CHANGELOG = """
- Исправлено… много чего в синхронизации. Данные разных аккаунтов сохраняются, изменения без интернета не теряются, а если что-то поменялось сразу на двух устройствах, можно выбрать, какую версию оставить.
- Теперь можно переключаться между днями посреди редактирования планов, и, если редактирование не закончено, останется черновик.
- Планифай теперь запускается быстрее, вылечился от разных лагов при добавлении и изменении занятий, на экране сводки, мелькания темы при открытии.
- Автообновление теперь ловит бета-версии (типа 1.0.0-beta1) и проверяет АПК перед установкой.
""".trimIndent()
