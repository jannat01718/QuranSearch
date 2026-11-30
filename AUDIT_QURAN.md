# Quran page audit (Kotlin port vs qibla_master_prototype3.html)

## Checked by running code (real)
- assets/quran.json == HTML QURAN_DATA: 114 surahs, 6236 ayahs, 0 text differences
- assets/tafsir/1..114.bin == HTML TAFSIR_GZ: 114 files, 0 differences
- QuranIndex.kt (EN, AR, BN, AYAHS, JUZ_START, MADANI) == HTML globals / sbn(): all equal
- Static scan of all Kotlin files: every R.string / project import resolves; no missing imports found by the scan

## Fixed
1. Search box had no 120 ms pause (HTML qSearchT): the whole fuzzy search ran on the main thread for every key.
   QuranViewModel now keeps `query` (box text) and `applied` (search text). Typing waits 120 ms; empty box, pill tap,
   tapped word / suggestion, restore after the reader and Home search apply at once (like the HTML).
2. Possible lost letters while typing: the box was reset from the (late) search state. The box now follows
   `QuranViewModel.input` (the raw text), never the delayed state.
3. QuranText.bnN / normLat / QuranList used Java `\s`; the HTML uses JS `\s` (also no-break space, BOM, ...). Now SxText.SPACE.

## NOT fixed / needs you
- res/font is EMPTY: Type.kt uses R.font.noto_serif_bengali / noto_sans_bengali / noto_naskh_arabic -> build fails until the 3 TTF files are added.
- The zip has only app/ (no settings.gradle.kts, root build.gradle.kts, gradle.properties).
- Routes still TODO: bookmarks, profile (bottom bar), qibla, mosque, dua, ...
- Kotlin was NOT compiled or run here (no Kotlin compiler / Android SDK in this session).

## Files merged (no more part files)
- ui/screens/QuranScreen.kt = the WHOLE Quran page in one file: Part 1 UI (list page + reader page), Part 2 logic (search + smart search + index + fuzzy + words + topics + reader state + QuranViewModel). Was QuranScreen.kt + logic/QuranPage.kt
- ui/screens/AudioScreen.kt = the WHOLE Audio page in one file: Part 1 UI, Part 2 logic (QuranAudio engine + QuranAudioService + AudioViewModel + AudioDurations + AudioReciters). Was AudioScreen.kt + logic/AudioPage.kt
- Kept separate on purpose: generated data (SxData, SxSyn, QuranIndex), QuranData / TafsirData loaders, Bookmark / LastRead stores (shared with other pages)
- "Part 1 / 2A / 2B" and "Step 10x" wording removed from comments; dead interim branch in QuranList removed

## Round 15 audit (static read of the whole Quran page, no compiler available)
Fixed:
1. Duplicate component: private `Pill` in QuranScreen was a CSS clone of `FilterPill` -> removed; `FilterPill` got a `role` param (Quran tabs keep Role.Tab).
2. Duplicate component: `AyahRow` was a clone of `NumRow` without the press highlight and 1px line -> now `NumRow(body = ...)`.
3. ViewModel: tab and search text were two flows, so pickWord / startFromHome / restore ran the smart search twice (first on the OLD text). Now one `Crit` flow = one search.
4. Voice search: candidates were all rejected while the topic cards were still loading (compute answers "loading"). It now waits for the index AND the cards.
5. `runCatching` around suspend code swallowed CancellationException (logged as an error on clear) -> try/catch with rethrow; the four `init` blocks are one.
6. Invisible characters (ZWNJ, ZWJ, BOM) typed into regex literals -> \u escapes. Arabic letters in normAr -> \u escapes.
7. `jsTrim` / `SxTopics.allowed` built Regex objects on every keystroke -> precompiled.
8. Hard-coded Bengali on the Words pills -> strings.xml (qr_w_*).
9. Fully qualified names (java.text.Normalizer, kotlin.random.Random, android.util.Log, BigDecimal, SpanStyle ...) -> imports; unused CircleShape import removed.
10. `LastRead` moved from the UI file to logic/LastReadStore.kt (logic no longer imports from ui.screens for it).
11. Stale banners ("PART 1/2", "QuranSearch*", "next steps", "part-A", HTML line numbers) removed or rewritten.
12. BookmarkStore.toggleAyah wrote prefs inline instead of `write()`.

Not changed, needs a human decision:
- "last read" search shows the heading twice ("শেষ পাঠ" then "শেষ পাঠ · ১"); the HTML source is not in the zip, compare with it.
- Color.kt: LightG==LightGT, LightGd==LightGT2==Green22, Green93==LightMint, Gold77==LightGoldSoft ... equal in light but different in dark, so kept. WhiteA74 / WhiteA82 are unused.
- AppNav / Qibla / other pages not audited here. Kotlin NOT compiled: build in Android Studio and send me the errors.
