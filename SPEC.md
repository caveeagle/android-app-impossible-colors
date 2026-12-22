# Impossible Colors — spec

Kotlin port of the Kivy app <https://github.com/caveeagle/android-app-impossible-colors> (v1.4.0), keeping its behaviour.

- Name **Impossible Colors**, package `org.caveeagle.impossiblecolors` (same as the Kivy app; the old one must be uninstalled first — different signing key).
- Signed with the shared release key. Development versions 0.x; the version the user approves becomes **2.0.0**.
- Kotlin + framework Views, `minSdk 27`, portrait only, English UI.
- Fullscreen: status bar and navigation bar hidden (immersive sticky, bars reappear temporarily on an edge swipe), also while dialogs are open.

## Main screen
- Whole screen is a black drawing area; the top bar is drawn over it.
- Two circles, radius = 0.25 × screen width, both centred horizontally.
- `offset` = distance from the screen centre to each circle centre: top circle at `h/2 − offset`, bottom at `h/2 + offset` (h = full screen height).
- Default `offset = h/4`; clamped to `[0, h/2]`.
- Top circle is drawn first, then the bottom one. Where they overlap, the exact intersection (lens) is filled with the pair's `mix` colour; a pair without `mix` shows the bottom circle over the top one (as in the original).
- One-finger vertical drag anywhere except the top-bar buttons: `offset = offsetAtTouchDown + (touchDownY − currentY)` — finger up moves the circles apart 1:1 per circle, finger down brings them together. Horizontal movement is ignored; extra fingers are ignored.

## Top bar
- `Menu` button 120×56 dp in the top-left corner, `Exit` button 120×56 dp in the top-right corner, logo (`logo.png` from the original) 56×56 dp centred at the top.

## Dialogs (dark Android dialogs)
- **Menu** (320×320 dp): `Colors`, `Info`, `About`, `Back`. Colors/Info/About close the menu and open their own dialog (their Back returns to the main screen).
- **Colors** (60% × 70% of the screen): scrollable list of the pairs, current one highlighted; a tap applies the pair at once and saves it; the dialog stays open until `Back`. Transparent background and **no dimming** behind it, so the circles stay visible at full brightness.
- **Info** (90% × 90%): title "Impossible Colors (Forbidden Colors)", scrollable text from `info.txt` (bold/italic markup), `Back`.
- **About** (75% × 75%): centred text from `about.txt` (application, author, version from `BuildConfig.VERSION_NAME`), logo below, `Back`.
- Every dialog also closes on an outside tap and on the system Back key.

## Exit
- `Exit` saves `offset`, then `finishAndRemoveTask()`.
- System Back on the main screen closes the app **without** saving `offset` (as in the original).

## Data
- `assets/config.json` — read-only list of pairs: `id`, `title`, `top`, `bottom`, optional `mix` (RGB arrays). `mix` is precomputed offline with `tools/paint_mix.py` ("paint, strong" RYB mixing, Gossett & Chen 2004 model).
  - Strict validation (since 2.0.1): valid JSON list, not empty; each pair has non-empty text `id`/`title`, unique `id`; every colour is exactly 3 whole numbers 0..255.
  - Any problem stops the app with `InvalidConfigException("Invalid data in config.json: <what exactly>")` — no built-in fallback pairs; the file is bundled, so this is caught on the first emulator run after an edit. `tools/paint_mix.py` runs the same checks with the same messages.
- `assets/info.txt`, `assets/about.txt` — texts with Kivy-style `[b]`/`[i]` markup; `{version}` in `about.txt` is replaced by the app version.
- `SharedPreferences` file `settings`:
  - `scheme` (string, default `yb`) — saved immediately on selection; an unknown id falls back to the first pair.
  - `offset` (float, pixels, default 0) — saved only by `Exit`; on start it is used only if `> 0`, otherwise the default `h/4` (as in the original).

## Icon
- The original `icon.png` (512×512) as is, scaled to the standard launcher sizes (legacy square icon, same look as the Kivy app).
