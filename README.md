# Planify

Planify is an Android app for daily plans, activities, and notes, focusing on simplicity. Instead of a big task manager, it asks a single question every day — **what are your
plans for today?** — then reminds you about them until you're done. Write everything on one page and Planify won't let you forget any detail of the day.

- **Kept it simple.** Open Planify and write what you want in single taps.
- **Skip the retyping.** Plan your regular routine ahead and use an autocompletion.
- **See what’s left.** Get reminders that show only unfinished tasks.
- **Plan everywhere.** Sign in if you want to sync across other Android devices.

Planify is built all around the idea of being as simple and quick as possible. Just open it and see your day stuff immediately, as well as edit anything in it. Other days, notes etc. are just a tap or a swipe away.

[**Download APK**](https://github.com/aurikqq/Planify/releases) · Android 8.0+

## Features

### Daily planning

Start a line with `--` to turn it into a task. Leave the prefix off for a comment.

```text
-- Pick up the birthday cake
Bakery on Oak Street, open until 6 pm
-- Wrap the gift
```

Tap either task to mark it done. The bakery details stay visible as plain text. To plan ahead, open the days panel and add a future date.

### Recurring activities

Choose weekdays for activities you want added automatically, like swimming every Tuesday and Thursday. Leave the days blank to get a suggestion as you type without adding anything to your schedule.

### Reminders

Set how often Planify reminds you about unfinished tasks. You can set up or turn off daily reminders and end-of-day notifications separately.

### History and summary

Browse plans by date in **Summary**. Open **History** to look back at past days and see which tasks you completed.

### Notes

Keep ideas, reading lists, and other things you want to remember without assigning them to a date.

### Cloud sync

Sign in with Google to sync your plans, recurring activities, history, and notes across devices. If you already have plans on your device, you can compare them with your account data before deciding what to keep.

### Personalization

Change the task prefix in **Settings**, or switch between light and dark themes. Swipe between screens on your phone. On tablets, the days panel sits alongside your plans.

## Interface

Planify is built with Material 3 design system and some Material 3 Expressive UI elements. Everything is made to be smooth and polished and everything has animations. Also there is a big screen UI layout for tablets.

## Installation

1. Download the APK from [GitHub Releases](https://github.com/aurikqq/Planify/releases).
2. Open the file on a device running Android 8.0 or later and follow the installation prompts.

You can download updates directly in Planify.

## Privacy and data

Planify saves your records locally. You can use the app offline without a Google account. When you sign in, Planify uses Google's Cloud Firestore to sync your plans, activities, history, and notes.

- **When signing in**, you can keep your local data, use your account data, or merge the two.
- **When signing out**, you can keep a local copy of your account data, restore your previous offline records, or start fresh on this device. Your account data stays in the cloud.

The app also includes Firebase Analytics. There's nothing personal it collects - [what exactly is collected?](https://support.google.com/analytics/answer/9234069)

## Building from source

<details>
<summary>Android setup and debug build</summary>

Planify uses Kotlin, Jetpack Compose, Material 3, Firebase Authentication, Cloud Firestore, and Android Credential Manager.

1. Install JDK 21 and Android SDK Platform 37.
2. Register `com.aurikqq.planify` in your Firebase project and save its configuration file as `app/google-services.json`.
3. From the project root, run the Gradle wrapper.

```sh
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

</details>

## License

Planify is licensed under the [GNU General Public License, version 3 (GPLv3)](https://www.gnu.org/licenses/gpl-3.0.html).
