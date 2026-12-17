# Diamond Scorekeeper — Baseball & Softball PWA

An offline-first baseball and softball scorekeeping web app designed for bright ballfield sun, dugout tablets, and press-box scoreboards.

## Quick Start (Zero Installs Required)

Double-click **`Launch Diamond Scorekeeper.bat`** (or run `./start-server.ps1 -OpenBrowser` in PowerShell) to open the app at `http://localhost:8085/`.

Once loaded once in Edge, Chrome, or Safari, you can install it to your taskbar/home screen (**Install App / Add to Home Screen**) and run it **100% offline** at the ballfield.

## Native Android App (Pixel 10 Pro XL / Android 16)

A signed native Android APK (`DiamondScorekeeper-pixel10.apk`) is pre-built in this folder, along with the full Android project in `android/`.

- **Install via Quick Share or Google Drive:** Send `DiamondScorekeeper-pixel10.apk` to your Pixel 10 Pro XL and tap it to install.
- **Install via USB (ADB):** Enable **USB Debugging** on your Pixel, plug it in, and double-click **`Install to Pixel (USB ADB).bat`**.
- **Rebuild APK after changes:** Double-click **`Build Android APK.bat`** (uses the persistent keystore in `android/keystore/` so app updates preserve all saved games and rosters on your phone).

## Highlights

- **Three Live Modes on One Engine:** Switch mid-game between **Pitch-by-Pitch**, **Quick At-Bat**, and **Booth / Stadium Scoreboard** (including a two-tab live scoreboard display via `BroadcastChannel`).
- **Baseball & Softball + Youth Division Presets:** 8U Coach Pitch, Little League 9U–12U (46/60), 50/70 & 60/90, 8U/10U Rec Fastpitch, and 12U/14U+ Fastpitch (with DP/FLEX, Continuous Batting Order, 4th Outfielder, Per-Inning Run Caps, Dropped 3rd Strike, and International Tiebreaker).
- **Pitch-Count & Rest-Day Guardrails:** Live Pitch Smart / Little League alerts, "Finish Current Batter" threshold lock, and automatic calendar rest-day tracking.
- **Fair-Play Rotation Tracker:** Automatically logs Infield, Outfield, and Bench half-innings per player across the season.
- **Printable Traditional Paper Scorebook & BAND Recap:** Landscape diamond-grid paper scorebook ready for `Print / Save as PDF`, plus a one-tap post-game summary formatted for BAND and parent group chats.
