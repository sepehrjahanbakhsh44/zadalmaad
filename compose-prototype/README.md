# ZadAlMaad Compose Prototype

This is an isolated, buildable Jetpack Compose prototype for the ZadAlMaad home screen.

## Why it is isolated

The current production source is injected into a Gradle project extracted from
`ZadAlMaad_Android_Project.zip` by the existing GitHub Actions workflow. The
archive's internal project structure and dependency versions must be audited
before changing that production build. This prototype therefore lives in its
own Gradle project and does not replace or modify the existing app.

## Build

Requires JDK 17 and Android SDK platform 35.

```bash
cd compose-prototype
gradle assembleDebug
```

The APK is generated at
`app/build/outputs/apk/debug/app-debug.apk`.

## Current scope

- Persian, right-to-left home-screen layout
- Material 3 cards and a branded header
- Placeholder feature cards for Quran, prayers, dhikr, and calendar
- No production navigation, persistence, Quran content, audio, or backend calls

## Next integration steps

1. Build and inspect this APK on a physical Android device.
2. Compare layout and accessibility with the existing home screen.
3. Audit the archived Gradle project and move Compose dependencies into the real app.
4. Migrate one screen at a time while preserving the current app as a fallback.
