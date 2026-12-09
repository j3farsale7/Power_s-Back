# The Power's Back website

This folder is the showcase page for the app. GitHub Pages publishes it, and the Worker in `server/` shows it at **https://powersback.jaafarsaleh.dev/**. Edit any file here on GitHub, commit, and the site updates by itself within a few minutes. No build step, nothing to install.

## What to edit where

| I want to change… | Edit this file |
|---|---|
| Any wording, in English | `lang/en.json` |
| Any wording, in Arabic | `lang/ar.json` |
| Download link, Google Play link, videos, screenshots, default language | `page-settings.json` |
| Colors and fonts | the top of `assets/style.css` |
| Images | upload into `images/` or `images/screenshots/` |

You normally never touch `index.html` or `assets/app.js`.

Keep the JSON valid: text goes in `"double quotes"`, items are separated by commas, and there is no comma after the last item. If the page shows up blank after an edit, a missing comma or quote is almost always the reason. Paste the file into https://jsonlint.com to find it.

## Common jobs

### Turn on the Google Play button

In `page-settings.json`, paste the store link:

```json
"google_play": {
  "url": "https://play.google.com/store/apps/details?id=com.jaafarsaleh.powersback"
},
```

While `url` is empty (`""`), the button stays visible but grey, and a click shows "Coming soon".

### Change the APK download

`download.apk_url` points to `releases/latest/download/app-release.apk`. That always serves the newest GitHub Release, as long as each release has a file called `app-release.apk`. Put a version like `"v1.2"` in `download.version` to show it under the buttons, or leave it `""`.

### Add a video

Upload the video to YouTube (Unlisted works too), then put its link in `page-settings.json`:

```json
"videos": {
  "show": true,
  "items": [
    { "youtube": "https://youtu.be/VIDEO_ID", "title_en": "How it works", "title_ar": "كيف يعمل" },
    { "youtube": "https://www.youtube.com/watch?v=OTHER_ID", "title_en": "Home sharing", "title_ar": "المشاركة المنزلية" }
  ]
}
```

An item with an empty `"youtube": ""` shows a "Video coming soon" box. Set `"show": false` to hide the whole section and its menu link. The page shows only a thumbnail until someone presses play, so videos don't slow it down.

### Add or replace screenshots

1. Upload the image into `images/screenshots/` (a phone screenshot, about 720 px wide, JPG).
2. Add a line to `screenshots` in `page-settings.json`:
   ```json
   { "file": "images/screenshots/ar-7-alarm.jpg", "file_en": "", "caption": "alarm" }
   ```
3. Add the caption text under `screenshots.captions` in **both** `lang/en.json` and `lang/ar.json`:
   ```json
   "alarm": "The full-screen alarm"
   ```

The current screenshots show the Arabic app. If you take English ones, put them in `file_en` and English visitors see those instead.

The order of the list is the order on the page. The two pictures inside the phone at the top are set in `hero.image_off` and `hero.image_on`.

### Language

`default_language` can be `"auto"` (follow the visitor's browser), `"en"` or `"ar"`. Visitors can switch with the button in the top bar, and the page remembers their choice. A link can force a language: `https://powersback.jaafarsaleh.dev/?lang=ar`.

## Don't use these names

The Worker answers these paths itself, so never create files or folders here with these names:

- `config.json` (that's the app's remote config, which is why this site's settings file is called `page-settings.json`)
- `v1/`
- `health`

## How it's hosted

- GitHub Pages: repository **Settings → Pages → Build and deployment → Deploy from a branch → `main` / `/docs`**. Because the GitHub account uses the custom domain jaafarsaleh.dev, it lives at `https://jaafarsaleh.dev/Power_s-Back/`.
- The Worker (`server/src/index.js`) keeps `/config.json` and `/v1/*` for the app, and passes every other path through to that GitHub Pages address. The address is `PAGES_ORIGIN` in `server/wrangler.toml`.
- So website edits never need a Worker deploy. Only changes inside `server/` do.
