# Power's Back: app icon files

Made from the icon Jaafar sent (Dec 6, 2026). The black background was removed and nothing in the design was redrawn.

## What's in here

- `logo/` holds transparent PNG logos (1024, 512, 256 and the original 1002 px cutout) and `Powers-Back-icon.ico` (16 to 256 px inside).
- `play-store/Powers-Back-play-store-icon-512.png` is for the Google Play listing. Google wants a full square with no transparency and rounds the corners itself, so this one is the orange area filling the square with the bolt at its original size.
- `android-studio/res/` holds the launcher icons, ready to drop into the app.
- `Powers-Back-icon-preview.png` shows how each one looks.

## How to put it in Android Studio

1. Close Android Studio (or at least the editor tabs for the icons).
2. Copy everything inside `android-studio/res/` into your project's `app/src/main/res/`. Say yes to replacing the existing `ic_launcher` files.
3. Delete the old `drawable/ic_launcher_foreground.xml` and `drawable/ic_launcher_background.xml` if the template made them, so they don't clash with the new mipmap versions.
4. Check that `AndroidManifest.xml` has:
   `android:icon="@mipmap/ic_launcher"` and `android:roundIcon="@mipmap/ic_launcher_round"`
5. Build and run. The icon shows on the home screen.

## Which file is used where

- Android 8 and newer use the adaptive icon (`mipmap-anydpi-v26/*.xml`): an orange gradient background layer plus the bolt as the foreground layer. The phone cuts it into its own shape (circle, squircle or rounded square). The bolt sits inside the 66 dp safe zone, so it never gets clipped.
- Android 13 and newer with themed icons turned on use `ic_launcher_monochrome` (the bolt silhouette).
- Android 7 and older use `ic_launcher.png` (the exact rounded-square icon) and `ic_launcher_round.png`.
- `values/ic_launcher_background.xml` has a plain orange colour (#FB5C0F) if you ever want a flat background instead of the gradient. Swap the background line in the two XML files to `@color/ic_launcher_background`.

Note: the `<monochrome>` line needs compileSdk 33 or newer (any new project already has this). If the build complains, delete that line from the two XML files.

Sizes (px): ic_launcher / round = 48, 72, 96, 144, 192. Adaptive layers = 108, 162, 216, 324, 432 (mdpi to xxxhdpi).
