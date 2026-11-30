# Adhan / alarm fixes (audit round 1)

Static fixes only: NOT compiled (no Kotlin toolchain here). Build in Android Studio and send any error.

| # | File | Change |
|---|------|--------|
| 1 | logic/AlertHandler.kt, logic/AlertReceiver.kt | One failing alert no longer stops the others; `reschedule` always runs (`finally`); receiver thread catches exceptions, so a crash can no longer break the alarm chain. Notice list / vibration / notification each fail on their own. |
| 2 | logic/SettingsRepository.kt, logic/AlertHandler.kt, IslamicSangiApp.kt | New `alarmState` + `readStrict()`: an unreadable DataStore is retried (5 s in app, +60 s alarm in receiver) instead of becoming "Adhan off" and cancelling the alarm. |
| 3 | logic/AlertScheduler.kt, AndroidManifest.xml | `setAlarmClock()` instead of exact/inexact alarms: exact in Doze, no "Alarms & reminders" permission, FGS start allowed. `SCHEDULE_EXACT_ALARM` removed. `canExact()` is always true (warning card never shows). Side effect: Android lists the next prayer as the "next alarm". |
| 4 | logic/AdhanService.kt, logic/AlertHandler.kt | If the service cannot start foreground or play, it replaces the silent notification with an audible one (title/body travel in the Intent). |
| 5 | ui/screens/AdhanScreen.kt | "Test alert" now uses `AdhanService.start` (same path and alarm volume as a real adhan). |
| 6 | logic/AdhanFiles.kt | `Files.move(REPLACE_EXISTING)` replaces delete-then-rename (a failed move keeps the old file); empty catch now logs. |
| 7 | logic/AdhanViewModel.kt | Date / sunrise on the Adhan page refresh after midnight (day ticker). |
| 8 | logic/AdhanSoundViewModel.kt | Comment matched to the code (falls back to the built-in adhan). |

Not changed (on purpose): `runBlocking` in ViewModel init (DataStore is already warmed by the Application collector; rewriting 9 ViewModels without a compiler is riskier than the gain), `adhan_fajr` lookup (no file exists), hard-coded Bengali strings, audio-focus listener.

---

# Adhan fixes (audit round 2)

Static fixes only: still NOT compiled. Build in Android Studio and send any error.

| # | File | Change |
|---|------|--------|
| 1 | logic/PrayerTimes.kt (`calc`), logic/AlertPlanner.kt | "Tomorrow" / "yesterday" are calendar days (`plusDays`), no longer `now ± 24 h` (wrong date on a DST change day when no fixed time zone is saved). |
| 2 | logic/PrayerTimes.kt (`compute`) | Fajr/Isha that do not exist at high latitude use the angle-based rule (share of the night from sunrise/sunset) instead of values borrowed from 48.5 degrees. The 48.5 degree borrowing stays only for sunrise / sunset / dhuhr / asr (polar day/night). |
| 3 | logic/PrayerTimes.kt (`compute`) | Same change: Egyptian method (19.5 deg) no longer ends with a `null` Fajr, so the Fajr alert is never dropped. |
| 4 | logic/AlertFired.kt, logic/AlertHandler.kt | `unmark()`: if delivering an alert throws, its mark is taken back so a later pass (inside the 3 min window) can still play it. |
| 5 | logic/AdhanPlayer.kt, logic/AdhanService.kt | If the sound fails after `play()` returned true (async prepare error and chime failed too) the service now posts the audible notification. |
| 6 | logic/AdhanService.kt | Audio focus listener yields (stops, service ends) on focus loss (call, other alarm). |
| 7 | res/raw/keep.xml (new) | `tools:keep="@raw/adhan_*"`: `getIdentifier("adhan_fajr")` survives resource shrinking. |
| 8 | logic/AdhanService.kt | Alarm volume 0 -> audible notification as well. DND "Total silence" is NOT handled (Android gives no reliable check). |
| 9 | logic/AlertHandler.kt | Settings read in the receiver has an 8 s timeout, then the 60 s retry (ANR guard inside `goAsync()`). |
| 11 | AndroidManifest.xml, logic/AlertReceiver.kt | Dead `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` action and branch removed. |

Also: the fallback notification in `AdhanService.fallbackAlert` is posted 1.5 s late, so it is always the last write over the handler's silent one (same id).

Not changed: #10 (two permission requests are for different features, the Adhan page already shows a warning card when
notifications are off), #11 `canExact()` / `exactSettingsIntent` (used by AdhanScreen, UI change), #12 `AdhanPlayer` -> `QuranAudio`
dependency, #13 pre-unlock boot limit, #14 one-pass solar position (same as PrayTimes).

---

# Cleanup round 3 (audit steps 2-3, static only, NOT compiled)

| # | File | Change |
|---|------|--------|
| 1 | logic/QiblaViewModel.kt | `relative!!` removed (`relative ?: 0.0`). |
| 2 | ui/screens/AudioScreen.kt | 16 comment-only `catch` blocks now also `Log.w("QuranAudio", ...)`. Behavior unchanged. |
| 3 | logic/VoiceSearch.kt | `catch Throwable` -> `catch Exception` (no longer swallows `Error`). |
| 4 | ui/screens/AdhanScreen.kt, logic/AlertScheduler.kt, res/values/strings.xml | Dead exact-alarm code removed: `canExact()`, `exactSettingsIntent()`, the warning card branch, 2 strings. |
| 5 | ui/theme/Color.kt | 3 Palette tokens re-valued to the theme shade they differ from by <= 2/255 (Green22, Green93, Green28; 10 uses). Dark/Light theme tokens were NOT merged: DarkInk / DarkSurface / DarkTint etc. are near each other but mean different things. |

---

# Adhan page fixes (audit round 3)

Static fixes only: still NOT compiled. Build in Android Studio and send any error.

| # | File | Change |
|---|------|--------|
| 1 | ui/screens/AdhanScreen.kt | Notifications permanently off: the "Notifications are off" card is now tappable and opens the app's notification settings (fallback: app details). After the system dialog is denied for good (no rationale), "Enable Adhan" and "Test alert" open the same settings page. `WarnCard.onClick` is used now. |
| 2 | logic/AdhanService.kt | If the foreground start is refused, the service first tries one more `startForeground` before `stopSelf()`, so Android does not kill the app for a missing `startForeground`. The type is `FOREGROUND_SERVICE_TYPE_MANIFEST` (API 29+); type 0 can be rejected on Android 14+. If the first refusal was a background-start restriction, the retry is refused too and is only logged. |
| 3 | AdhanPlayer, AdhanScreen, AdhanSoundScreen, AdhanFiles, AdhanViewModel, AdhanSoundViewModel | Comments: wrong `playing` description corrected (the in-app adhan also shows the Stop card), "Step 7" removed, all HTML-prototype references removed. No code change. |
| 4 | logic/AlertHandler, AlertPlanner, AlertFired, Notifications | Remaining HTML-prototype comments removed (comments only). |

---

# Tasbeeh page fixes (audit round 1)

Static fixes only: still NOT compiled. Build in Android Studio and send any error.

| # | File | Change |
|---|------|--------|
| 1 | logic/TasbeehViewModel.kt, ui/screens/TasbeehScreen.kt, ui/AppNav.kt | The page no longer shows yesterday's count after midnight / after coming back: a clock (every minute) feeds `state`, and `onShow()` now runs on every ON_RESUME (new `TasbeehActions.onShow`, replaces the `LaunchedEffect` in AppNav). |
| 2 | ui/screens/TasbeehScreen.kt | Accessibility: the count is a polite live region (TalkBack reads it after each tap), the progress bar has range semantics, the page behind the settings sheet is hidden from TalkBack while it is open, the sheet has a pane title. |
| 3 | TasbeehScreen, TasbeehViewModel, TasbeehStore, strings.xml (both) | All HTML / CSS / SVG / JS wording removed from comments and names (`vw` renamed). The `cssText` / `cssLinearGradient` theme helpers are shared by the whole app and were not renamed. |

Not changed (design choices): 30 min session grace after midnight, goal counted over all dhikr while the ring shows one, screen stays on while the page is open, volume keys taken over while the setting is on.

---

# Home header: gear removed

| # | File | Change |
|---|------|--------|
| 1 | ui/components/AppHeader.kt | `onSettings` is now nullable; the gear button shows only when it is not null. |
| 2 | ui/screens/HomeScreen.kt | Home passes `onSettings = null`: no gear on the Home header. Settings is still reachable from the Home "Settings" tile, the Profile page (gear and "App settings" row). Other pages are unchanged. |
