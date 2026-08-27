#  Globetrotter — Timezone & Currency Hub

> **Designed & engineered by Dhurgham Alsaadi** · A Kotlin Multiplatform companion for remote workers, travelers, and distributed teams.

Globetrotter is a single, beautifully-crafted app that answers the questions that come up the moment you work or travel across time zones:

-  **What time is it right now in Tokyo, Dublin, and São Paulo?**
-  **How much is €100 really worth in USD, GBP, or AUD today?**
-  **When is everyone online for a call, across 3 cities?**
-  **Who owes whom after splitting that meal — and in which currency?**
-  **Remind me when it hits 5 PM in Berlin.**

Everything is written **once** in Kotlin and runs on **Android **, **Desktop (Windows/macOS/Linux) **, and **Web ** from a single codebase — with a living, animated, day/night-aware interface.

---

##  It's not just useful — it's lovely to look at

Every part of the UI is designed to feel alive and intentional:

-  **Adaptive color theme** — the entire app palette (accents, surfaces, glow) shifts with your *home city's* current day/night phase. Deep navy at night, warm amber in the afternoon.
-  **Animated background** — softly-drifting, breathing color glows sit behind every screen (tuned so text always stays readable on the dark-blue theme).
-  **Hover interactivity** — cards and buttons gently lift, scale, and raise a soft shadow on hover.
-  **Destructive-action feedback** — trash / remove / dismiss controls glow **red** on hover so you never delete by accident.
-  **Pulsing "live" dots** mark real-time data (current clocks, live rates).
-  **Smooth tab transitions** — screens cross-fade with a gentle slide as you navigate.
-  **Readable-on-blue text** — every heading, section title, label, and key value uses a bright accent color so nothing vanishes into the dark-blue backdrop.

---

##  The five tabs

### 1.  Your Cities (Timezone grid)
Pin any of **45+ major world cities** to a live clock grid.
- Real local time per city, **updated every minute**.
- **DST-aware** — daylight-saving and timezone-rule changes handled by your device's tzdb.
- Day/night visual phase per city + a **"scrub" timeline** to preview how the world looks at a different hour.
- Working-hours / night / weekend **status pills** per city.

### 2.  Currency Converter
- Live, **API-key-free** rates via a primary endpoint with an automatic fallback.
- **Multi-currency live tickers**.
- A **30-day trend chart** drawn with shared Compose `Canvas`.
- **Offline fallback** — shows a timestamped "cached rates" banner when the network is down; never panics.
-  **Smart Quick Calculator** — a **dual-input** converter: type an amount in either field and instantly get conversions across **5 pinned currencies** (pin/unpin via chips). Works offline once rates are cached.
### 3.  Meeting Planner
- Pick up to **3 cities** and set working hours.
- See a **working-hours overlay timeline** and a **focus-hour** scrubber in one glance.
- **"Best time to call"** card with the longest overlap — **copy** a formatted **Markdown** summary or a compact **slot line**, or **export an `.ics` calendar invite**.

### 4.  Trip Expense Splitter
- Add expenses in **any currency**; Globetrotter converts them to a home currency.
- **Even split** per participant with a clear **summary card** (each person "owes" / "is owed").
- **Per-person settlement currency** — decide who settles in what currency.
- **Export/import trips** — share a **CSV file** or a **shareable JSON string** a friend can paste into their own Globetrotter.

### 5.  City Alerts
- Set reminders like *"Remind me when it's **5 PM local** in Tokyo"*.
- **Persisted** (survive an app restart) and **re-armed** on startup & timezone changes.
- Optional **repeat daily**.
- Delivered as native OS notifications — Android `AlarmManager`, Desktop system tray.

---

##  Tech stack & architecture

| Piece | Choice |
|---|---|
| Language | **Kotlin 2.1.0** |
| UI | **Compose Multiplatform 1.7.1** (Material 3) |
| Targets | **Android**, **Desktop (JVM)**, **Web (Kotlin/Wasm)** |
| HTTP | **Ktor 3.0.2** (OkHttp / JS engines) |
| Persistence | **SQLDelight 2.1.0** (SQLite) |
| Time | **kotlinx-datetime 0.6.1** |
| Serialization | **kotlinx-serialization 1.7.3** |
| Logging | **Napier 2.7.1** |
| Tests | Kotlin **`commonTest`** (`kotlinx-coroutines-test`) |

**Design highlights:**
- **~90% shared code** lives in `commonMain` — business logic, ViewModels, and UI.
- `expect/actual` isolates the few platform bits: HTTP clients, DB drivers, clipboard, CSV saving, and alarm scheduling.
- A hand-rolled `AppContainer` composes repositories + ViewModels (constructor injection, ready to swap for Koin).
- All ViewModels emit typed `UiState`s wrapped in `try/catch` — **the app never crashes** on a bad rate or a weird timezone.

### Project layout

```
Globetrotter/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle/libs.versions.toml          # version catalog — all deps
├── composeApp/
│   ├── build.gradle.kts               # Android + Desktop + Wasm targets
│   └── src/
│       ├── commonMain/kotlin/com/globetrotter/app/
│       │   ├── App.kt                 # root UI, tab nav, day/night theme
│       │   ├── ui/AppEffects.kt       # hover / shadow / pulse / glow polish
│       │   ├── model/                 # City, DayPhase, Currency, Expense
│       │   ├── timezone/  currency/  expense/  meeting/  alert/
│       │   │                              # repo + ViewModel + screen per feature
│       │   ├── db/                    # expect DatabaseDriverFactory
│       │   └── di/AppContainer.kt     # manual DI root
│       ├── androidMain/               # actuals: HTTP, DB, AlarmReceiver
│       ├── desktopMain/               # actuals: HTTP, DB, tray notifier
│       └── wasmJsMain/                # actuals: HTTP, DB, index.html
└── composeApp/src/commonTest/          # unit tests for the pure logic
```

---

##  Download & install

###  Desktop (Windows • macOS • Linux)

**Option A — Run from source:**
```bash
git clone https://github.com/dhurghamCreation/Portfolio.git
cd Globetrotter
./gradlew :composeApp:run
```

**Option B — Build an installer** (Windows `.msi` / macOS `.dmg` / Linux `.deb`):
```bash
./gradlew :composeApp:packageDistributionForCurrentOS
```
> The generated MSI / DMG / DEB appear under `composeApp/build/compose/binaries/main/`.

###  Android
1. Open the project root in **Android Studio** (Ladybug or newer, with the **Kotlin Multiplatform** plugin) and let Gradle sync.
2. Choose the **`composeApp`** run configuration, then **Run** on an emulator or device.
3. To build a release APK: `./gradlew :composeApp:assembleRelease` — lands in `composeApp/build/outputs/apk/release/`.

###  Web (Wasm)
```bash
./gradlew :composeApp:wasmJsBrowserDevelopmentRun
```
Open the served URL in **Chrome or Edge** (best Wasm GC support).

---

##  Requirements

- **JDK 17** (a bundled JRE is auto-detected; `JAVA_HOME` pointing at 17+ works too)
- **Gradle 8.9** (included wrapper — no manual install)
- **Android SDK** (only for the Android target) — **compileSdk 35 / minSdk 24**
- Internet access on first sync (to fetch dependencies)

---

##  It compiles — here's the proof

The **Desktop (JVM)** target compiles cleanly end-to-end
(`:composeApp:compileKotlinDesktop` → **BUILD SUCCESSFUL**). The pure-logic modules
are unit-tested in `commonTest`:

- `TimeMath` — timezone arithmetic, **DST-correct**
- `ExpenseSplitter` — multi-currency split & settlement math
- `QuickCalculator` — cross-rate conversion math
- `AlertMath` — next-trigger resolution
- `MeetingPlanner` / `OverlapTimeline` — overlap & timeline logic
- `TripDataSerializer` — export / import round-trips
- `MoneyMath` / `HistoryStats` — cents-safe rounding & stats

> **Note (Web / Wasm target):** the Wasm SQLite driver needs the SQL.js worker
> asset wired per SQLDelight's web docs (see `DatabaseDriverFactory.wasmJs.kt`).
> The platform HTTP/DB wiring is otherwise complete.

---

##  Why it's a great starting point

- **One codebase, three platforms** — add iOS later by adding a `nativeMain` (SQLDelight + Ktor already support it).
- **Test-first friendly** — the heavy lifting is pure, well-tested functions.
- **Offline-first thinking** — rates are cached, trips are exportable, alerts are stored locally.
- **A genuinely nice UI** — animated, adaptive, and accessible, not just a list of widgets.

---

##  About the designer

**Globetrotter** was **designed & built by Dhurgham Alsaadi** — a developer who
cares about the details: the DST math, the settled-split rounding, and the red
hover on a delete button. This project is a showcase of Kotlin Multiplatform done
right — shared logic, per-platform polish, and zero crashes.

**Links**
- Repository: `https://github.com/dhurghamCreation/Globetrotter`

Whether you're an always-in-meetings remote worker or a serial plane-hopper,
**Globetrotter keeps your world in sync** 
