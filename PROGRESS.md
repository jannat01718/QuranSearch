## Fixes after review (Step 13b)
- AudioScreen: HeroHit bell / gear calls passed the click as a trailing lambda (went to `content`, `onClick` missing = compile error): now `onClick =`
- HomeScreen SeekRow: gesture block kept an old `onSeek` (file length 0): now `rememberUpdatedState`; the bar follows the finger and seeks once on release; AudioViewModel.onSeekFraction reads the length at call time
- IslamicSangiApp: `QuranAudio.attach(this)` at process start (notification buttons / network callback no longer meet an unattached engine)
- QuranAudioService: plain start always calls startForeground first (`promote`); MediaSession gets the real speed, the duration, and a new position after a seek (progress collector)
- AudioViewModel.shouldAskNotifications + AppNav `afterPlay`: Android 13+ asks for POST_NOTIFICATIONS once, right after the first play (play never waits for the answer)
- QuranAudio: WifiLock held while playing (manifest: ACCESS_WIFI_STATE), released on pause / error
- Still open: notification small icon / own transport icons, Close button, +-10 s seek, Home loading ring

# PROGRESS  (21 of 21 screens done: + zakat, zakatresult, zakathistory: + tasbeeh; Bookmarks now lists saved duas too: home, prayer, settings, adhan, adhansound, notifications, quran, quranread, audio, bookmarks, names, qibla, profile, mosque, dua, duaread. The Quran pages are complete; the Audio page (incl. Part 2B) is now complete)

## Done
- Step 29: Quran and Audio pages merged to one file each (ui/screens/QuranScreen.kt, ui/screens/AudioScreen.kt; logic/QuranPage.kt and logic/AudioPage.kt removed). Manifest service name and 6 imports updated. Not compiled here: build in Android Studio and send any errors
## Step 26 (this zip): #zakatresult and #zakathistory, part 3 of 3 -> ALL 21 SCREENS DONE
- ui/screens/ZakatResultScreen.kt: back button "হিসাবে ফিরে যান", green banner (প্রদেয় যাকাত, 34sp amount, sub line, Hijri date), net / nisab card with the bar (10 high, 2px tick at 50%) and the "X বেশি / কম" line (or the "nisab not checked" note), "হিসাবের বিবরণ" card (rows with number circle, gold / silver sub line, totals), "ব্যবহৃত দাম" card, "সংরক্ষণ করুন" (toast from ZakatViewModel.saveReport: "সংরক্ষিত হয়েছে" / "আগেই সংরক্ষিত হয়েছে"), শেয়ার / পিডিএফ / এডিট buttons, note
  - শেয়ার: Android chooser with the HTML share text (HTML `navigator.share`, clipboard fallback not needed)
  - পিডিএফ: HTML `window.print()` -> Android print dialog ("Save as PDF") of `ZakatReport.printHtml` (black on white, same content) through a WebView + PrintManager; the WebView is kept in a file-level var until printing
  - এডিট / back: `popBackStack("zakat")`, like HTML `history.back()` / `show("zakat")`
  - shared helpers (internal, used by both pages): ZkPage (header + scroll column + bottom bar + toast), ZkBackButton, ZkBigButton, ZkNote; ZkCard / ZkLink / ZkSumRow / ZkTotal are now `internal` in ZakatScreen.kt
- ui/screens/ZakatHistoryScreen.kt: back button "যাকাত ক্যালকুলেটর", card of saved calculations (number circle, due amount, "date · নিট .. · নিসাব .." line, red trash button), empty text, "সব মুছুন" (hidden when empty)
- AppNav.kt: routes "zakatresult" (no report yet -> goes to "zakat", like HTML hooks.zakatresult) and "zakathistory"; both added to `Implemented`: all 21 routes are real now, the TODO placeholder loop is empty
- logic/ZakatCalc.kt: `ZakatReport.printHtml` added
- NOT compiled here (no Kotlin compiler): build in Android Studio and send me any errors. Likely spots: `PrintManager` needs an Activity context (LocalContext is the Activity in Compose, should be fine); `ZkPage` lambda `return@ZkPage`; unused imports (warnings only)
- Layout numbers come from the CSS (.zk-*), not measured. Not done: the HTML `@media print` also hides header / bottom bar: the print page is its own HTML so this is already the case
## Step 25 (previous zip): #zakat page, part 2 of 3 (js/13 "Zakat" block, section #zakat, css .zk-*)
- ui/screens/ZakatScreen.kt: banner (title, Hijri date, BDT chip), "সংরক্ষিত হিসাব (N)" link -> "zakathistory", nisab card (nisab top / sub line + standard switch স্বর্ণ / রূপা), card of the 11 category rows (40px mint number circle, title, value text, chevron turning 90 degrees; open row shows hint + fields: money field / gold items / silver items / prices with unit switch), gold item = desc, weight + g / ভরি switch, karat switch (custom field), pure-weight line; silver item = weight + unit, purity %; trash button (last item is only emptied), dashed "add item" button; totals card, hawl hint, "সব মুছুন", big "যাকাত হিসাব করুন" button (gradient, shadow), note
- "হিসাব করুন": ZakatViewModel.go() -> Need (toast + opens and scrolls to the price row), Say (toast), Report (navigates to "zakatresult", still a TODO placeholder until Part 3)
- AppNav.kt: route "zakat" (ZakatViewModel created in AppNav, `onShow()` refreshes the Hijri date), "zakat" added to `Implemented` (19 of 21). The Home tile already pointed to "zakat"
- Title in the header is the literal "Zakat" (HTML titles.zakat), not a string resource
- Layout numbers come from the CSS (.zk-*, .card, .item), not measured. Approximated: the CSS row open / close transition (rows open instantly); the HTML selects the whole field text on focus (not done)
- NOT compiled here (no Kotlin compiler): build in Android Studio and send me any errors. Likely spots: `BringIntoViewRequester` (needs foundation 1.3+; the @OptIn is there), `Modifier.shadow` colours on the big button
- Next: Part 3 = ZakatResultScreen (#zakatresult) + ZakatHistoryScreen (#zakathistory) + routes + add both to `Implemented`
## Step 24 (previous zip): Zakat LOGIC only, part 1 of 3 (js/13-names-hijri-zakat.js, "Zakat" block). No UI yet; AppNav NOT changed (zakat / zakatresult / zakathistory are still TODO placeholders, `Implemented` unchanged)
- logic/ZakatCalc.kt: pure maths, no Android. CAT (11 categories), TOLA 11.664, NS 612.36, NG 87.48, RATE 0.025, `parse` (Bengali digits, commas, JS parseFloat rules), `r2`, `fm` / `gm` (Indian grouping 12,34,567 like `toLocaleString("en-IN")`, checked against Node on 20k values), `readGold` / `readSilver` (HTML readItems), `calc(form)` (HTML calc: per-row texts `rowValue`, assets / debts / net text, nisab top + sub lines), `report(r, date)` (due = net * 2.5%, or 0 when net < nisab). `ZakatReport` has the ready texts of #zakatresult: bannerSub, diffText, unverifiedNote, nisabRowTitle, rows (হিসাবের বিবরণ), priceFooter, shareText, barPct
- logic/ZakatStore.kt: HTML `zkSet` { std, pu, gp, sp } and `zkHist` { date, due, net, nis, ts } (newest first, max 50) in SharedPreferences "zakat"; flows `settings(c)` / `history(c)`
- logic/ZakatViewModel.kt: one ViewModel for the 3 pages. `state` (form, open rows, `result`, hijri date, history link label), `history` (rows for #zakathistory), `report` (HTML `cur`). Actions: toggleRow, setMoney, setGoldPrice / setSilverPrice / setPriceUnit / setStandard (these save like `saveSet()`), setGold / setSilver / addGold / addSilver / deleteGold / deleteSilver (last item is only emptied), clearAll, `go()` -> ZakatGo.Need(key, msg) / Say(msg) / Report, resultMissing(), saveReport() (returns the toast text), shareText(), deleteHist(i), clearHist(), onShow()
- Not done on purpose: the PDF button (HTML `window.print()`): Part 3 decides (Android print / share). Items' Compose UI = Part 2
- NOT compiled here (no Kotlin compiler): build in Android Studio and send me any errors. Likely spots: none known; `ZakatViewModel` uses `runBlocking` once for the Hijri date
- Next: Part 2 = ZakatScreen.kt (#zakat) + AppNav route "zakat"; Part 3 = ZakatResultScreen + ZakatHistoryScreen + routes
## Step 23 (previous zip): Tasbeeh page (#tasbeeh, js/06-tasbeeh.js)
- logic/TasbeehStore.kt: HTML `ic:rosary` `{ day, n, goal, dhikr }` in SharedPreferences "tasbeeh" (goal <= 0 -> 300, dhikr out of range -> 1, like the HTML); `Rosary` holds BEADS 33, GOALS 100 / 300 / 500 / 1000
- logic/TasbeehViewModel.kt: `TasbeehUiState` (lit beads, percent, Bengali-digit texts with en-US commas like `toLocaleString`), count() (HTML `count`: n + 1; vibration 15 ms, [20, 40, 20] at every 33rd, [30, 60, 30] at the goal; returns true at the goal so the screen shows the toast), setDhikr, setGoal, reset, onShow (a new day starts at 0, HTML `roll()`), `tick` for the animations
- ui/screens/TasbeehScreen.kt: green hero (115deg gradient, gold 40% border, 1px outline), settings cog, dhikr name between two arrows, the 33-bead ring drawn in the SVG 300 viewBox (pearl beads, the first `lit` gold, tassel, imam bead at the top; slots are 1..33 of 34, checked against the HTML coordinates: max deviation 0.004), count + moon + "ট্যাপ" inside, gold TAP button, message line; "আজকের অগ্রগতি" card (bar, percent, dashed foot with the goal); settings bottom sheet (dhikr chips, goal chips, "গণনা রিসেট করুন" arms for 3 s then "নিশ্চিত করতে আবার ট্যাপ করুন", "সম্পন্ন"; the back button closes it)
- Animations: bead pop (0.28 s, 1.45x at 50%), TAP ripple (0.4 s, ring 5 -> 18 px, fades), TAP press scale .94, progress bar width 0.3 s; not replayed when the page is reopened. A tap on the ring or on the TAP button counts
- ui/icons/AppIcons.kt: TsGear, TsTarget; AppNav: route "tasbeeh" (the Home tile already opens it; no bottom tab selected, like the HTML); strings ts_* / title_tasbeeh / array ts_dhikr
- FIX in an earlier file: DuaScreen.kt imported `androidx.compose.foundation.ExperimentalLayoutApi` (wrong package, would not compile); now `androidx.compose.foundation.layout.ExperimentalLayoutApi`
- NOT compiled here (no Kotlin compiler): build in Android Studio and send me any errors. Layout numbers are from the CSS (.ts-*), not measured. APPROXIMATED: the CSS drop-shadow filter of the ring (a soft dark disc under each bead instead) and the inset highlight of the TAP button (left out); the ring size is min(66% of the screen width, 252) in dp, so with Font Size small / large it does not follow the page zoom
- Like the HTML, the percent uses floating point (29 / 100 * 100 = 28.99.. -> 28), so 29 of 100 shows 28%
- Test: Home -> Tasbeeh tile; tap the ring and the TAP button (count, bead turns gold with a pop, vibration, bar fills); at 33 the beads wrap; open the cog (change dhikr, goal, Reset twice, back button closes); reach the goal (toast + vibration); close the app and reopen (count stays today, starts at 0 on a new day); dark mode

## Step 22 (this zip): Saved duas on the Bookmarks page (#bookmarks, js/11-bookmarks-page.js)
- logic/BookmarkStore.kt: `Bookmark` has `id`; `read()` now also returns dua entries (valid ids only, HTML bmRows `ok` filter), so `flow` is the full list in saved order. QuranPage already filters `type == "ayah"`, so the reader is unchanged
- logic/BookmarksViewModel.kt: rows are ayahs and duas mixed, in the saved order (newest / oldest switch reverses all); `BookmarkRow.id` / `isDua`; count and "সব মুছুন" now include duas (HTML bmClear removes every key); remove / undo work for dua rows with the same store code
- logic/DuaViewModel.openFromBookmarks: now sets tab "All" first (HTML `duaTab("All"); duaBack = true; openDua(id)`)
- ui/screens/BookmarksScreen.kt: dua row = mint tile with the heart icon (AppIcons.DuaHeart, path of HTML DUAICO), dua title, sub "সংরক্ষিত দোয়া" (bm_row_sub_dua), the same filled bookmark remove button; tap = `BookmarksActions.onOpenDua`
- AppNav: `onOpenDua = { duaVm.openFromBookmarks(id); nav.go("duaread") }`; the reader's back pill then returns to Bookmarks (already built in Step 21)
- NOT compiled here (no Kotlin compiler): build in Android Studio and send me any errors. Checked: braces / parens / brackets balanced in every touched file
- Test: save two duas and two ayahs (mixed order), Bookmarks tab (count, order switch), tap a dua row (reader, middle pill says "← বুকমার্কে ফিরুন", prev / next, back returns to Bookmarks), remove a dua + Undo, Clear all + Undo (duas come back too), empty state after clearing

## Step 21 (this zip): Dua reader page (#duaread, js/10-dua.js renderDua)
- logic/DuaViewModel.kt (now an AndroidViewModel): `reader` state (title, "ক্যাটাগরি · n / total", source, saved, parts, hasPrev / hasNext, fromBookmarks), step(+-1) in the same sequence the HTML uses (the tab's pool, or all duas if the current one is not in it), toggleBookmark, openFromBookmarks(id) (for the Bookmarks step), onRoute (leaving the reader clears fromBookmarks, HTML `~duaread`)
- logic/BookmarkStore.kt: dua entries `{ k: "d:<id>", type: "dua", id }` (HTML format, newest first): toggleDua, duaIds flow, duaKey. The ayah list (`flow`) is unchanged, so the Bookmarks page still shows only ayahs; dua entries stay untouched by remove / restore / clear
- ui/screens/DuaReadScreen.kt: green reader card (same look as the Surah card: star pattern, gold glow), bookmark button (white, gold + filled when saved), prev / back / next pills (hidden at the ends; the middle one reads "← বুকমার্কে ফিরুন" when opened from Bookmarks), cream parts card (gold border, 4px top line, label / Arabic / "অর্থ: " meaning), pills again; prev / next scroll to the top; toast "বুকমার্ক সংরক্ষিত হয়েছে" / "বুকমার্ক সরানো হয়েছে"
- Shared code touched: QuranScreen.starPattern and NavPill are now `internal` (reused); IconBuilder.strokeFillIcon + AppIcons.BookmarkOn (filled bookmark); AppNav route "duaread" (no dua chosen -> goes to the list, like the HTML hook); strings du_* / title_duaread
- NOT compiled here (no Kotlin compiler): build in Android Studio and send me any errors. Layout numbers are from the CSS, not measured. The parts card is full width with 22 rounded corners because the CSS keeps `.list { margin: 12px -8px }` for #duaParts; if it looks wrong on the screenshot, say so
- STILL OPEN: the Bookmarks page does not list saved duas yet (next step: add them to BookmarksViewModel / BookmarksScreen: title + category, tap = DuaViewModel.openFromBookmarks + route "duaread", remove / undo / clear / sort like the ayah rows, HTML js/11-bookmarks-page.js)
- Test: Dua -> tap a dua (card, parts), prev / next, bookmark button (toast, gold), "সব দোয়া" returns to the list on the same tab, switch tab then open one (counter "n / total" of that tab), dark mode
## Step 20 (this zip): Dua list page (#dua, js/10-dua.js)
- logic/DuaData.kt: the 12 duas of the HTML (id, category, title, source, parts with label / Arabic / Bengali) copied by a script (node evaluated the JS array), same order; CAT_BN = DUACAT
- logic/DuaViewModel.kt: category tab (All / Daily Life / Protection / Worship / Forgiveness), list rows (Bengali numbers 1..N of the filtered list), and the state the reader needs: `current` (HTML duaCur) and `fromBookmarks` (HTML duaBack). Tapping a row sets `current`, `fromBookmarks = false` and goes to "duaread"
- ui/screens/DuaScreen.kt: banner (hand icon), wrapping pills, the list with the shared NumRow (number circle, title, category, chevron)
- AppNav: route "dua" (the Home tile already opens it); strings du_* / title_dua; AppIcons.RowHand (path from the HTML banner)
- NOT compiled here (no Kotlin compiler): build in Android Studio and send me any errors. Likely spot: FlowRow needs @OptIn(ExperimentalLayoutApi) with this Compose BOM (added). Layout numbers are from the CSS, not measured
- "duaread" is still the TODO placeholder: tapping a dua opens it. Next step: duaread (reader card, 1-2 parts, prev / next / back pills, bookmark toggle d:<id> in BookmarkStore) and then listing the saved duas on the Bookmarks page (they are kept untouched in the saved list now)
- Test: Home -> Dua tile, tap each pill (list changes, numbers restart at 1), tap a row (placeholder for now), dark mode
## Step 19 (this zip): Mosque page (#mosque, js/12-mosque.js)
- logic/MosqueViewModel.kt: "near me" (LocationFinder 15 s / 60 s, permission asked on tap; denied -> the HTML text + Google Maps link; phone location off -> "লোকেশন সেটিংস খুলুন"), search by typed-in area (Nominatim, Bangladesh first, then worldwide), Overpass in rings of 1, 2, 3, 6 km (it widens only while fewer than 3 mosques are found; the first server is asked alone and the next one only after 1 s of silence; an answer with a "remark" counts as a failure; the same mosque mapped as a point and as a building is shown once), list sorted by distance (haversine, Bengali digits, strings mq_dist_m / mq_dist_km), Jame / Eidgah chips (tap again = clear; with no search yet a chip uses the typed-in area, else starts "near me"), status line with the "গুগল ম্যাপে খুলুন" link on errors
- ui/screens/MosqueScreen.kt: banner, gold search bar (searches on Enter and on the gold button), chips, 300 high map box (placeholder text until the first search), near button (disabled + "লোকেশন খোঁজা হচ্ছে…" while working), status, list (`.mq-item` rows), note
- MAP: no WebView. ui/components/TileMap.kt draws OpenStreetMap tiles itself (tile.openstreetmap.org only, 2 downloads at a time, disk cache 7 days, back-off retry 8/16/30/60 s, stops after a 403/429 until the person taps). Pins use the 🕌 emoji; the card has "দিক নির্দেশনা". Tapping a list row scrolls the page to the map and centres that pin. The blue dot is only for the person's own position; a typed-in area gets a gold ring. A lock button lets the page scroll under a finger on the map. See AUDIT_FIXES_MOSQUE_2.md
- Changed shared code: GoldSearchBar got an optional onSearch (default null = old behaviour for Names / Quran); AppIcons.RowMosque (path from the HTML banner); strings mq_* / title_mosque; AppNav route "mosque" (the Home tile already opens it)
- NOT compiled here (no Kotlin compiler): build in Android Studio and send me any errors. Likely spots: BringIntoViewRequester (OptIn), TileMap gestures after the zoomAround change, the Overpass hedging loop (MosqueViewModel.overpass)
- Layout numbers are from the CSS (.mq-*), not measured. Borders of the list rows, the map box and the pin card use the theme's `line` colour (light and dark)
- Test: Mosque tile -> "কাছের মসজিদ খুঁজুন" (permission, map, list, tap a row), type "মিরপুর" + Enter, tap Jame / Eidgah chips, airplane mode (error + Google Maps link), dark mode
## Step 18 (this zip): Profile page (#profile)
- ui/screens/ProfileScreen.kt: guest card (45px mint circle, user icon, "অতিথি ব্যবহারকারী" + sync hint), group title "অ্যাকাউন্ট", four rows with chevrons: Personal Information (toast "সাইন-ইন এখনও পাওয়া যায় না", like HTML actions.profile), Reading Progress (reader at the last read place), Saved Bookmarks (-> bookmarks), App Settings (-> settings). Uses the shared GroupTitle / SettingsList / SettingRow, so the layout matches Settings
- ui/icons/AppIcons.kt: RowProfile, RowBookOpen, RowBookmark, RowGear (paths copied from the HTML rows, stroke 1.8)
- AppNav: route "profile" (the bottom bar tab already opens it, tab selected); strings pf_* / title_profile
- Reading Progress uses quranVm.openLast() (the same as the Home "last read" card). The HTML only calls show("quranread"), which shows whatever the reader had open; openLast is the behaviour the row's text promises. Say so if you want the exact HTML behaviour
- NOT compiled here (no Kotlin compiler): build in Android Studio and send me any errors. Layout numbers come from the shared rows and the About card of Settings, not measured in Chromium
- Test: bottom bar -> Profile (tab highlighted), tap each row (toast / reader / bookmarks / settings), dark mode

## Step 17 (this zip): Qibla page (#qibla, js/08-qibla.js)
- logic/QiblaViewModel.kt: QiblaMath (great-circle bearing to the Kaaba, dms), state (guide pill idle/live/aligned, status text, read-outs), location (LocationFinder 18 s / 60 s, else the saved prayer location + the HTML note), live heading from SensorManager (ROTATION_VECTOR, accelerometer + magnetometer as fallback), smoothing 0.35, flat = top edge / upright = back of the phone (HTML androidHeading), 3 degree alignment + 40 ms vibration, 5 s "no reading" check. Sensor runs only while the page is on screen (attach / detach from the screen lifecycle)
- ui/screens/QiblaScreen.kt: compass card (guide pill, calibrate button, dial drawn in the SVG 360 viewBox: ticks, numbers, cardinals, north triangle, rotating Kaaba pointer, rim + north arc, centre read-out, lat / lon) and the direction card (enable button, status, note, accuracy / sensor read-outs)
- AppNav: route "qibla" (the Home tile already opens it); strings qb_* / title_qibla / qb_points; manifest: VIBRATE
- DEVIATION (on purpose): the HTML uses the raw browser heading; here the magnetic declination (GeomagneticField) is added, because the Qibla bearing is from TRUE north and a phone compass is magnetic
- Adapted for Android: no browser / HTTPS / motion-permission texts; the location permission is asked when the button is tapped, and if it is denied the saved prayer location is used (like the HTML fallback)
- NOT compiled here (no Kotlin compiler): build in Android Studio and send me any errors. Likely spots: LocalLifecycleOwner import (newer Compose moved it to androidx.lifecycle.compose), text measuring inside the scaled Canvas. Layout numbers are from the CSS; the big heading size (14% of the dial) and the lat / lon letters (N / S / E / W with Bengali digits) are my guess, compare with your screenshot
- Test: open Qibla, tap the button (permission), turn the phone: dial turns, guide says "ডানে / বামে N° ঘুরুন", at +-3 degrees the pill turns gold and the phone vibrates; deny the permission: note about the saved location; calibrate button shows the tip


## Step 15 (this zip): 99 Names page (#names, js/13-names-hijri-zakat.js "99 Names")
- logic/NamesData.kt (GENERATED from the HTML `N` array + BN Bengali spellings / meanings, 99 rows; regenerate, never hand-edit)
- logic/NamesStore.kt (HTML localStorage `namesDone` -> SharedPreferences "names"), logic/NamesViewModel.kt (draw(): search by Arabic / Latin / Bengali text, "নাম ১২" number search, "শেখা" / "বাকি" words, chips 0/1/2, count line "৫/৯৯ শেখা হয়েছে · N টি দেখানো হচ্ছে", toggle + "আনডু" toast, Reset with "নিশ্চিত?" for 3 s)
- ui/screens/NamesScreen.kt: banner without icon, gold search bar, 3 pills, count + Reset pill, 2-column grid of cards (done = cream gradient + gold check)
- ui/components/SearchPills.kt: NEW shared GoldSearchBar and FilterPill (QuranScreen still has its own private copies; switch it over later if you want)
- AppNav: route "names" (the Home tile already opens it); strings nm_* / title_names
- NOT compiled here (no Kotlin compiler / network): build in Android Studio and send me any errors. Layout numbers are from the CSS, not measured in Chromium
- Test: tap a card (check + toast + আনডু), the three pills, search "রহমান", "rahman", "নাম ১২", "শেখা"; Reset (first tap "নিশ্চিত?", second clears), reopen the app (learned names stay)
- Not done: HTML refocuses the tapped card after redraw (keyboard focus only)

## Step 14 (this zip): Bookmarks page (#bookmarks, js/11-bookmarks-page.js)
- ui/screens/BookmarksScreen.kt: banner (bookmark icon, "সংরক্ষিত আয়াত ও পাঠ"), bar ("N টি বুকমার্ক" + "নতুন আগে / পুরনো আগে" + "সব মুছুন"), rows (mint Quran tile, "সূরা · আয়াত N", "কুরআন পড়ার বুকমার্ক", filled gold bookmark button = remove), empty state with the "কুরআন দেখুন" button, bottom bar with Bookmarks selected
- logic/BookmarksViewModel.kt: list + sort order (ic:bmo), remove / clear all / undo (HTML bmRemove)
- logic/BookmarkStore.kt: removeKeys() + restore() (Undo puts each entry back at its old place, dua entries untouched), order()/setOrder()
- ui/components/Toast.kt: toast with an action button (HTML toast(msg, {label, fn})): "ফিরিয়ে আনুন", 5 s instead of 2.6 s
- Reader: opened from a bookmark, the back button says "← বুকমার্কে ফিরুন" and returns to the Bookmarks page (HTML bmBack): ReaderTarget / ReaderUiState.fromBookmarks, QuranViewModel.openFromBookmark, AppNav onBack
- AppNav: route "bookmarks" implemented; strings bm_* / rd_back_bm in strings.xml
- NOT compiled here (no Kotlin compiler / network in this session): build in Android Studio and send me any errors
- Layout numbers come from the CSS (.bm-bar, .bm, .empty, .item), not measured in Chromium: compare with your screenshot
- Deviations: only ayah bookmarks are listed (dua bookmarks need the Dua pages; "Clear all" leaves them alone). After prev / next in the reader the label stays "← বুকমার্কে ফিরুন" and back still goes to Bookmarks (the HTML label resets, the behaviour is the same)
- Test: save two ayahs in the reader -> Bookmarks tab (count, order switch, remove + Undo, Clear all + Undo, tap row -> reader -> back returns here, empty state button opens Quran)

- Step 13 (this zip): Audio Part 2B — the rest of Quran Audio (js/14-quran-audio.js Home-player lines ~18597-19290)
  - AppNav: the "home" route now builds a live `HomeUiState` from `AudioViewModel` (surah/reciter Bengali names, playing/loading,
    progress + times from `audioVm.progress` collected only inside the "home" composable, bookmarked/favorite/shuffle/repeat/speed)
    and wires `HomeActions` (play-pause, prev, next, shuffle, repeat, speed, bookmark, favorite, seek) to it; the player UI itself
    (wave seek bar, heart, bookmark, shuffle, speed, repeat, prev/play/next) was already built in `HomeScreen.kt`/`PlayerBadge.kt`
    from an earlier step and only needed this wiring
  - HomeUiState.kt: `onBookmark` / `onFavorite` now return the toast text (like `SettingsActions.onCycleMethod`); HomeScreen.kt
    gained its own `ToastHost` (same pattern as Settings / Adhan Sound) and a `Box` root so the toast can float over the page
  - AudioViewModel.kt: `onShuffle`, `onSpeed`, `onFavorite()` / `onMark()` (toast text) added, calling the existing
    `QuranAudio.toggleShuffle/cycleSpeed/toggleFavorite/toggleMark` from Part 2A
  - logic/QuranAudio.kt: `speedLabel()` (HTML `(st.spd % 1 ? ... : ...toFixed(1)) + "x"`), audio focus (`AUDIOFOCUS_GAIN` on
    play, `LOSS` pauses + gives up focus, `LOSS_TRANSIENT` pauses and resumes on `GAIN`, `LOSS_TRANSIENT_CAN_DUCK` lowers the
    volume instead of pausing), `retryIfOnline()` (HTML `online` handler), and a call into `QuranAudioService.start()` whenever
    playback actually begins
  - QuranAudioService (new; now inside ui/screens/AudioScreen.kt, Part 2): foreground service (type mediaPlayback) + a platform `MediaSession` + a
    `Notification.MediaStyle` notification (previous / play-pause / next; tap opens the app). Reflects `QuranAudio.state` only
    (collects it, never decides what plays); foreground + ongoing while playing, a plain dismissible notification while paused
    with a surah open, stops itself when nothing is open
  - IslamicSangiApp: `ConnectivityManager.registerDefaultNetworkCallback` calls `QuranAudio.retryIfOnline()` app-wide (not only
    while the Audio/Home screens are open), same as the HTML `online` listener
  - Manifest: `QuranAudioService` (foregroundServiceType mediaPlayback), `ACCESS_NETWORK_STATE` permission
  - NOT compiled and NOT run here (no Kotlin/Android toolchain in this session, same as every earlier UI step): build in Android
    Studio and send any errors. Checked: braces/parens/brackets balanced in every touched file (see audit below)

## Known gaps (Step 13)
- Kotlin NOT compiled here (no toolchain); build in Android Studio and send me any errors. Please test: play from Home and from
  the Audio page, lock the screen / open another app and check the notification (prev / play-pause / next, and that tapping it
  reopens the app), start some other app's sound while the recitation plays (it should pause and resume by itself), turn on
  airplane mode until "Can't play" shows then turn it off again (it should retry by itself), shuffle/speed/repeat/favorite/bookmark
  buttons + the two toasts, dragging the Home wave seek bar
- The notification's small icon is still the placeholder `android.R.drawable.ic_popup_reminder` (same TODO as the other
  notifications in this app) and the transport icons are the stock Android media glyphs (`ic_media_play` / `_pause` / `_previous`
  / `_next`); replace all of them with the app's own art when it exists
- The Home player has no loading-ring state yet (HTML `hP.classList.toggle("ld", v)`); `HomeUiState.isLoading` is wired to the
  engine but `PlayerCard`'s `MainPlay` does not yet draw a ring for it (the Audio page's bar already has one, from Part 2A)
- Audio-focus ducking lowers the volume to a fixed 0.25 instead of reading the system's recommended duck level; restores to 1.0
  (there is no separate "user volume" concept here, like the HTML `<audio>` which is always at its default volume)
- The foreground-service start can be refused by Android's background-start restrictions in rare cases (e.g. a very old alarm
  waking the app with the screen off); if that happens the recitation still plays in-process, only the notification / lock-screen
  controls are missing until the app is reopened — logged nowhere, fails silently like the rest of this app's "best effort" network calls
- `QuranAudioService` is a single instance that always reflects whatever `QuranAudio` is doing; closing the app does not stop it
  (by design, so the recitation keeps playing) — it only stops itself once nothing is open (`hasSource == false`), there is no
  separate "close the player" action in the notification (the HTML has none either: a browser tab's media notification goes away
  only when the tab closes)


- Step 1-3: see earlier (assets, theme, Home, Prayer + prayer logic)
- Step 4 (this zip): Settings screen + persistence
  - logic/SettingsRepository.kt: Preferences DataStore ("settings"): method, asr, notify, iqama, location (lat/lon/label/tz), size, theme. PrayerSettings now survive restarts (Iqama taps too)
  - logic/SettingsViewModel.kt: SettingsUiState (Bengali row values) + cycleMethod/Asr/Size/Theme + setLocation (same cycling as the HTML actions)
  - logic/PrayerViewModel.kt: now AndroidViewModel reading/writing the DataStore (first value read synchronously, no Dhaka flash)
  - logic/LocationFinder.kt: GPS fix like getCurrentPosition (60 s max age, 15 s timeout), platform LocationManager, no Play services
  - ui/screens/SettingsScreen.kt: about card, Prayer / Display / More groups, rows, toast, permission launcher, share intent
  - ui/components/Toast.kt (2600 ms, like toast()), ui/components/MainZoom.kt (Font Size = CSS zoom .92 / 1.1 on the scrolling body; applied to Home, Prayer, Settings)
  - MainActivity: theme light/dark/auto from the saved setting. AppIcons: 6 new Row* icons. strings.xml: settings texts. Manifest: location permissions. build.gradle: datastore-preferences
- Adhan Alerts row opens "adhan" (still a TODO placeholder); it shows the saved notify value (off by default)

- Step 5 (this zip): Adhan page (#adhan) only
  - ui/screens/AdhanScreen.kt: banner, notify-off warning card, date/location info line, "Prayer Notifications" list (Enable Adhan switch, Sound row, Reminders switch, Reminder Time, Vibrate switch, Test Alert), "Alert for each prayer" list with the Sunrise row; locks + toasts exactly like the HTML
  - logic/AdhanViewModel.kt (AdhanUi.build, actions), logic/Notifications.kt (channel, POST_NOTIFICATIONS check, test notification, vibrate), SettingsRepository: AlertPrefs (remind, lead, vibrate, sound, per-prayer on/off) + setNotify (turning Adhan off also turns reminders off)
  - ui/components/SettingsRows.kt: shared GroupTitle / SettingsList / SettingRow (+ switch, disabled, plain .item); Settings now uses it
  - Measured the HTML in headless Chromium at 390px: rows are 76 high (51 text + 24 padding + 1 rule), group title 28 high with 18 above / 12 below, body line-height in Bengali is 1.75 (28px). Settings was adjusted to these numbers
  - Checked: the Adhan text logic compiled with kotlinc and gives the same strings as the browser (date line, sunrise)
- Adhan Sound row opens "adhansound" (done in Step 6)

- Step 6 (this zip): Notification Sound page (#adhansound) only
  - ui/screens/AdhanSoundScreen.kt: hint line, 4 radio rows (Soft chime / Bell / My adhan file / Silent) with the check mark, "Choose audio file…" row, toasts. Layout measured in headless Chromium at 390px: hint starts 8 below the header, 16 gap, rows 76 (last 75), second list 12 below, the "Choose audio file…" row is 100.6 high because its subtitle wraps to 2 lines
  - ui/components/SettingsRows.kt: SettingRow got `check: Boolean?` (radio row). Unchosen rows keep a zero-width slot, so the 14dp gap before it stays (the HTML has an empty `.arrow` span there); role = RadioButton + selected semantics
  - logic/ToneSynth.kt: the two built-in sounds rendered to PCM with the same maths as the Web Audio code (sine, exponential gain ramps, same frequencies / delays / gains). Pure Kotlin; peak 0.32 (chime) / 0.53 (bell), no clipping; 2.71 s / 3.05 s
  - logic/AdhanPlayer.kt: playSound / stopSound. Chime and bell via AudioTrack (static), the person's file via MediaPlayer; `playing` = `!au.paused` (only the own file; drives the Stop bar). A new sound stops the previous one, so two sounds never overlap (the HTML overlaps them)
  - logic/AdhanFiles.kt: file chooser result -> copy into app storage (filesDir/adhan_custom) via a temp file + rename. HTML checks: > 15 MB -> toast, not audio -> toast, copy failed -> toast. Size is also checked while copying (some providers give no size)
  - logic/AdhanSoundViewModel.kt: pickSound() (tap = select + preview; tapping "My adhan file" while it plays only stops it; "My adhan file" with no file saved, or "Choose audio file…", opens the chooser), file handler (save -> select custom -> play), and loadCustom(): "custom" selected but file gone -> back to the soft chime at app start
  - SettingsRepository: AlertPrefs.fileName (HTML cfg.fileName)
  - Adhan page: "Stop Adhan" card (HTML #adhanStopBar) shows while the own file plays. Test Alert now behaves like the HTML notify(): vibrates (if Vibrate is on), plays the chosen sound, shows the toast "আযান চলছে…" for the own file, and the notification is silent when the app plays its own sound (new silent channel "prayer_alerts_silent")
  - Checked: tone maths ported to Python (peak, length, no clipping); all R.string / AppIcons names used exist; braces balanced in all 33 Kotlin files

- Step 7 (this zip): prayer-time / reminder alerts (HTML fireAlerts + tick), also with the app closed
  - logic/AlertPlanner.kt (pure Kotlin): AlertEvent list for yesterday/today/tomorrow (prayer at t, reminder at t - lead; Adhan off or a prayer off -> none), `next()`, `action()` = the three fireAlerts branches (adhan if 0..3 min late, "missed" notification if 3 min..1 h late, reminder only before the prayer)
  - logic/AlertScheduler.kt: ONE pending alarm for the next alert (AlarmManager.setExactAndAllowWhileIdle; falls back to setAndAllowWhileIdle without the exact-alarm permission). canExact() / exactSettingsIntent()
  - logic/AlertHandler.kt: process() = handle everything due now (each alert once) + set the next alarm; deliver() = vibrate (cfg.vibrate), sound (adhan only), notification, same texts as the HTML
  - logic/AlertFired.kt: HTML `ic:fired` (SharedPreferences, synchronous, pruned after 2 days)
  - logic/AlertReceiver.kt: alarm + BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET, TIMEZONE_CHANGED, exact-alarm permission change -> process()
  - logic/AdhanService.kt: foreground service (mediaPlayback) that plays the saved sound on the ALARM volume with transient audio focus, stops itself when the sound ends; notification has a "আযান থামান" action
  - logic/AdhanPlayer.kt: play(c, sound, alarm = false) (alarm -> USAGE_ALARM), isActive(), wake lock for the own file
  - logic/Notifications.kt: postAlert(id, title, text, silent) (tap opens the app), alertId(key) per prayer like the HTML tag; postTest now uses it
  - IslamicSangiApp.kt (new Application class, manifest android:name): collects prayer + alert settings and calls AlertHandler.process on every change and at start, so turning Adhan on / changing method, location, lead, prayers re-sets the alarm; turning Adhan off cancels it
  - AdhanScreen: the warning card is now reusable (title, text, onClick); a second card (tap -> system "Alarms & reminders" page) shows when Adhan is on but exact alarms are not allowed (Android 12+). strings.xml: ad_warn_exact_title, ad_warn_exact
  - Manifest: SCHEDULE_EXACT_ALARM, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE, FOREGROUND_SERVICE_MEDIA_PLAYBACK, WAKE_LOCK, AlertReceiver, AdhanService
  - Checked: braces/parentheses balanced in all 40 Kotlin files, manifest and strings.xml parse. NOT compiled (no toolchain)

- Step 8 (this zip): Notifications page (#notifications) + inbox store (HTML addNotice / paintNotices / noticeClear)
  - logic/NoticeStore.kt: the inbox (HTML `ic:notices`), newest first, max 30, SharedPreferences (JSON) so a broadcast receiver can write synchronously; `flow(c)` is a StateFlow the page watches, so a new alert appears at once while the page is open. `add()` / `clear()`
  - logic/AlertHandler.deliver(): calls NoticeStore.add(title, body) first (like HTML notify()). Adhan, "missed" and reminder alerts are stored; Test Alert is not (it does not go through deliver)
  - logic/NotificationsViewModel.kt: NoticeRow(title, body, time). Time = like paintNotices: today -> time of day in the selected location's clock (PrayerUi.clock, e.g. "দুপুর ১২:৫০"), another day -> "d/m" in Bengali digits (device date, no year)
  - ui/screens/NotificationsScreen.kt: list of rows (SettingRow with bell icon, onClick = null, value = time), "সব মুছুন" pill button (HTML .btn) 12 below the list; empty state (bell icon, "কোনো নতুন নোটিফিকেশন নেই", "নামাজের অ্যালার্ট এখানে দেখা যাবে") without the button
  - Measured the HTML in headless Chromium at 390px: rows 76 (last 75), list starts 8 below the header, button 44 high and 12 below the list; empty block starts right under the header, 143.2 high (padding 18, icon 44 + 8, p 25.6 + 4, small 14 in a 25.6 line box). The screen uses these numbers
  - AppNav: route "notifications" implemented (NotificationsViewModel in AppNav), strings.xml: title_notifications, nt_empty, nt_empty_sub, nt_clear
  - Step 8 audit (fixed): the time text was worked out once, so after midnight an old alert still showed a clock time instead of "d/m". The page now asks for a refresh every time it opens (HTML repaints on every show)
  - Checked: braces/parentheses balanced in all 43 Kotlin files, strings.xml and manifest parse. NOT compiled (no toolchain)

- Step 9 (this zip): Quran page (#quran), list part only
  - logic/QuranIndex.kt (generated): SURAH_EN, SURAH_AR, Bengali names (HTML sbn()), SURAH_AYAHS, JUZ_START, MADANI, read from the HTML page's own globals in headless Chromium. The Quran text is NOT in the app yet (reader step needs QURAN_DATA = 114 surahs of [arabic, bengali], HTML lines 5754-12219, to be exported to an asset)
  - logic/QuranSearch.kt: QuranTab, QuranRow, QuranUiState; QuranText (bnQ, bnN, normLat, normAr ported); QuranList.build() = HTML quranRows() for Surah / Juz / Bookmarks. Checked against the HTML in Chromium: 30 tab + query combinations (Juz and Bookmarks, 15 queries each incl. Bengali, digits, "para 3", no match, empty) give the same rows as the HTML (compared with a Python port of the same algorithm; the Kotlin itself is NOT compiled)
  - logic/BookmarkStore.kt: READ side of `ic:bm` (saved ayahs, newest first, invalid entries dropped). Writing / dua entries come with the reader / Bookmarks steps
  - logic/QuranViewModel.kt (activity scope): tab + search text survive page changes; open(s, a) = HTML openSurah (clears the box, remembers `back` = qBack, sets `reader`); restoreSearch(); startFromHome(tab, q, focus) = HTML homeQ; consumeFocus()
  - ui/components/Banner.kt: BannerSurface = the shared `.banner` (Adhan now uses it, same pixels); optional `art` layer
  - ui/components/NumRows.kt: NumRow = `.item.tap` with the 40px `.num` circle, title / sub, optional Arabic name, chevron (surah, juz, saved-ayah rows; reuse for Bookmarks and Duas)
  - ui/screens/QuranScreen.kt: hero banner (mosque art drawn with Compose paths from the SVG, gold gradient title), search bar (gold pill, focus halo, round search button), 4 pills (scroll sideways), list, note. Home search / chips open it with the tab (and the cursor for the "ayah" chip)
  - Measured the HTML in headless Chromium at 390px: banner 119.3 high 8 below the header, 12 gap, search bar 42 + 14, pills 40 + 12, rows 76 (last 75), note 12 below the list, 20 bottom. Rows: num 40, title 18/500, sub 16, Arabic 22/600 (Naskh), chevron 21 in --muted-2
  - AppNav: route "quran" implemented; Home onSearch / onSearchTab wired; a surah / juz / ayah row stores the target and opens "quranread" (still a TODO page)
  - Checked: braces/parentheses balanced in all 50 Kotlin files, strings.xml parses. NOT compiled (no toolchain)

- Step 10a (this zip): Quran text asset + loader ONLY (no UI change)
  - app/src/main/assets/quran.json: QURAN_DATA exported from the HTML (lines 5754-12219) with node: 114 surahs, 6236 ayahs, every ayah = [arabic, bengali], real UTF-8 (3.5 MB). Checked: every surah's ayah count equals QuranIndex.AYAHS, no empty or non-string entry. The HTML data has NO transliteration (only 2 entries per ayah)
  - logic/QuranData.kt: `QuranData.load(context)` (suspend, IO thread, reads once, then cached), `loadBlocking` (background thread only), `cached()` (null until loaded). `Data`: arabic(s, a), bengali(s, a), has(s, a), index(s, a), arabicAt(i), bengaliAt(i), surahAt(i), ayahAt(i), total. Numbers are 1-based (same as QuranIndex.AYAHS[s - 1], ReaderTarget, Bookmark). The loader checks the file against QuranIndex.AYAHS and throws IllegalStateException with a clear message if they differ
  - Checked: index / surahAt / ayahAt / has logic ported to Python and run over all 6236 ayahs (0 mismatches); brackets balanced. Kotlin itself NOT compiled
  - Moved to 10b: the search index (HTML fb / fbn / skAr / skBn / skLat / build()). It is defined by the search algorithm, so it is written together with SX and checked against it
  - TOPICSX data is not exported yet (10c)

- Step 10b-1 (this zip, step 1 of 6 for the rest of the Quran page): search index + name matching ONLY (no UI change)
  - logic/SxData.kt (generated from HTML lines 15295-15488, never hand-edit): NW, JN, SAJ, FAM, AM, BM, LM tables as \u escapes
  - logic/QuranSearchIndex.kt: SxText (fb0, fb, fbn, skAr, skBn, skLat, cz, qsk), SxIndex (HTML IDX = build(): ar / bf / sk per ayah, ser, range = rangeList, built on IO via SxIndex.load), SxNames (snk, findSurahs = find, resolve; 0-based surah index), SxHighlight.hl (structured pieces, not HTML: SxHl(cutStart, pieces, cutEnd)), SxJuz.surahs
  - QuranViewModel: builds the index in the background at start (init), errors go to Log, not swallowed silently
  - Checked against the HTML in headless Chromium (functions exposed from a patched copy of the page): 6097 texts (all surah names in EN / AR / BN, prefixes, spellings, ZWJ / nukta / no-break-space variants, 400 sampled Quran words, 300 sampled ayahs) through fb, fbn, skAr, skBn, skLat, qsk, cz, findSurahs, resolve; the whole index (6236 ayahs: ar, bf, sk); all 114 surah keys; juzSurahs x30; rangeList edge cases; 60 hl() cases. A Python mirror of the Kotlin gave ALL MATCH (tools/ has both scripts). Kotlin itself NOT compiled (no toolchain)
  - JS vs Kotlin differences handled: JS `\s` is wider than Java `\s` (SxText.WS), JS `$` = very end (`\z`), `a2 || a1` (0 counts as missing) in range()
  - QuranIndex.BN equals the HTML sbn() for all 114 surahs (checked)

- Step 10b-2 + 10b-3a (this zip): ARABIC text search added (isAr branch, checked vs HTML on 3 queries). Still missing: Bengali + transliteration search. Step 10b-2 (step 2 of 6): SX.run part A (query understanding) + Surah-pill result sections
  - logic/QuranSearchRun.kt: SxItem / SxSearch.run (random, today, last read, bookmark, sajdah, makki/madani, biggest/smallest, first/last surah, FAM, "N ayahs", "ayah N", para/juz number + name, surah number, 2:255 / "সূরা বাকারা ২৫৫" / ranges / "last N", surah-name matches) + SxSearch.more (আরও দেখান) + SxRows (display texts). Keeps HTML state (LIM, lastQ, surahHit)
  - logic/LastReadStore.kt: read side of ic:last (reader step writes it). QuranViewModel: Surah pill + text -> SxSearch; more(type)
  - QuranScreen: group titles, surah/juz rows, ayah rows (Arabic + translation), "আরও দেখান" pill
  - FIXED a real compile error from 10b-1: QuranSearchIndex.kt used SxText.normAr (does not exist) -> QuranText.normAr
  - Checked with the REAL Kotlin compiler (2.0.21 jar inside Gradle; android stubs): logic files compile. Compared with the HTML in Chromium on a sample (~390 queries): rows match; only the number circle differs in my raw test (Latin vs Bengali digits = page display layer, the app shows Bengali digits). Full corpus run NOT done
  - Deviation: "ayah 0" gives no result (HTML throws). Text search (step 3) not yet: a word query shows surah matches only

- Step 12 (Audio page, Part 1 + Part 2A, this zip): Quran Audio (#audio), HTML js/14-quran-audio.js + CSS "Quran audio page"
  - Part 1: logic/QuranAudio.kt (app-wide engine on MediaPlayer: reciter / surah state + saving, mp3quran API lookup, address list with fallback server, play / pause, previous / next, repeat, seek, auto-advance, retry on error, one sound at a time with the adhan), logic/AudioReciters.kt, logic/AudioViewModel.kt, ui/screens/AudioScreen.kt (hero picture with 3 invisible buttons, reciter card, surah list "See All"), res/drawable/aq_hero.webp
  - Part 2A: green player bar (title, seek bar with drag, previous / play-pause with loading ring / next / repeat), the length of every row (logic/AudioDurations.kt: rows ask while visible, 2 at a time, saved), engine support for speed / shuffle / favorites / bookmark (state, saving, functions; buttons come in 2B)
  - Touched shared files: AppNav (route "audio"), AppIcons (Aq* icons), IconBuilder (aqWaveIcon), AdhanPlayer (QuranAudio.pause() when an adhan starts), strings.xml (Quran Audio block)
  - NOT compiled and NOT run here (no Kotlin toolchain in this session): build in Android Studio and send me any errors
  - Left: Part 2B = Home player (wave seek, heart, bookmark, shuffle, speed buttons + toasts, HomeUiState player fields), audio focus, background service + notification (MediaSession), retry when the network is back (HTML `online`)

## Next (start here)
The rest of the Quran page, 6 steps (one zip each):
1. DONE (10b-1): search index + name matching
2. DONE (10b-2): SX.run part A, query understanding: surah / ayah (2:255, "সূরা বাকারা ২৫৫") / para / range / sajdah / famous ayahs (FAM) -> Kotlin result model + the Surah-pill UI sections ("সূরা · N", "আয়াত", "পারা"), "আরও দেখান" (HTML run lines 15791-~16100, LIM, SX.more)
3. 10b-3: SX.run part B, text search: Arabic / Bengali / transliteration matching, fuzzyAlts + lev, synonyms (synBuild), trans hint, highlight in the UI (SxHighlight is ready)
4. DONE (10c-1): TOPICSX ("এটা কি খুঁজছেন" cards, topicQ), data in assets/topics.json
5. DONE (10c-2): Words tab (SX.words / wordRows / setW, wk tap -> back to the Surah pill with the word)
6. DONE (11): Reader (#quranread): renderReader, ayahRows / ayahRow (last-read flag, tafsir toggle, bookmark), prev / next, qBack + scroll restore, bookmark WRITE (bmToggle), last-read (ic:last); tafsir needs TAFSIR_GZ exported to an asset
Then: profile, qibla, mosque, dua, duaread, tasbeeh, zakat, zakatresult, zakathistory (see AllRoutes in AppNav.kt). Bookmarks page is DONE (Step 14); its dua rows come with the Dua pages.

- Step 10b-3c (this zip): the rest of SX.run part B (text search)
  - logic/SxSyn.kt (GENERATED from HTML SYNG, 205 groups, lines 16234-16438; regenerate, never hand-edit)
  - logic/SxFuzzy.kt: SxSynonyms = synBuild (SYNM / ENM), en() (SX.en), lev(), fuzzyAlts(), trans()
  - QuranSearchRun.kt: Bengali ranked search now uses alts (synonym words, weight 0.9 / 0.81), close words for typos (note line "... অনুবাদে পাওয়া যায়নি, কাছাকাছি শব্দে খোঁজা হয়েছে: ..."), trans(skBn) when nothing is found and no surah name matched, and the Latin branch (trans(skLat), "al / a l / ul" prefix retry). New SxItem.Note / SxRow.Note
  - QuranSearchIndex.kt: SxIndex.vocab (VOC / VOCK) and SxIndex.skc (I.skc) are lazy and warmed in the background by SxIndex.load
  - QuranViewModel: the text goes through SxSynonyms.en() before run(), like quranRows (rq = SX.en(input))
  - QuranScreen: Note row (.muted-pad: 16 / 1.6, padding 2 6 8)
  - NOT compiled and NOT compared with the browser here (no Kotlin compiler); checked by reading, bracket balance and by following the HTML line by line
  - Left for later: TOPICSX cards (10c-1), Words tab (10c-2), Reader (11); SX.run(rq, true) (topic mode) is not needed until 10c-1

- Step 10c-1 (this zip): topic cards (HTML MODULE topic-search, lines 19483-19800, + topicQ 16656 + the TOPICSX part of quranRows 16664-16684)
  - assets/topics.json: GENERATED by tools/export_topics.js (AHKAM, PURPOSE, FINE, AL, MAP, QALIAS, STOP, SUF, GEN). Regenerate, never hand-edit: `node tools/export_topics.js qibla_master_prototype3.html app/src/main/assets/topics.json`
  - logic/SxTopics.kt: nz, sc / d1 / sub, build (loaded in the background), html() -> SxTopicItem list, topicQ, rows()
  - QuranSearchRun.kt: run(raw, env, noPart) = HTML run(raw, true) (no "partial match" list and no sound fallback in the Bengali branch); new SxRow types TopicSug / TopicHead / TopicSub / TopicMore. The ayah rows of a topic reuse SxRow.Item (same number-circle row)
  - QuranViewModel: after run(), if the topic conditions hold (1-2 words, no digits, result does not start with a "পারা" block) the topic cards go above the normal result, and run() is called again with noPart = true, exactly like quranRows. suggest(name) = tap on a suggestion button; topicMore(key) = "আরও দেখুন" of a topic (+20)
  - QuranScreen: TopicSug (wrapping buttons), TopicHead, TopicSub, TopicMore rows (CSS .tp-sug / .tp-h / .tp-sub / .tp-more)
  - tools/topics_expected.js runs the HTML topic module in node and prints the topics + ayah refs for a query: compare with the app. Reference results (HTML): "সুদ" -> topic "সুদ-ব্যবসা" 13 picked + 71 auto, first ayahs 2:275 2:276 2:278 2:279 2:280 2:282 2:283 3:130 4:29 6:152 ...; "তওবা" -> only the "আরও নির্দিষ্ট করে লিখুন:" buttons; "ফেরাউন" -> "মূসা ও ফেরাউনের ঘটনা" 206 ayahs first
  - NOT compiled and NOT compared with the browser here (no Kotlin compiler); checked by reading, bracket balance, and by checking every Bengali string against the HTML
  - Left for later: Words tab (10c-2), Reader (11)

- Step 10c-2 (this zip): Words pill (HTML js/09-quran.js 16525-16641 words / wordRows / setW / more, 16664-16668, click handler 16954-16984)
  - logic/SxWords.kt: word index built once in the background (Arabic key = normAr, Bengali key = fb; count + number of ayahs), the 4 sorted lists made at build time (Collator), SxWords.Search = wType / wSort / LIM.w / LIM._wq / LIM._wk, view(q) -> WordsView
  - QuranViewModel: compute() for the Word pill; setWordType / setWordSort / wordsMore / pickWord (tap on a word = search box gets the word, pill goes back to Surah, like the HTML)
  - QuranScreen: WordsBlock (pills row, count line, rows, "আরও দেখান"); NumRow got `arabicTitle` for the big Arabic word (b.ar-xl: 22sp Naskh, RTL)
  - NOT compiled and NOT compared with the browser here; Bengali strings checked against the HTML
  - Left: Reader (step 11)

- Step 11 (this zip): Quran reader (#quranread) — last step of the Quran page
  - ui/screens/ReaderScreen.kt: surah card (gradient, star pattern, gold glow, bismillah except surah 1 and 9), prev / all surahs / next (top and bottom), LazyColumn of ayahs (number star, Arabic, divider, translation, tafsir box, flag / tafsir / bookmark buttons), toasts, scroll to the target ayah (centred). Layout numbers measured in headless Chromium at 390px
  - logic/ReaderState.kt (new), logic/TafsirData.kt (new), assets/tafsir/1..114.bin (tools/export_tafsir.py; 6236 entries checked against QuranIndex)
  - logic/QuranViewModel.kt: reader state, open / openLast / step, bookmark, last read, tafsir, onRoute (HTML hooks: search + scroll restore, back button label)
  - BookmarkStore: write side (toggleAyah, keeps dua entries). LastReadStore: write + flow
  - AppNav: route "quranread", Home "শেষ পড়া" card wired (label + tap), QuranScreen reports / restores its scroll position
  - Checked: logic files compiled with kotlinc 2.0.21 (android / org.json / lifecycle stubs) and 142 behaviour checks passed (navigation, search restore, bookmarks, last read, tafsir of all 114 surahs). UI files: no syntax errors from the compiler, but NOT type-checked or run (no Compose / Android SDK here)

## Known gaps (Step 11)
- Build in Android Studio and send me any errors. Test: open 2:255 from a search (ayah in the middle), "সার্চে ফিরুন" (search + position back), prev / next, flag -> Home card, bookmark -> Quran "বুকমার্ক" pill, tafsir
- Home card shows the Bengali surah name and digits; the HTML shows "সূরা An-Nas · আয়াত 2" (untranslated name)
- Returning to the reader from another page (back button) keeps the scroll position and open tafsir; the HTML jumps to the top
- The list background gradient (cream -> tint) is divided evenly over the rows, not by pixel height
- Tafsir load error text has no "browser" sentence (Android)
- After Android kills the app in the background, the reader reopens at surah 1 (HTML reload does the same)
- Opening a saved ayah from the Bookmarks page ("← বুকমার্কে ফিরুন") belongs to the Bookmarks step. quranread from the Profile page (opens last read) belongs to the Profile step: call QuranViewModel.openLast()

## Known gaps (Step 10c-2)
- Step 10c-2: Kotlin NOT compiled here; build in Android Studio and send me any errors. Test: open the Words pill (Arabic list, "বেশি আগে"), switch to বাংলা শব্দ and বর্ণানুক্রম, type "আল্লাহ" (switches to Bengali by itself) and an Arabic word (switches to Arabic), "আরও দেখান", tap a word (goes to the Surah pill and searches it)
- Step 10c-2: the number circle shows Bengali digits (the HTML writes Latin `i + 1` here; I kept it the same as the other lists, change if your screenshot shows Latin)
- Step 10c-2: sort order uses Collator (ar / bn / English for ties); the HTML uses the browser localeCompare, so a few equal-count words may be in a different order
- Step 10c-2: until the word list is built (a moment after the app opens) the Words pill is empty; it fills by itself
- Step 10c-2: the Arabic word title uses line height 1.3 like the HTML; if marks are cut off on a real device, raise it

## Known gaps (Step 10c-1)
- Step 10c-1: Kotlin NOT compiled here; build in Android Studio and send me any errors. Please test: "সুদ", "নামাজ", "তওবা" (only buttons), "শাস্তি" (buttons), "ফেরাউন" (topics + "আরও দেখুন"), "ইব্রাহীম" (QALIAS), "নবীদের ইতিহাস মূসা" (topicQ), "সূরা বাকারা" and "পারা ৩" (no topic cards)
- Step 10c-1: topic matching runs on the main thread on every keystroke (loops over ~1500 topics, like the HTML); if typing feels slow, move compute() to a background dispatcher together with the fuzzy search
- Step 10c-1: until topics.json is loaded in the background (first moments after opening the app) the topic cards are simply left out; the result refreshes when they are ready
- Step 10c-1: the topic header `.tp-h` uses bottom alignment instead of the CSS text baseline; check the two texts line up on a real screen

## Known gaps (Step 9)
- Step 9: Kotlin NOT compiled here (no toolchain); build in Android Studio and send me any errors
- Step 9: Surah pill with text is an INTERIM name filter (+ "2:255" row). The HTML sends it to the smart search (SX), whose results look different (groups "সূরা · N", "আয়াত", "পারা", topic cards). "আয়াতে যান" (sub of the jump row) is my wording
- Step 9: Words pill shows a "TODO" text
- Step 9: the voice-search mic button (floating on this page in the HTML) is not built; Home's mic is also still a no-op
- Step 9: scroll position of the list is not restored after coming back from the reader (HTML qBack.y); the search text and pill are (restoreSearch)
- Step 9: tapping the whole Home search card does not open the Quran page (HTML homeQ on card tap + focus); only the search key and the chips do
- Step 9: hero title size uses the screen width in dp (clamp 26..30 of 7.4vw); under Font Size zoom the CSS vw is not zoomed, same here
- Step 9: the search runs on every keystroke (HTML waits 120 ms); the list is only 114 rows so this is cheap

## Known gaps (Step 8)
- Step 8: Kotlin NOT compiled here (no toolchain); build in Android Studio and send me any errors
- Step 8: date "d/m" and the time use Bengali digits ("২২/১১"); the HTML leaves Latin digits there (same decision as "১০ মিনিট")
- Step 8: the stored title/body are the Bengali texts at the time of the alert; they are not re-translated later
- Step 8: the HTML clears the inbox with no confirmation; same here. Tapping a notification still just opens the app (no deep link yet)
- Step 8: the inbox is also included in Android auto-backup (small SharedPreferences file "notice_inbox")

## Known gaps
- Kotlin was NOT compiled here (no toolchain): build once in Android Studio and send me any errors
- Fonts must be added manually (see DECISIONS.md)
- Version text "সংস্করণ ১.০.০" uses Bengali digits (HTML regex leaves it to later digit conversion; check against your screenshot)
- Method names other than Karachi stay English (the HTML has no Bengali for them)
- Long English method names (e.g. "Egyptian General Authority") squeeze the row title, same as the HTML
- Verify on device: Settings row heights, zoom on small/large, toast position
- Audit: logic files (PrayerTimes, BnFormat, PrayerUiState) were compiled with kotlinc and run; UI/Android files were reviewed by reading only
- Status bar icons are always light (the header is always green), set in MainActivity
- The Adhan row subtitle "অ্যাপ খোলা থাকলে..." is still the HTML text, but alerts now also fire with the app closed (Step 7): change the text when you decide the wording
- Notification small icon is android.R.drawable.ic_popup_reminder (placeholder), replace with the app icon
- "10 মিনিট": the HTML shows Latin "10" here (regex leaves the digits); we show Bengali digits "১০"
- Vibrate subtitle when the device has no vibrator: HTML text has no Bengali, I wrote "এই ডিভাইসে সমর্থিত নয়"
- CHECK Home/Prayer: they use line-height 1.65 for body text; the browser measures 1.75 for Bengali body text. Not changed in this step (one page at a time)
- Step 6 gaps: Kotlin NOT compiled here (no toolchain); build in Android Studio and send me any errors
- Sound uses the media volume (USAGE_MEDIA), like the HTML audio element. No audio focus request yet (other music is not paused or ducked). Decide with Step 7 whether prayer-time alerts should use the alarm stream
- The built-in tones (about 3 s) cannot be stopped with the Stop bar and do not show it: same as the HTML (only the own file shows it). They are cut when another sound starts
- File chooser: the HTML trusts `file.type`. Android providers label real audio as application/ogg, application/octet-stream or video/mp4, so for those (and unknown types) the saved file is checked for an audio track instead. A wrong file type still gives the "choose an audio file" toast
- "Saved audio file" subtitle (shown when the file name is unknown) has no Bengali in the HTML; I wrote "সংরক্ষিত অডিও ফাইল". The file name is shown as is (no Bengali digit conversion)
- The chosen file is copied into the app (up to 15 MB) and is included in Android auto-backup unless you turn that off
- Test Alert notification small icon is still the placeholder android.R.drawable.ic_popup_reminder
- Step 7 gaps: Kotlin NOT compiled here (no toolchain); build in Android Studio and send me any errors
- Step 7: the alert is not stored in an inbox yet (HTML addNotice) -> Step 8. Tapping a notification opens the app (HTML opened #prayer); deep link to the Prayer page not done
- Step 7: without "Alarms & reminders" permission (Android 12+) the alarm is inexact and can be late by minutes; if it is 3+ minutes late only the "missed" notification shows (no adhan)
- Step 7: the adhan uses the ALARM volume (and plays through Do Not Disturb, like an alarm clock). If the alarm volume is 0 nothing is heard. Say if you prefer the media volume
- Step 7: on Android 15+ some phones' battery savers can still kill the app; nothing more can be done in code. Test on a real device: alert in 2 minutes, screen off, app swiped away
- Step 7: SCHEDULE_EXACT_ALARM needs the person's OK on Android 14+ (card on the Adhan page). USE_EXACT_ALARM would be automatic but Google Play only allows it for alarm / calendar apps
- Step 7 audit (fixed): (1) reschedule() used a second clock read, so an alert falling between the two reads was neither handled nor scheduled: it now gets the same `now`; (2) AlertReceiver did a blocking DataStore read on the main thread: now goAsync() + background thread; (3) AdhanService could crash if the foreground start was refused: now caught, service ends; (4) a second alert while one plays leaked the first audio-focus request: abandoned first
- Step 7 audit (open): Android 8-11 (and any phone without the exact-alarm permission) limit "allow while idle" alarms to about one per 9 minutes in Doze; with the 5-minute reminder the adhan alarm may come 3+ min late and show the "missed" text instead of playing. Android 12+ with the permission has a much larger quota. Option: setAlarmClock for the adhan only (always on time, but a permanent alarm icon in the status bar)
- Step 7 audit (open): if the person revokes the exact-alarm permission or force-stops the app, Android removes the alarm and nothing sets it again until the app is opened (no broadcast for this). Same after "force stop"
- Step 7 audit (open): an alert is marked as handled even if notifications are blocked at that moment (HTML does the same); the sound still plays, the notification is lost
- Step 7 audit 2 (tested with a Python port of PT + PrayerCalc + AlertPlanner + AlertFired + process loop, fake clock; Kotlin itself still NOT compiled): 5-day runs with lead 5/10/30 (every prayer exactly one adhan, every reminder exactly one, no misses, no duplicates); late alarms 0-10 min; 200 random runs with settings changes at random times and at event instant +-1 ms; phone off across a prayer; clock-read race. All invariants hold after the fixes below
- Step 7 audit 2 (fixed): (5) handled-id contained the prayer time, so changing method / Asr / location within the hour after a prayer fired that prayer a second time ("missed"): id is now epoch day + a/r + prayer (like HTML `fired` per day); (6) turning Adhan on (or any settings change) 20 min after a prayer showed a false "adhan did not play" notification: the missed notification is now only for a really missed alert (HTML `gap`), see DECISIONS
- Step 7 audit 2 (open): if the sound service starts but playing then fails, the notification was already posted as silent: no sound at all. Rare (file unreadable and the chime fallback fails too)

- Step 10b-3c: Kotlin NOT compiled here; build in Android Studio and send me any errors. Please also type a few test searches and compare with the HTML: "সুদ", "interest", "namaz" (en -> Bengali), a typo like "মাগফিরত", "ar rahman", "bismillah", "আল্লাহ রহমান"
- Step 10b-3c: fuzzyAlts runs on the main thread (loop over the vocabulary, every keystroke, like the HTML); if typing feels slow, move run() to a background dispatcher

## Quran page audit (after step 11)
- Search compared HTML (Chromium) vs Kotlin logic, 2295 queries on the four pills ("random" queries not compared): 2291 equal.
  4 differ only in the Words alphabetical order (desktop Java Collator here; not checked on an Android device).
- Fixed: muted text weight 500 (row sub line, translation, empty, count, note), row chevron --g-t, topic title 600,
  mosque art removed from the Quran banner (not visible in the HTML).
- Still open: 120 ms search debounce, Home search card tap, voice search button, ayah row press highlight and 1px bottom,
  topic title baseline alignment, stale comments in QuranSearch.kt / QuranSearchRun.kt, reader text comparison.
- UI is not compiled or run.

- Step 27: voice search built (HTML vsFab / vsSheet). New: logic/VoiceSearch.kt (VoiceQuery.candidates = HTML candidates(); VoiceController = Android SpeechRecognizer, bn-BD / ar-SA, 450 ms after the final result), ui/components/VoiceSearchSheet.kt (floating mic + bottom sheet), QuranViewModel.voiceSearch (HTML runSearch), AppNav wiring (mic shown on quran / bookmarks / profile; Home mic opens the sheet), RECORD_AUDIO + <queries> RecognitionService in the manifest, vs_* strings. Kotlin NOT compiled. Not ported: the HTML browser-history entry for the sheet (ModalBottomSheet closes on Back by itself), the max-height 560px compact layout, prefers-reduced-motion.
- Step 28: own notification icon (res/drawable/ic_notification.xml, used in AdhanService / Notifications / AudioPage); Home search card tap opens the Quran search with the cursor in the box (HTML "whole card tap"). Kotlin NOT compiled.
- Step 29: font files were missing from res/font, so Type.kt now uses the system fonts (FontFamily.Serif / SansSerif / Default); the exact-font block is kept commented in Type.kt for when the 3 .ttf files are added. Kotlin NOT compiled.
- Step 31 (review of audited zip): kept all audit fixes; added on top: QiblaScreen Float*TextUnit compile error (unitSp * 11f), TextMeasurer cache 16, cached tick Paths; QiblaViewModel rotation-vector >4 values guard. Kotlin NOT compiled.

## Qibla audit fixes (round 4)
- QiblaViewModel.kt: compass repaint throttle uses SystemClock.elapsedRealtime() (a backward wall-clock change no longer freezes the compass).
- QiblaScreen.kt: after the location permission is denied for good, the enable button opens the app's Settings page (saved-location Qibla still shown). Kotlin NOT compiled.

## Qibla audit fixes (round 5: items 3-12)
- Perf: DirectionCard / GuidePill / CenterReadout / CompassDial now take only the fields they show, so the ~30 Hz heading ticks no longer recompose them; build() caches plain strings and the direction names (cache cleared in attach()); dial paths, brushes, dash effect, Kaaba polygons and text styles are built once.
- Contrast: guide pill uses a dark scrim (BlackA35), the coordinates row a dark strip (BlackA28), labels WhiteA92, calibrate pill BlackA25. DEVIATION from the HTML look, on purpose (WCAG).
- Sensor: rotation vector is used only when a magnetometer exists; detach() drops the stale heading / low-accuracy flag so the 5 s "no reading" check works after resume; accuracy <= LOW also covers NO_CONTACT.
- A11y: dial description now carries heading, direction and Qibla value; calibrate button min height 48 dp.
- Text: dial numbers in Bengali digits; coordinates use the Bengali direction letters (qb_card_*); qb_acc_check no longer mentions a motion permission.
- Display: the screen passes view.display.displayId (QiblaActions.onDisplay -> QiblaViewModel.setDisplay) instead of always DEFAULT_DISPLAY.
- Flat/upright heading logic checked numerically for all 4 display rotations (0 mismatches); code unchanged, comment added.
- Kotlin NOT compiled.

## Audit fixes (Nov 2026)
- Main-thread `runBlocking` removed from 8 ViewModel initial values: `SettingsRepository.prayerNow()/alertsNow()/appNow()` read a snapshot kept by `keepSnapshot()` (started in IslamicSangiApp). Until the first read finishes they return defaults and the ViewModel's own flow corrects them. The receiver path (AlertHandler) still uses runBlocking, on its own thread with an 8 s timeout.
- `collectAsState()` -> `collectAsStateWithLifecycle()` (35 places).
- QuranScreen.kt split: QuranScreen.kt (UI), QuranSearchEngine.kt (search / index / words / topics), QuranReader.kt (reader state + QuranViewModel). AudioScreen.kt split: AudioScreen.kt (UI), QuranAudio.kt (engine + state), QuranAudioService.kt, AudioViewModel.kt, AudioDurations.kt, AudioReciters.kt. Same package, so imports elsewhere and the manifest service name are unchanged.
- Unused imports removed project-wide. Not compiled here: build in Android Studio and send any errors.

## English Quran content
- Added the English translation (quran.json 3rd field) and tafsir (assets/tafsir_en/), shown in English mode in the reader and in search / topic rows. English translation search not built. Kotlin NOT compiled.
- English translation search + English word list added (this replaces "English translation search not built"). Search sources compiled and run on a JVM with Android stand-ins; the app / Compose UI is NOT built.

## Language
- Default language by country (logic/DefaultLang.kt). English mode: no Bengali topic cards, English voice search, English names of famous ayahs, no Bengali word list. App not built.
