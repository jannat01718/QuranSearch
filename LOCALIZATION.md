# LOCALIZATION (বাংলা + English)

## Rules (every page follows these)
- `res/values/strings.xml` = **English** (default). `res/values-bn/strings.xml` = **Bengali**. Every key must exist in BOTH files.
- Screens (Composables): `stringResource(R.string.x)`. Never write a Bengali or English sentence inside a .kt file.
- Code without a Context (ViewModel, formatter, notification): `AppLang.s(R.string.x, args)` / `AppLang.arr(R.array.x)`.
  In a service / receiver the Application is always started first, so `AppLang.s` works there too.
- Numbers: `Bn.digits(...)` (Bengali digits in Bengali, Latin in English). Times: `Bn.clock(h, m)` (ভোর ৫:০০ / 5:00 AM).
- Settings > Language switches বাংলা / English. `AppLang.change()` starts a NEW Activity, so every ViewModel is rebuilt
  in the new language (no stale text). With nothing saved the country decides at every app start (DefaultLang): Bangladesh -> বাংলা, elsewhere -> English
  (mobile network country, else SIM country, else time zone; no location permission). A choice made in Settings always wins.
- Quran content is data, not UI text. The Arabic text and topics.json do not change with the language. The translation and tafsir DO:
  Bengali mode shows Bengali, English mode shows Saheeh International + Al-Mukhtasar (`QuranData.translation()`, `TafsirData`).
  In English mode English matches are highlighted (Bengali typed there shows the English text without highlight), and the Bengali topic notes are replaced by the translation.
  Rebuild the English assets with tools/import_english.py.
  English mode searches the English translation for Latin-letter text (QuranSearchEnglish.kt, synonyms in logic/SxSynEn.kt:
  one line per SxSyn.SYNG group plus a few English-only groups) and the Words pill lists English words. Bengali mode is unchanged.
- NEVER use `getApplication().getString` / a Service's own `getString` for text: after a language change in the same process they keep the OLD language. Use `AppLang.s(...)`.
- Surah names: `QuranIndex.names` (Bengali / Latin by language). Reciter names: `Reciter.name`.
- Notification channel names: create the channel on every use (`createNotificationChannel` on an existing channel only updates its name), so the name follows the language.
- Plurals: use `<plurals>` (e.g. "1 bookmark" / "2 bookmarks"), not a fixed "%s bookmarks".

## Order of pages
1. [DONE] Language base + Settings (AppLang, Bn, PrayerUiState, SettingsViewModel/Screen, MainActivity, AppNav hook, both strings files)
2. [DONE] Home (HomeScreen, HomeUiState, mini player texts, AppNav home block)
3. [DONE] Prayer + Notifications inbox + Adhan + Notification Sound (+ AlertHandler, Notifications, AdhanService notification texts, channel names)
4. [DONE] Quran (QuranScreen, QuranReader, QuranSearchEngine, QuranIndex surah names, search UI, VoiceSearch) -- all search headings, row texts, topic labels and the reader header come from `sx_*` strings; Juz names from `R.array.juz_names`. The search *query* regexes keep Bengali + English words on purpose (they match what the user types, so both languages work in both modes). Voice-chip language names (বাংলা / العربية) are language names, not UI text.
5. [DONE] Quran Audio (AudioScreen, AudioReciters, QuranAudioService, AudioViewModel)
6. [DONE] Bookmarks + Dua + 99 Names -- `DuaData.EN` holds the English title/source/meaning per dua id (`Dua.title/src/parts` pick the language), `DuaData.catName()` for categories; Names cards show `tr`/`mean` in English and `trBn`/`meanBn` in Bengali.
7. [DONE] Qibla + Mosque + Tasbeeh (Mosque `MosqueViewModel` keeps Bengali words only inside the OSM name-matching regexes: that is data matching, not UI text)
8. [DONE] Zakat (ZakatScreen, ZakatResultScreen, ZakatHistoryScreen, ZakatCalc, ZakatViewModel) -- English shows money as "1,23,456 BDT", weights as "g" / "bhori"; `ZakatCalc.parse` still accepts Bengali digits typed in either language. A saved calculation keeps the Hijri date text it was saved with.
9. [DONE] Profile + About + header/bottom bar + NetError + final sweep. Remaining Bengali letters in .kt files are data or matching only: SxSyn / SxData (search synonyms), NamesData / DuaData (Bengali content), BnFormat (Bengali day words), regexes, voice language chips.

## Plurals
`AppLang.p(R.plurals.x, n, args)` for code without a Context (e.g. `sx_ayahs`, `sx_h_last_n`).

## Note
`lang_bn` / `lang_en` are `translatable="false"` in values/strings.xml on purpose (a language is always shown in its own name): do NOT add them to values-bn.

## Audit fixes (after step 9)
- Services must use `AppLang.s` (QuranAudioService used the Service's own `getString`; QiblaViewModel `app.getString`; NetError / formatDistance `context.getString`): they follow the phone language or keep the OLD language after a switch.
- `bm_count`, `mq_found` are `<plurals>` now.
- `du_meaning` is quoted so the trailing space is kept.
- Privacy page: removed the false Leaflet / cdnjs statement (the map loads tiles itself, no script).
