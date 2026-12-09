# Power's Back!

**إجت الكهربا!**

An Android alarm that wakes you up when the grid power comes back.

[![License: CC BY-NC-SA 4.0](https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-lightgrey.svg)](https://creativecommons.org/licenses/by-nc-sa/4.0/)
![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin + Jetpack Compose](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)

---

## Why

In Syria the power runs in cycles: about 4 hours off and 2 hours on, often in the middle of the night. If you sleep through the "on" hours, the phone stays empty, the washing stays dirty and the water stays cold.

Power's Back watches the charging port. Leave the phone plugged into a wall socket, press the big red button, and go to sleep. When the power comes back, the phone starts charging and the app rings.

It is also a small piece of satire about broken promises and "better next month" schedules.

---

## How it works

1. **Press the red button.** The app turns on and shows "Activated".
2. **Wait for the outage.** If the phone is charging, the app waits for the power to cut.
3. **Armed.** Once the power is off, the app arms itself and starts timing the outage.
4. **Power detected.** When charging starts again, the app waits for the **confirmation delay** (2 minutes by default) so a short flicker doesn't fool it.
5. **Ring.**
   - If the screen is off, it rings right away.
   - If you're using the phone, it shows "Power's back! Ringing in 30 seconds" with a **Skip** button.
6. **Cycles.** Each real ring uses up one cycle. When the cycles run out, the button turns itself off. You can also set them to ∞.

> **Tip:** plug the charger into a regular grid socket, not one powered by a battery, UPS or solar inverter. Otherwise the phone never sees the outage.

The full flow is in [`Electricity Alarm App Spec.md`](Electricity%20Alarm%20App%20Spec.md).

---

## Features

- **One big retro red button** with status lights for the confirmation delay, cycles left and home sharing.
- **Flicker protection:** an adjustable confirmation delay, 2 minutes by default, down to instant.
- **Cycles:** 1 to 5, or infinite.
- **Skip countdown** when you're already awake and using the phone.
- **Rings through silent mode and Do Not Disturb.** It uses the alarm audio channel and a full-screen alarm screen, with **Stop** and **Snooze** buttons and a maximum ring time.
- **Funny voice alarms.** Built-in Arabic and English voice clips are picked at random. You can also use any phone ringtone, or any sound file you choose through Android's file picker, so the app needs no storage permission.
- **Home sharing:** one phone on a grid socket tells the other phones on the same Wi-Fi when the power is back. Most home routers stay on during outages, so the whole house wakes up.
- **Outage log:** the start time and length of each outage, with monthly totals and averages.
- **Quick Settings tile:** turn the alarm on and off from the notification shade.
- **Starts again after a reboot,** and keeps running in the background with a foreground service and a guided battery-optimization setup. This matters most on Xiaomi and Samsung.
- **Arabic and English,** switchable inside the app.
- **Anonymous outage stats (opt-in):** share only an outage's start time, its length and your city (or "prefer not to say"), to build per-city totals.

---

## Project structure

```
.
├── app/                              the Android app
│   └── src/main/
│       ├── java/…/
│       │   ├── core/                 the monitor state machine and the main switch
│       │   ├── service/              foreground service, alarm player, voice pool,
│       │   │                         home sharing, notifications, boot receiver
│       │   ├── data/                 settings, outage log, upload queue, cities
│       │   ├── net/                  talks to the stats server
│       │   ├── tile/                 Quick Settings tile
│       │   └── ui/                   Compose screens: main, setup, settings, log, alarm
│       ├── assets/voices/            built-in voice clips (see voices/README.txt)
│       └── res/                      strings (English + Arabic), Cairo font, icons
├── server/                           Cloudflare Worker + D1 for remote config and anonymous stats
├── docs/                             the showcase website (GitHub Pages), see docs/README.md
├── design-changes/                   logo, Play Store icon, ringing-screen design and ringtone
├── Electricity Alarm App Spec.md     the original product spec
└── TODO.md
```

---

## Build

**You need:** Android Studio (a recent version with AGP 9 support), JDK 11 or newer, and the Android SDK with API 37.

```bash
git clone https://github.com/j3farsale7/Power_s-Back.git
cd Power_s-Back
./gradlew assembleDebug          # Windows: gradlew.bat assembleDebug
```

The debug APK ends up in `app/build/outputs/apk/debug/`. Or just open the folder in Android Studio and press **Run**.

- **Min SDK:** 23 (Android 6.0). **Target SDK:** 37.
- **Release signing:** put your own `keystore.properties` in the project root. It is git-ignored. Without it, release builds are left unsigned.
- **Voice clips:** drop extra clips into `app/src/main/assets/voices/<ar|en>/<power_back|warning|switch_on>/`. Any file name works, and the app picks one at random.

### Server (optional)

The `server/` folder is a Cloudflare Worker that serves the app's remote config and collects the anonymous outage stats. Copy `config.example.json`, then set up your own Worker, KV namespace and D1 database (`migrations/0001_init.sql`) with Wrangler. The app works without it.

---

## Permissions

| Permission | Why |
|---|---|
| Foreground service, wake lock | Keep listening for the power while the screen is off |
| Ignore battery optimizations | Stop Android from putting the app to sleep |
| Notifications, full-screen intent, vibrate | Show and ring the alarm |
| Run at startup | Turn monitoring back on after a reboot |
| Internet, network and Wi-Fi state, multicast, local network | Home sharing over Wi-Fi, and the optional stats |

---

## Roadmap

- English voice messages
- Downloadable voice packs
- A public page for the per-city outage stats
- Rate limiting for the stats upload endpoint (see [`TODO.md`](TODO.md))

---

## License

Copyright (c) 2026 Jaafar Saleh.

Except where noted below, Power's Back (its source code, design, artwork and texts) is licensed under the **[Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License](https://creativecommons.org/licenses/by-nc-sa/4.0/)**. The full legal text is in [`LICENSE`](LICENSE).

**You may**

- **Share:** copy and redistribute the material in any medium or format.
- **Adapt:** remix, transform and build upon the material.

**As long as you**

- **Give credit (BY):** name "Jaafar Saleh · Power's Back", link to the license, and say if you made changes.
- **Don't use it commercially (NC):** no use primarily intended for commercial advantage or money. For example, you may not sell the app or a modified version, or publish it with ads or paid features.
- **Share alike (SA):** if you remix or build on it, share your work under the same license.

For commercial use or any other permission, contact Jaafar through the [GitHub repository](https://github.com/j3farsale7/Power_s-Back).

### What this license does not cover

- **The "Power's Back" and "إجت الكهربا!" names and the app logo.** The license covers copyright only, not trademarks. A fork must use its own name and icon and must not suggest that Jaafar endorses it.
- **Audio clips Jaafar did not make himself** (for example, clips taken from social media). They belong to their owners and are not licensed for reuse.
- **Third-party libraries and fonts** (AndroidX, Jetpack Compose, Kotlin, the Cairo font and others). Each keeps its own license.

> **Note:** CC licenses are made for creative works, and Creative Commons itself recommends a software license for source code. This project uses CC BY-NC-SA 4.0 on purpose, to keep the app non-commercial. Because of the NonCommercial term, this is "source-available", not open source in the OSI sense.

---

<p align="center"><b>إجت الكهربا!</b> · Power's Back · made in Syria, in the dark</p>
