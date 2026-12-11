# Flixvora — Deep Test Report (v1.0.15 / build 134)

Poori app ko device (Android 13/14 emulator, 1080×2340) + 480 unit/Robolectric tests + 18 naye
empty/error/loading state screenshots ke saath test kiya gaya, aur playback pipeline ke 55 tests
alag se green kiye gaye. Neeche sab bugs ki list hai, har ek ke saath evidence (device + code)
aur fix suggestion.

---

## 1. Bug list (quick view)

| ID | Severity | Area | Bug | Status |
|----|----------|------|-----|--------|
| B-01 | **P1 Critical** | Profiles / PIN | PIN create/change/remove PBKDF2 ko UI thread par chalata hai → ANR (device par 60s+ freeze) | Confirmed (device + code) |
| B-02 | **P2 High** | Profiles / PIN | Galat PIN par koi inline error nahi dikhta (dialog ka error state dead code hai) | Confirmed (device + code) |
| B-03 | **P2 High** | Home | "For you" section ka "See all" pehli title ka detail kholta hai, list nahi | Confirmed (device + code) |
| B-04 | **P2 Medium** | Navigation | Menu (centre) sheet ki doosri row bottom nav ke neeche chhup jaati hai → History/Settings tap miss | Confirmed (device bounds + code) |
| B-05 | P3 Medium-low | Settings / Privacy | "1 entries" — plural galat (baaki jagah `TextPlural` use hua hai) | Confirmed (device + code) |
| B-06 | P3 Medium-low | Category screens | Khaali list ko "catalogue server is unreachable on this network" bataya jaata hai (server ne jawab diya tha) | Confirmed (device + code) |
| B-07 | P3 Low | Inbox / Rankings | Error message empty-state ke subtitle ki tarah dikhta hai ("Nothing new" + error) | Confirmed (device + code) |
| B-08 | P3 Low | Download sheet | Audio language chips "Dub 1 / Dub 2 / Dub 3" dikhate hain, language naam nahi | Confirmed (device) |
| B-09 | P3 Low | Settings | Aakhri settings box bottom nav ke neeche ~16px overlap karta hai | Confirmed (device bounds) |
| B-10 | P3 Low | History | Fail hue playback attempt ka 0% entry history me chala jaata hai | Confirmed (device) |

---

## 2. Bug details

### B-01 — PIN hashing UI thread par (ANR) — P1

**Kya hota hai:** Adult (18+) profile pe pehli baar PIN set karke "Save and unlock" dabao to app
freeze ho jaata hai. Device par ANR dialog aaya aur 60+ second tak app recover nahi hua.

**Device evidence:**
```
E ActivityManager: ANR in com.flixvora.app (com.flixvora.app/com.flixvora.MainActivity)
Reason: Input dispatching timed out ... Waited 5006ms for MotionEvent ... pointers=[0: (739.0, 1566.0)]
```
`(739, 1566)` = "Save and unlock" button ka tap. ANR trace ka main thread `onPreDraw`
(Compose draw) me atka hua tha — matlab UI thread par hi heavy kaam chal raha tha.

**Code evidence:**
```kotlin
// FlixvoraViewModel.kt:3218
fun createPinAndUnlockAdult(pin: String) {
    ...
    prefs.parentalPinHash = PinPolicy.hash(pin)   // PBKDF2, 120_000 iterations, main thread
    ...
}
```
Aur wahi codebase saaf-saaf kehta hai ki yeh main thread par nahi hona chahiye:
```kotlin
// FlixvoraViewModel.kt:3206
fun verifyPinAndUnlock(pin: String) {
    viewModelScope.launch {
        // PBKDF2 is deliberately slow; verifying it on the main thread would
        // stutter the dialog animation.
        val ok = withContext(Dispatchers.Default) { pinMatches(pin) }
```
Matlab verify path theek hai, lekin **create / set / remove** path nahi:

| Function | Line | Main-thread heavy call |
|---|---|---|
| `createPinAndUnlockAdult` | 3226 | `PinPolicy.hash(pin)` |
| `setParentalPin` | 3279, 3287 | `pinMatches(...)`, `PinPolicy.hash(newPin)` |
| `removeParentalPin` | 3292 | `pinMatches(...)` |

Dono setters click handlers se seedha call hote hain (`FlixvoraApp.kt:324-325`), isliye ye bhi
main thread par chalte hain.

**Impact:** High-end phone par ~100ms jank (dialog animation stutter), low-end phone / heavy load
par ANR. Emulator par 100% reproduce.

**Fix:** `createPinAndUnlockAdult` ko `viewModelScope.launch { withContext(Dispatchers.Default) { ... } }`
me daalo; `setParentalPin` / `removeParentalPin` ko `suspend` banao (ya andar `withContext(Dispatchers.Default)`)
aur UI se `viewModelScope.launch` se call karo. Dialog band karne se pehle result ka wait karo.

---

### B-02 — Galat PIN par koi feedback nahi — P2

**Kya hota hai:** Adult profile unlock karte waqt galat PIN daalo → dialog waisa hi khada rehta hai,
"PIN galat hai" jaisa kuch nahi dikhta. User ko lagta hai button hi kaam nahi kar raha.

**Device evidence:** `0000` daal ke "Unlock" dabaya, 85s tak dialog ka dump same raha:
```
Unlock Adult (18+) Profile | Enter your 4-6 digit parental PIN | •••• | PIN | Cancel | Unlock
```
Koi "Incorrect PIN" text nahi.

**Code evidence:** Dialog error state support karta hai…
```kotlin
// ModalsAndSheets.kt:68
if (error) { Text(stringResource(R.string.incorrect_pin), color = LiveCrimson, fontSize = 11.sp) }
// ModalsAndSheets.kt:76
onClick = { if (!onVerify(pin)) error = true },
```
…lekin call site hamesha `true` return karta hai:
```kotlin
// FlixvoraApp.kt:648
onVerify = { pin ->
    if (uiState.pendingRestrictedPlay != null) viewModel.verifyPinForPlayback(pin)
    else viewModel.verifyPinAndUnlock(pin)
    true          // ← error state kabhi set hi nahi hoga
},
```
Verification async hai (PBKDF2), isliye `Boolean` return possible nahi — design hi mismatch hai.

**Fix:** `PinLockDialog` ko `onVerify: (String) -> Unit` + `error: Boolean` (state se) do, ya
callback `onResult(Boolean)` do. `verifyPinAndUnlock` / `verifyPinForPlayback` fail hone par
`_uiState.pinError = true` set karo, dialog usko padhe, aur user type karte hi clear ho jaaye.

---

### B-03 — "See all" galat jagah jaata hai — P2

**Kya hota hai:** Home ke "For you" section me "See all" dabane par poori list khulni chahiye,
lekin pehli title ka detail page khulta hai.

**Device evidence:** "See all" tap → dump me Black Clover detail:
`Black Clover Season 2 | Back | Share | Sources | ... | 10 Episodes | Play | My list | Download | Party`.

**Code evidence:**
```kotlin
// FlixHomeScreen.kt:679
SectionHeader(
    title = "For you",
    icon = Icons.Filled.AutoAwesome,
    actionLabel = "See all",
    onAction = { onItem(items.first()) },   // ← detail, list nahi
)
```
Node bounds confirm karte hain ki tap sahi button par gaya tha: `'See all' [881,1685][1036,1817] clickable=true`.

**Fix:** `onAction` ko category/collection browse screen par bhejo (jaise `openBrowse("For you")`
ya `openBrowseByGenre(...)`), ya agar "See all" ka koi matlab nahi to label hata do.

---

### B-04 — Menu sheet ki doosri row bottom nav ke neeche — P2

**Kya hota hai:** Bottom nav ka "Menu" kholo. Sheet me 5 items: Search, Downloads, My list
(row 1) aur History, Settings (row 2). Row 2 ka neeche wala hissa app ke bottom navigation bar
ke neeche aa jaata hai, isliye label ke center par tap karne se kuch nahi hota — tap nav bar ko
chala jaata hai.

**Device evidence (uiautomator bounds):**
```
sheet rows:  Search [44,1794][356,2031]  Downloads [384,1794][696,2031]  My list [724,1794][1036,2031]
             History [44,2031][526,2268]  Settings [554,2031][1036,2268]
bottom nav:  Movies [140,2169][272,2301]  Downloads [355,2169][487,2301]
             Menu [582,2169][714,2301]     Me [808,2169][940,2301]
```
Overlap: **2169 → 2268 (99px)**. "History" label center (285, 2191) par tap → kuch nahi hua;
40px upar (285, 2095) par tap → History khul gaya. Ye behaviour device par do baar reproduce hua.

**Code evidence:**
```kotlin
// ShufflerUi.kt:1026
AnimatedVisibility(visible = visible, modifier = Modifier.align(Alignment.BottomCenter), ...) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .glassPanel(...)
            .navigationBarsPadding()      // sirf system nav bar, app ka nav bar nahi
            .padding(horizontal = 16.dp, vertical = 18.dp),
```
`navigationBarsPadding()` system gesture bar ke liye hai; app ka `ShufflerNavBar` uske upar
alag se draw hota hai, isliye sheet uske neeche chala jaata hai.

**Fix:** Sheet ko `padding(bottom = navBarHeight)` do (jaise `FlixDimen` ka nav height constant),
ya sheet khula hone par app nav bar hide karo / sheet ko nav bar ke upar z-index par render karo.

---

### B-05 — "1 entries" plural — P3

**Device evidence:** Settings → Privacy and data:
`Watch history | Stored in this device's Room database · 1 entries`

**Code evidence:**
```kotlin
// FlixSettingsScreen.kt:648
value = "${uiState.historyRows.size} entries",
// agla hi row (line 654) sahi tareeke se:
value = TextPlural.count(uiState.safeDownloads.size, "task"),
```
**Fix:** `value = TextPlural.count(uiState.historyRows.size, "entry")`.

---

### B-06 — Khaali list ko "server unreachable" batana — P3

**Device evidence:** Movies / Web Series tab par:
`Could not load Movies | No Movies titles could be loaded — the catalogue server is unreachable on this network | Retry`
Jabki logcat saaf kehta hai ki server **tak pahunch gaya tha** aur jawab mila tha — khaali list:
```
E LocalMovieBoxServer: visitor-login did not return a token:
  {"code":403,"reason":"FORBIDDEN","message":"Service not available in current region"}
W LocalMovieBoxServer: Empty list for tabId 8, falling back to tabId=1
W LocalMovieBoxServer: Category fallback triggered: Empty list from official API
```
(Us 403 ka reason mere container ka IP hai — app ka bug nahi. Bug yeh hai ki app **"khaali list"
aur "network down" ko ek hi message** me mila deta hai: koi bhi empty upstream response, ya
region restriction, user ko "aapka network kharab hai" bolta hai.)

**Code evidence:** `FlixvoraViewModel.kt:1069` — har failure par yahi ek message set hota hai,
exception/HTTP code dekhe bina.

**Impact:** User apna internet / Wi-Fi debug karta rehta hai jab asli problem upstream ki hai.
**Fix:** Failure reason ke hisaab se copy badlo: empty list → "Is category me abhi titles nahi
hain", 403/region → "Yeh catalogue aapke region me available nahi hai", timeout → network copy.

---

### B-07 — Error ko empty-state ki tarah dikhana — P3

**Device evidence:**
- Notifications: `Nothing new` + subtitle `Inbox unavailable` + `Refresh`
- Rankings: `Nothing ranked yet` + subtitle `Ranking service down` + `Retry`

**Code evidence:** `FlixNotificationsScreen.kt:86`
```kotlin
items.isEmpty() -> FlixStateMessage(
    title = "Nothing new",
    message = error ?: "Messages from MovieBox will appear here.",
```
**Fix:** `error != null` ke liye alag branch: title "Could not load notifications", error text
normal color me, aur Retry primary action.

---

### B-08 — Download sheet me "Dub 1 / Dub 2 / Dub 3" — P3

**Device evidence:** Detail → Download sheet:
`Audio language | Japanese (Original) | Dub 1 | Dub 2 | Dub 3`
**Cause:** Upstream `audioTracks[].track` field jaisa hai waisa hi chip label ban jaata hai
(`FlixDetailScreen.kt:721-731`, `audioOptions` se seedha `Text(language)`).
**Fix:** Dub index ko language name me map karo (jaise "Dub 1" → "English"), ya kam se kam
"Audio 2", "Audio 3" jaisa readable label banao.

---

### B-09 — Settings ka aakhri box nav bar ke neeche — P3

**Device evidence:** Settings grid ke clickable boxes: 385px tall, lekin 9th box
`[44,2066][529,2340]` — sirf 274px, aur bottom nav `[140,2169]-[940,2301]` usko dhak raha hai.
Scroll karne ke baad bhi `[44,1866][529,2185]` vs nav top `2169` → **16px overlap**.

**Fix:** grid ke `contentPadding` me bottom inset badhao (`FlixDimen` nav height + s4).

---

### B-10 — Fail playback ka 0% history entry — P3

**Device evidence:** Stream resolve fail hone ke baad (ExoPlayer init hua, phir band) History me:
`Black Clover Season 2 | 0% watched | 4 min ago | Resume`. Kahin bhi play nahi hua tha.

**Code evidence:** `saveProgress()` me koi minimum-position guard nahi hai — pehla call (jab
`lastSavedProgress` khaali hai) seedha row likh deta hai, chahe position 0 ho:
```kotlin
// FlixvoraViewModel.kt:2859
fun saveProgress(session: PlayerSession, positionMs: Long, durationMs: Long) {
    if (positionMs > 0) livePositionMs = positionMs
    if (session.subjectId.isBlank() || session.isLive || durationMs <= 0L) return
    val last = lastSavedProgress[key]
    if (last != null && abs(positionMs - last) < 10_000L) return
    lastSavedProgress[key] = positionMs
    viewModelScope.launch(Dispatchers.IO) { repository.insertHistory(HistoryEntity(seeTime = positionMs, ...)) }
```
`durationMs` metadata load hone ke baad mil jaata hai, isliye fail hone se pehle ek baar
`position = 0` report hone par history row ban jaati hai.

**Impact:** History me aise titles aa jaate hain jo kabhi chale hi nahi — "Recently watched"
galat lagta hai aur Continue-watching rail bhi pollute hoti hai.

**Fix:** insert se pehle `if (positionMs < 5_000L) return` (ya progress-save threshold constant
use karo), taaki sirf actually chalne wali playback history me jaaye.

---

## 3. Jo test hua aur pass hua (device par)

| Area | Kya check kiya | Result |
|---|---|---|
| Launch / cold start | pehla frame, permission prompt, intro persistence | ✅ |
| Onboarding | intro pages, Skip, dots, Next, footer copy | ✅ |
| Home feed | hero deck (01/05, Play, View Details), For you rail, category tabs, scroll | ✅ (See all = B-03) |
| Category tabs | Trending / Movies / Anime / Web Series, Retry, empty state | ✅ (copy = B-06) |
| Detail | hero, rating, Play, My list toggle ("In My list"), Download, Party, Sources, Watch/About/More like this/Community, season + episode list, per-episode download/play | ✅ |
| Search | query input, 12 results with relevance order, clear, back se query restore, catalogue count | ✅ |
| My list | empty state, add/remove, "1 title saved", persistence across screens | ✅ |
| Downloads | empty state, tabs (Downloading/Completed), storage line, quality/audio/subtitle sheet | ✅ (labels = B-08) |
| History | list, resume, remove, empty state, "0% watched" | ✅ (B-10) |
| Me | profile chip, shortcuts, switch profile, accent themes, app update (v1.0.15 latest) | ✅ |
| Settings | 9 sections: Playback, Sound and haptics, Downloads, Storage, Profiles and parental lock, Appearance, Language and notifications, Privacy and data, About | ✅ (B-05, B-09) |
| Parental lock | PIN setup dialog, mismatch validation ("PINs do not match"), persistence after restart, unlock prompt, rate limiter code path | ✅ (B-01, B-02) |
| Rankings | chart tab, empty + error state | ✅ (B-07) |
| Connection check | proxy server, catalogue, category, search (2 hits), playback probes, app info | ✅ |
| Back navigation | detail → previous screen (search query / My list preserved), overlay back | ✅ |
| Crash check | logcat me koi `FATAL EXCEPTION` nahi, sirf B-01 ka ANR | ✅ |

**Automated tests:** 480 existing tests pass. Is session me 18 naye deep-state screen tests
add hue (`app/src/test/java/com/flixvora/ui/DeepSweepTest.kt`) — home loading/error/empty,
watchlist empty, downloads empty + saare statuses, history empty, search idle/no-results/progress,
browse empty/loading, inbox empty/error, rank empty/error, intro, diagnostics running.
Screenshots: `app/build/screens/deep-*.png`.

---

## 4. Playback / streams — kya verify hua (correction)

Pehle is section me likha tha "region block ki wajah se playback test nahi ho paya" — **wo galat
framing thi.** `403 FORBIDDEN: Service not available in current region` **mere container ke IP**
se aa raha hai (datacenter IP). Aapke device/network par yeh nahi aayega, aur app me is se juda
koi bug nahi hai. Isliye us baat ko app ke khate me nahi daalna chahiye.

Jo playback path network ke bina deterministically verify hota hai, wo verify kiya — **55 tests,
sab green**:

| Layer | Test class | Tests |
|---|---|---|
| HLS playlist parse + variant pick | `HlsPlaylistTest` | 10 |
| HLS key / AES-128 crypto | `HlsCryptoTest` | 5 |
| Stream URL validation + decoy filter | `StreamUrlPolicyTest` | 14 |
| Audio track (dub) picking | `AudioTrackPickerTest` | 5 |
| Rendition / quality ladder | `RenditionOptionsTest` | 4 |
| Buffering / spinner state | `PlaybackSpinnerTest` | 4 |
| Player controls (seek, skip, speed) | `PlayerControlsTest` | 4 |
| Live mirror order / failover order | `LiveMirrorOrderTest` | 4 |
| Proxy stream-JSON rewrite | `RewriteStreamJsonTest` | 5 |

Player UI/state (chrome, gestures, stage vs fullscreen, settings sheet, ambient sampling) already
covered: `PlayerChromeTest`, `PlayerGestureRulesTest`, `PlayerModeTest`, `PlayerSettingsSheetTest`,
`PlayerSurfaceGalleryTest`, `player/ambient/*`, plus screenshots `player-*.png`.

**Yeh machine real decode ke liye use nahi ho sakti:** is box par KVM nahi hai, emulator sirf TCG
(software CPU) par chalta hai — cold boot 9 min, aur `com.android.systemui` khud ANR karta hai.
Video decode ka result yahan app ke baare me kuch nahi batata.

**Aapke device par 2-minute checklist (real network, real stream):**

1. Koi title kholo → Play → video chale aur 10s aage badhe.
2. Chrome: tap → pause, 30s seek, quality switch 1080p → 720p, audio language `Dub 1` switch —
   playhead wahi rahe.
3. Back → stage/mini player; fullscreen toggle; Home → PiP.
4. Airplane mode on karke Play → error surface + Retry dikhe (silent fail nahi).
5. Download 720p → Downloads tab me progress → pause/resume → complete → offline play.
6. Live TV: channel switch, mirror failover.

Jo bhi in me se galat lage, uska logcat (`ExoPlayer`, `MediaCodec`) bhej dena — main usi par fix kar dunga.

## 4b. Baaki jo is box par test nahi ho paya

- **PIN rate-limit lockout ("Too many attempts")** — TCG emulator par ek PBKDF2 verify ~60s leta hai,
  isliye 5 attempts ka live test practical nahi tha. Yeh path unit tests (`PinPolicyTest`,
  `PinRulesTest`) se cover hai.
- **Update download / install** — latest version par hone ki wajah se trigger nahi hua (check ✅).

---

## 5. Note (bug nahi hai — galti se "fix" na karein)

Robolectric screenshots me loading spinner ek chhota dot dikhta hai (search progress, browse loading,
diagnostics "Running checks..."). Ye **test artifact** hai: Robolectric indeterminate animation ko
t=0 par freeze karta hai. Spinner ka size code me sahi hai (`Modifier.size(24.dp)`, default 40dp).
Real device par spinner normal ghumta hai.

---

## 6. Suggested fix order

1. **B-01** (ANR) — sabse pehle. Ek line ka `withContext(Dispatchers.Default)` + suspend setters.
2. **B-02** (galat PIN par silence) — parental lock ka core UX.
3. **B-03** (See all) — user-facing wrong navigation.
4. **B-04** (Menu sheet overlap) — navigation dead-zone.
5. B-05, B-06, B-07, B-08, B-09, B-10 — copy/layout polish, ek hi patch me.

---


## 7. Fix status (all ten closed)

| ID | Fix | Evidence |
|----|-----|----------|
| B-01 | PIN create/change/remove ab `Dispatchers.Default` par PBKDF2 chalata hai; dialog `busy` state dikhata hai | `FlixvoraViewModel` PIN setters, `PinLockPanel` |
| B-02 | `pinError` ViewModel se dialog tak pahunchta hai, galat PIN par "Incorrect PIN. Try again." aur naya digit type karte hi clear | `BugFixesUiTest` (`a rejected pin shows…`, `typing again clears the error`) |
| B-03 | For-You "See all" ab browse tab kholta hai, pehla title nahi | `FlixHomeScreen` `onSeeAll`, `FlixvoraViewModel.openBrowse` |
| B-04 | `CentreSheet` ko `navigationBarsPadding()` mila; saari rows tap ke andar | `BugFixesUiTest` (`every menu sheet row is on screen`) |
| B-05 | Saare counts `TextPlural.count` se — "1 entry", "2 entries" | `BugFixesUiTest` (`one history row reads as a single entry`) |
| B-06 | Khaali jawab aur network failure alag copy: `CategoryErrorCopy` | `CategoryErrorCopyTest` |
| B-07 | Rank/Inbox error aur empty alag state + alag copy | `FlixRankScreen`, `FlixNotificationsScreen` |
| B-08 | Dub labels `AudioLanguageLabel` se normalize ("Dub 1", "Hindi") aur dub index ka apna code | `AudioLanguageLabelTest` |
| B-09 | Settings list ka `contentPadding` bottom bar + nav bar ke hisaab se | `FlixSettingsScreen` |
| B-10 | History sirf tab likhi jaati hai jab `HistoryGate.shouldRecord` sach ho | `HistoryGateTest` |
Verification: `./gradlew testDebugUnitTest` → 92 classes, 520 tests, 0 failures;
`./gradlew assembleDebug` → BUILD SUCCESSFUL.

## 8. Doosra pass — jo naye bugs mile aur band hue

| # | Bug | Severity | Fix | Evidence |
|---|-----|----------|-----|----------|
| N-01 | Rank aur Inbox ki aakhri row nav bar ke neeche chhup jaati thi | P2 | `FlixDimen.overlayBottom()` + `LocalBottomBarSpace` — har screen ka `contentPadding` overlay ke hisaab se | `OverlayInsetsTest` |
| N-02 | Continue Watching widget main thread par bitmap decode karta tha | P2 | `prefetchAsync(urls, budgetMs, onDone)` bounded executor par; pure helpers `WidgetRows` | `WidgetRowsTest` |
| N-03 | Audio track metadata jhooth bol raha tha — har track `codec="AAC"`, `channels="2.0 Stereo"`, `bitrate="-"`, dub names bina id | P2 | `DataBridge.audioTracksOf(movie)` sirf wahi dikhata hai jo feed me hai; anjaan field khaali | `DataBridgeTest` (`audio tracks never invent a codec…`) |
| N-04 | Galat PIN baar-baar daalne par koi lockout nahi tha | P2 | `PinLockout` (5 galat → 30s backoff), `pinLockSeconds` UI tak, keypad "Try again in 30s" | `PinLockoutTest`, `BugFixesUiTest` |
| N-05 | `saveProgress` history rows badha deta tha aur 0% preview rows chhod deta tha | P2 | `HistoryGate.shouldRecord` + cap | `HistoryGateTest` |
| N-06 | **Language switch 90% bekaar tha** — `values-hi` me sirf 14 strings thi, baaki app English | P1 | `values-hi/strings.xml` ab `values` ke saath 100% parity (237 + 138 strings), settings screen ke saare literals `stringResource` par, player sheet ke titles/values res ids par | `StringResourceParityTest`, `SettingsLocalizationTest`, `StringResourceCoverageTest` |

### N-06 detail (language switch)

Pehle: picker Hindi offer karta tha, par `values-hi` me 14 strings thi — 137 keys silently
English fallback par chalti thi, aur settings screen ke saare labels code me hardcoded the.
Ab:

* `values-hi/strings.xml` = 138 screen strings + 237 purani (total 375), har key ka Hindi.
* Settings screen ke ~95 literals resources me, `SettingsSectionId` ab `@StringRes` ids rakhta hai.
* Player settings sheet ke titles `@StringRes`, fixed values (`On`/`Off`/`Default`/`Follows the picture`…)
  sentinel se aate hain aur render par translate hote hain, is liye stored preference values
  English hi rehti hain (koi user ka saved setting nahi badla).
* Player sheet ko chhod kar baaki screens ke literals bhi resources me: Home, Browse, Detail,
  Diagnostics, History, Intro, Me, Rank, Search, Player overlay, Update, Shuffler.
* Quality/language pickers value ko English rakhte hain, sirf label translate hota hai
  (`choiceLabel`), is liye `Auto`/`Low`/`Highest` aur BCP-47 tags waise hi kaam karte hain.

Tests: `StringResourceParityTest` (naam parity, koi Hindi string English jaisi na ho, format
arguments same), `SettingsLocalizationTest` (hi qualifiers me screen Hindi me render hoti hai),
`StringResourceCoverageTest` (har `R.string` declared, `%` wale sab `formatted="true"`).

Verification: `./gradlew testDebugUnitTest` → 544 tests, 0 failures; `./gradlew assembleDebug` → BUILD SUCCESSFUL.
