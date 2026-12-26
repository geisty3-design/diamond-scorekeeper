# Diamond Scorekeeper — Native Android (Kotlin + Jetpack Compose) & Web Companion

Baseball, Fastpitch Softball, MiLB, and MLB scorekeeper built for Chad's **Pixel 10 Pro XL** and integrated directly with **Geist Command Center**.

## 100% Native Android App (`android/` — v19.0.0 1-Page Opponent Rematch Scouting Card `.PNG`, `OBR 6.03(b)` Batting-Out-of-Order & Re-Entry Guardrails, Custom `.MP3` Walk-Up Crossfade Into PA, Courtesy Runner Tracker, Interactive Shift & Depth Diamond, Bat/Gear Safety Sign-Off, & Bullpen Warmup Horizon)

`android/` is a **100% pure Kotlin + Jetpack Compose + Material 3 Expressive + Room SQLite** Android app (`com.chadgeist.diamondscorekeeper`) — **zero WebView, zero HTML/CSS/JS, zero artificial/seeded stats, and zero unsolicited calendar writes** inside the APK:

- **Android 18 / Material 3 Expressive UI:** Borderless tonal Bento cards, Pixel Wallpaper Dynamic Color (Material You), OLED Dark & Daylight Turf palettes, tactile haptic pitch buttons, and a floating spatial capsule navigation dock matching `geist-command-center-android`.
- **Three Live Scoring Modes on One Event-Sourced Engine:** Switch mid-game between **Pitch-by-Pitch**, **Quick At-Bat**, and **Stadium Booth Scoreboard**, complete with unlimited **Undo / Redo**, **Manual Situation Override**, and an interactive Jetpack Compose `Canvas` baseball/softball diamond.
- **9 Official Rule Presets:** MLB Regular Season, MLB Postseason, MiLB 9-Inning, MiLB 7-Inning Doubleheader, Little League 9U–12U (46/60), 8U Coach Pitch, 50/70 & 60/90 (13U+/HS), Fastpitch Softball 8U/10U Rec, and Fastpitch Softball 12U+ Travel/HS (`DP/FLEX`), plus live **15s/18s Pitch Clock**, **Disengagement Limit**, **Mound Visits**, **ABS Pitch Challenge** (with 1-tap Ball↔Strike overturn), **Replay Review**, **3-Batter Minimum**, and **Ohtani Two-Way DH**.
- **150-Club MLB & MiLB Live Roster Sync + Offline SQLite:** Pull live rosters for all 30 MLB clubs and 120 MiLB affiliates (AAA, AA, High-A, Single-A) from the official MLB Stats API straight into local **Room SQLite** for 100% offline ballpark scoring.
- **Pitch Smart Rest-Day Tracker, Fair-Play Innings, BAND Recap & Native PDF Paper Scorebook:** Editable Little League / Pitch Smart rest tiers, "Finish Current Batter" threshold lock, season batting/pitching/fair-play tables, silent Pixel lock-screen Live Score notification, and native Android `PdfDocument` Canvas landscape diamond-grid paper scorebook export.
- **GitHub Releases OTA Auto-Updater & Geist Command Center Link:** Built-in `AppUpdater` checks `geisty3-design/diamond-scorekeeper/releases/latest` for one-tap APK updates and cross-launches `com.geist.commandcenter`.

### Install on Pixel 10 Pro XL
- **Direct Download / OTA:** Grab `DiamondScorekeeper-pixel10.apk` from [GitHub Releases](https://github.com/geisty3-design/diamond-scorekeeper/releases/latest) (or tap the **OTA Auto-Update** icon inside the app).
- **USB ADB:** Double-click **`Install to Pixel (USB ADB).bat`**.

### Install on Pixel Watch 4 (Wear OS Companion & Standalone App — `wear/` with Built-In OTA Auto-Updater!)
- **1-Time Setup (Unlocks Permanent On-Wrist & Bluetooth OTA Auto-Updates):** Enable **Wireless debugging** under *Settings → Developer options* on your Pixel Watch 4 and double-click **`Install to Pixel Watch 4 (Wi-Fi ADB).bat`** once. That installs `v15.0.0+` as its own installer-of-record and pre-grants Wear OS self-update permission so **all future updates stream automatically over Bluetooth from your Pixel 10 Pro XL or install right on your wrist over Wi-Fi**!
- **From Your Pixel 10 Pro XL (No PC Needed):** Open the **OTA Auto-Update** sheet in Diamond Scorekeeper and tap **⬆ Auto-Push OTA to Watch (Bluetooth)** (or share to **Wear Installer 2**).
- **Features on Your Wrist:** Two-way Bluetooth sync with your Pixel 10 Pro XL (even while your phone is locked in your pocket!), Ball/Strike/Swing/Foul wrist pad, Quick At-Bat & Steal page, haptic 15s/18s Wrist Pitch Clock, automatic wrist buzz alerts when a youth pitcher approaches their Pitch Smart limit, Standalone Umpire/Coach mode, and a **Diamond Live Score** Wear OS Tile.

## Companion Web PWA

The companion browser PWA remains live at `https://geisty3-design.github.io/diamond-scorekeeper/` for desktop or press-box laptop browsers.
