# Bills Tracker

An Android app that catches spends the moment your bank, credit card, UPI or wallet SMS arrives,
and lets you file them with one tap.

## What it does
- **Instant pop-up on spend SMS.** Reads Indian bank / card / UPI / wallet alerts (HDFC, SBI, ICICI, Axis,
  Kotak and ~35 more), works out the amount, where it was paid and from which account or card
  (e.g. "HDFC Bank ••1234", credit card vs debit card vs UPI vs wallet).
- **No-effort entry.** The notification has *Add note* (type right in the notification),
  *Save as <suggested category>* and *Not a spend*. Tapping it opens a bottom sheet over
  whatever app you're in. Categories are guessed from the shop name and learned from your past choices.
- **Similar spends together.** Categorise one spend and the others waiting for review from the same shop,
  app or person get the same category. You can switch this off per spend, or undo it.
- **Categories you control.** Rename, restyle or remove any category, or add your own, with an icon from a grouped set of emoji or cropped from any picture on the phone.
- **Own account transfers** are not counted as spent or received. When the messages for both sides share a
  reference number they are filed by themselves; otherwise pick the *Own account transfer* category.
  Repayments credited to a loan account are not counted as income.
- **Manual entry** with the + button, or long-press the app icon → *Add expense*.
- **Insights:** donut chart by category, tap a category to see its spends, day-by-day bars,
  totals per account/card, change vs last month, monthly budget.
- **Locked** with a 4-digit PIN plus fingerprint/face. Auto-lock delay is configurable.
- **End-of-day reminder** around 9 PM, only when some spends still need a category. Change the time or turn it off in Settings.
- **Themes:** light/dark/auto, five colour palettes, or match your wallpaper (Android 12+).
- **Import** the last 30 days of bank SMS, **export** everything to CSV and **restore** it from that file.
- Everything stays on the phone. No internet permission.

## Build and install (Android Studio)
1. Clone this repo (or in Android Studio: **File → New → Project from Version Control**), then open the project folder.
   Let Gradle sync finish (first time downloads dependencies, a few minutes).
2. On your phone: **Settings → About phone →** tap **Build number** 7 times, then
   **Settings → System → Developer options →** turn on **USB debugging** (or *Wireless debugging*).
3. Connect the phone, pick it in the device dropdown at the top, press **Run ▶**.
4. Open the app, set your PIN, and tap **Allow** for SMS and notifications.

**Android 13+ "Restricted setting":** apps installed outside the Play Store may have the SMS
permission greyed out. If so: **Settings → Apps → Bills Tracker → ⋮ (top right) → Allow restricted settings**,
then allow SMS again.

To make a standalone APK to share/install: **Build → Generate App Bundles or APKs → Generate APKs**
(debug APK lands in `app/build/outputs/apk/debug/`).

## Get the APK from GitHub
Every push to `main` and every pull request builds a debug APK on GitHub Actions.
Open the repo's **Actions** tab, pick the latest **Build APK** run, and download
**bills-tracker-debug** under *Artifacts* (it's a zip containing `app-debug.apk`).

Builds are signed with the key in the repository secret `SIGNING_KEYSTORE` (a base64 PKCS12 file), so each
APK installs over the last one. Keep a copy of that key: without it, installed apps can't be updated.

## Project layout
- `sms/SmsParser.kt` – the SMS reader (unit tests in `app/src/test`, run with `./gradlew test`)
- `sms/SmsReceiver.kt` – listens for new SMS and posts the spend notification
- `notify/` – notification and its quick actions
- `ui/QuickEntryActivity.kt` – the pop-up bottom sheet
- `ui/screens/` – Home, Insights, Settings, PIN lock, onboarding, expense editor
- `data/` – Room database
