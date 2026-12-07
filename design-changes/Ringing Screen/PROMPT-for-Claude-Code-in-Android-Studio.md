# Prompt for Claude Code in Android Studio

Copy everything between the two lines into Claude Code (opened on the app project).
Before you paste, put these files somewhere inside the project, for example a `design/ringing-screen/` folder at the project root:
- `Ringing-Screen-1080x2340.png` (the target design)
- `Ringing-Screen-1080x2340-pulse-peak.png` (the brightest moment of the pulse)
- `Ringing-Screen-pulse-loop.mp4` (the animation)
- `app-icon-used-on-ringing-screen.png` (the exact icon shown on the screen)
- `power_back_ring.ogg` (the ring sound from the videos)

---

Redesign the app's **ringing screen** (the full-screen alarm that shows when the power comes back, the screen with Stop and Snooze) so it matches the design in `design/ringing-screen/Ringing-Screen-1080x2340.png` exactly. The app is called "Power's Back" (with the apostrophe); its Arabic title is "إجت الكهربا!". Our marketing videos use this exact screen, so the app must look the same.

**Before you change anything:**
1. Open and look at `design/ringing-screen/Ringing-Screen-1080x2340.png` and `Ringing-Screen-1080x2340-pulse-peak.png`.
2. Find the current ringing/alarm screen (Activity, Fragment or Composable, its layout, and the code that starts it when the power returns). Tell me which files you found and whether the UI is Jetpack Compose or XML views. Keep the same technology.
3. Keep all existing behaviour: how the screen is launched, the alarm sound, vibration, show-over-lock-screen / turn-screen-on, the full-screen intent, what Stop does and what Snooze does (snooze length comes from the existing settings). **Only the look changes.**
4. Do NOT touch the main screen, the big red rocker switch button, the settings screens, the status lights, the app icon or the launcher icons. The red rocker button is the app's signature and stays exactly as it is.

## The design (portrait, full screen, edge to edge)

All sizes below are given for a 360 dp wide screen. They were measured on a 480-unit-wide design, so **every number = design value × 0.75 dp**. To scale to any phone, compute them as a fraction of the screen width (`dp = screenWidthDp × designValue / 480`), not as fixed dp, so the layout looks the same on every phone. The design height is 1040 units (aspect 9 : 19.5).

### Background
- A **radial gradient** that fills the whole screen, including behind the status bar and navigation bar (draw edge to edge; hide the status bar and nav bar, or make them transparent with light icons). No status bar content is shown in the design.
- Centre of the gradient: horizontally centred, at **40 % of the screen height**.
- Centre colour: **#FF6E1E** (rgb 255, 110, 30) at rest, pulsing to **#FF961E** (rgb 255, 150, 30). See Animation.
- Edge colour: **#7A1408** (rgb 122, 20, 8).
- Radius: reaches the edge colour at the **farthest corner** of the screen (CSS `farthest-corner`). In Compose: `Brush.radialGradient(colors = listOf(center, Color(0xFF7A1408)), center = Offset(w * 0.5f, h * 0.4f), radius = distance from that centre to the farthest corner)`. With XML, draw it in a custom View or a `GradientDrawable` with `GRADIENT_TYPE_RADIAL` and the same centre and radius.

### App icon
- Use `design/ringing-screen/app-icon-used-on-ringing-screen.png` exactly (orange-to-red rounded square, white lightning bolt, dark outline). Copy it into `res/drawable-nodpi/ringing_icon.png`. Do not redraw it, tint it, or swap it for the adaptive launcher icon.
- Size: **150 × 150 dp** (design 200 × 200), horizontally centred.
- Top edge at **135 dp** from the top of the screen (design 180).
- No shadow, no extra background behind it.

### Title "إجت الكهربا!"
- Text: `إجت الكهربا!` exactly (the exclamation mark is at the LEFT end because the text is right-to-left). Put it in `strings.xml`, and set the text direction to RTL so the "!" does not jump to the right side.
- Font: **Cairo, weight 900 (Black)**. Add Cairo to the project if it is not there (Google Fonts, `res/font/`, either a downloadable font or the static `Cairo-Black.ttf`; the variable `Cairo[slnt,wght].ttf` with weight 900 is fine too).
- Size: **46.5 sp** (design 62). Colour **#FFFFFF**. Centred.
- The top of the text box is at **307 dp** (design 410), using the font's normal line height (Cairo is tall; turn off `includeFontPadding` and match the picture by eye if it sits a little high or low).

### Clock
- Shows the **current time** in `h:mm` format (for example `3:00`), **Latin digits**, no AM/PM, no seconds. It updates every minute while the screen is open.
- Font: **Cairo, weight 900**. Size: **90 sp** (design 120). Colour **#FFFFFF**. Centred. Left-to-right.
- Top of the text box at **375 dp** (design 500).

### Buttons row (bottom)
- One row, **30 dp** from the left and right edges (design 40), its bottom edge **90 dp** above the bottom of the screen (design 120). Add the navigation-bar inset on top of that so gesture/3-button navigation never covers it.
- The two buttons sit at the two ends of the row (space-between), sized to their text (wrap content), not stretched.
- **Right side: Stop "إيقاف"**
  - Pill (fully rounded ends, corner radius = half the height). Background **#FFFFFF**.
  - Text `إيقاف`, Cairo 900, **27 sp** (design 36), colour **#B91C1C** (dark red).
  - Padding **10.5 dp** top/bottom, **33 dp** left/right (design 14 / 44).
- **Left side: Snooze "غفوة"**
  - Same pill shape, size and padding. Background **white at 25 % opacity** (`#40FFFFFF`).
  - Text `غفوة`, Cairo 900, 27 sp, colour **#FFFFFF**.
- No icons, borders, shadows or ripples that change the look (a subtle press feedback is fine).
- Hook them to the existing Stop and Snooze actions. If the app has no snooze action yet, tell me instead of inventing one.

### Nothing else on the screen
No status text, no countdown, no extra labels, no dividers, no slide-to-stop. Exactly icon, title, clock, two buttons.

## Animation (see `Ringing-Screen-pulse-loop.mp4`)
While the screen is ringing, one shared value `pulse` goes smoothly from 0 to 1 and back, following `pulse = (sin(t × 9) + 1) / 2` where `t` is seconds. That is one full cycle every **0.70 s** (2π ÷ 9), smooth sine easing, repeating forever.
- Gradient centre colour = rgb(255, **110 + 40 × pulse**, 30), so it breathes between #FF6E1E and #FF961E. The edge colour stays #7A1408.
- App icon scale = **1 + 0.06 × pulse** (from 100 % to 106 %), scaling from its centre.
- Nothing else moves. Stop the animation when the screen closes.
- In Compose use `rememberInfiniteTransition` (or a `withFrameNanos` loop computing the sine); in views use a `ValueAnimator` with a sine interpolator, `REVERSE` repeat mode is fine if the timing matches (0.35 s up, 0.35 s down).

## Ringtone (the sound from the videos)
`design/ringing-screen/power_back_ring.ogg` is the ring sound used in the marketing videos: a 1.44 s pattern (four double beeps, high then low, each followed by a short gap), made to loop with no gap.
- Copy it to `res/raw/power_back_ring.ogg` (the name must stay lowercase with underscores).
- Add it as one more choice in the app's existing alarm-sound list, using the same mechanism as the other built-in sounds. Name it "رنة الفيديو" in Arabic and "Video ring" in English. Do NOT remove or replace the existing alarm sounds, and do not change the user's current choice unless I say so.
- Play it on the alarm audio stream (`AudioAttributes.USAGE_ALARM`), looping until Stop or Snooze, with the same volume and vibration handling the other sounds use. Use the OGG for looping (an MP3 leaves a small gap at each loop).

## When you are done
1. Build and run, trigger the ringing screen (use the app's existing test/preview path if there is one, for example the alarm test button in settings; otherwise tell me how to trigger it).
2. Take a screenshot and compare it side by side with `Ringing-Screen-1080x2340.png`. Fix any differences in position, size, colour or font until they match.
3. Check it on a small phone (360 dp wide) and a tall phone (412 dp wide) and on the lock screen.
4. Tell me which files you changed.
