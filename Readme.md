## Impossible Colors (Forbidden Colors)

**Impossible colors** are subjective color sensations that cannot be experienced under normal vision. The technology for demonstrating impossible colors is based on **separate stimulation of each eye**. Each eye is presented with a pure, saturated color from an opponent pair (for example, yellow to one eye and blue to the other). There is no physical mixing of colors: each eye receives an independent signal. The brain tries to combine these incompatible inputs, which under certain conditions can lead to an unusual color perception.

In practice, **binocular rivalry** is most commonly observed—a rapid alternation of perception between one color and the other. However, with stable fixation, minimal eye movement, and proper stimulus geometry, some people briefly experience a new, “indescribable” color that cannot be matched to either of the originals.

This application implements this principle by displaying color stimuli as separate circles to each eye. It is designed for experimental demonstration of the peculiarities of human color perception and does not guarantee the same effect for all users.

## Version 2

Version 2.x is a rewrite of the original Python/Kivy app (up to v1.4.0, see tag `v1.4.0`) in Kotlin with plain Android Views.

- Android 8.1 (API 27) or newer; no Google services required.
- Ready-to-install signed APKs: [releases/](releases/).
- Drag a finger up or down to move the circles apart or together.
- Where the circles overlap, the intersection is filled with a paint-like mix of the pair's colors.
- Color pairs live in `app/src/main/assets/config.json`; after adding a pair, run `python3 tools/paint_mix.py` to compute its `mix` color and validate the file.
- Behaviour details: [SPEC.md](SPEC.md).

### Build

Requires JDK 17+ and the Android SDK (set `sdk.dir` in `local.properties` or `ANDROID_HOME`).

```
./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease    # needs the release signing key, see app/build.gradle.kts
```
