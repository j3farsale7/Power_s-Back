# Electricity Alarm App: Spec

An Android app that wakes users when grid power comes back after an outage. It is useful for people in Syria, where power runs on cycles of about 4 hours off and 2 hours on, and it doubles as satire of the ministry's broken promises. Android only. English first, Arabic soon after.

## How it works

The user turns on one big switch and leaves the phone plugged into a grid socket. The app detects power returning through the charging port and rings an alarm.

The charger must be plugged into a regular wall socket, not one powered by a battery, UPS or solar inverter. Show this tip when the user activates the app.

## Flowchart

1. **Start:** the user turns the switch on. Status: "Activated."
2. **Decision: is the phone charging?** If yes, status "Waiting for an outage" and wait for charging to stop. If no, go to step 3.
3. **Armed:** status "Armed, I'll ring when the power comes back." Start the outage log timer. Wait for charging to start.
4. **Charging detected:** wait for the confirmation delay (default 2 minutes, adjustable down to 0).
5. **Decision: did charging last the whole delay?** If no, it was a flicker, so go back to step 3.
6. **Power confirmed:** record the outage end in the log. If broadcast is on, send a UDP broadcast to other phones on the same Wi-Fi.
7. **Decision: is the screen off?**
   - If yes, ring the alarm.
   - If no, show a notification: "Power's back! Ringing in 30 seconds. Tap Skip to silence." If the user taps Skip, don't ring, and the cycle does not count. If not, ring.
8. **Cycle count:** subtract one only if the alarm actually rang. If the count reaches zero, the switch turns itself off. Otherwise, or if set to infinity, go back to step 2.

The app never turns itself off just because the screen is on.

## Main screen

- **Top bar** with a settings icon on the left.
- **Center:** a big retro illuminated push button. It glows red when on and goes dark when off.
- **Status lights** below it: icons that glow when their feature is active and look greyed out when inactive. One shows the confirmation delay as a glowing number. One shows cycles left (a number or ∞).

## Settings

The main screen stays simple. The settings page is advanced and lets users edit every value:

- Confirmation delay (default 2 minutes, down to instant)
- Number of cycles: 1 to 5, or infinity
- Broadcast to other phones on the same Wi-Fi: on or off
- Skip countdown when the screen is on (default 30 seconds)
- Alarm sound: built-in voice messages, a phone ringtone, or any sound or music file the user picks
- Snooze and maximum ring time

## Alarm sounds

- Default: funny voice messages recorded by Jaafar, with several variations of each message. The app picks one at random from the pool for each situation ("power's back" and the 30-second warning).
- English and Arabic sections.
- Custom sounds through Android's system file picker, so no broad file permission is needed.
- Later update: a downloadable voice pack library.

## Home sharing (broadcast)

One phone on a grid socket acts as the sensor. When power is confirmed, it sends a UDP broadcast on the home Wi-Fi. Other phones running the app with the switch on hear it and ring. Phones with the switch off are not listening. This works because most Syrian home routers stay on during outages.

## Essential features

- **Foreground service** with a permanent notification, so Android keeps the app alive while the screen is off. The notification shows the current status. Toasts are only for quick moments.
- **Battery optimization exemption:** guide users through it on first launch. This matters especially on Xiaomi and Samsung.
- **Ring through silent and Do Not Disturb** by using the alarm audio channel and full-screen alarm notifications.
- **Stop and snooze** buttons and a maximum ring time.
- **Outage log:** the start time and duration of each outage, with monthly totals. Doubles as satire material.

* **Quick Settings tile:** turn the main switch on or off from the notification shade without opening the app.

- **Low-battery warning:** when the user activates the app with a low battery, warn them the phone might die before the power comes back.

* **Background only when switched on:** the app runs in the background only while the main switch is on. When it's off, nothing runs and nothing drains the battery. The first-launch guide also walks users through allowing background activity, including brand-specific settings like Xiaomi's Autostart.

## Technical notes

- Kotlin with Android Studio. Build with Claude Code, using the JetBrains plugin.
- Keep all text in string resources from day one to make Arabic and right-to-left support easy.
- Permissions: foreground service, notifications, full-screen intent, battery optimization exemption, and Wi-Fi or local network access for broadcasts.

## Switch-on jokes

- A separate pool of funny voice clips plays when the main switch is turned on, for example jokes about the price per kilowatt and using electricity wisely.
- Off by default, behind a feature flag in the remote config file.

## Outage data sharing

- Opt-in on first launch, and anonymous: no names, no device IDs, no location permission.
- Each record holds only the outage start time, its duration and the city.
- The user picks a city from a list during setup, with a "prefer not to say" option.
- Records are queued on the phone and sent when the server is reachable.
- Used for public outage stats and marketing. A privacy policy and the Google Play Data safety form are required.

## Server and remote config

- Open source on GitHub, published under Jaafar's own name.
- The remote config file and the log endpoint run on Jaafar's home laptop. The home IP is dynamic, so DNS is kept current with favonia's cloudflare-ddns Docker container.
- **The app must expect server contact to fail most of the time:** no internet, internet blocked for the app by the user, or the server switched off. It works fully offline, keeps the last config it received, and retries quietly without bothering the user.
- A field in the config file can point to a new config location for future updates.
