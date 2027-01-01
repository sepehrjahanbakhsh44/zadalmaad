# ZadAlMaad: staged Jetpack Compose migration

## Baseline findings

- The visible root `MainActivity.kt` is approximately 2,065 lines and builds
  Android Views programmatically.
- The Activity currently combines splash, home, Quran, dhikr, calendar,
  search, language selection, release notes, and persistence-related behavior.
- The visible root Gradle files declare Android and Kotlin plugins but do not
  declare Compose dependencies.
- The README describes the root source as an early scaffold and notes that
  several feature actions are placeholders.
- The GitHub Actions workflow extracts `ZadAlMaad_Android_Project.zip` and
  copies root source into that extracted project. The archive must be audited
  before modifying the production build.

## Architecture target

- UI: Jetpack Compose + Material 3
- State: ViewModel + StateFlow
- Domain: use cases for business rules where complexity warrants them
- Data: repositories and explicit data sources
- Local structured data: Room
- User preferences: DataStore
- Audio: AndroidX Media3
- Networking: Retrofit/OkHttp only for features that actually require a remote API
- Dependency injection: Hilt only when the dependency graph justifies it

## Migration sequence

1. Keep `main` untouched and develop on `migration/compose-home-prototype`.
2. Build the isolated home-screen prototype in `compose-prototype/`.
3. Verify APK build, RTL layout, font behavior, accessibility, and performance.
4. Audit the ZIP-based production Gradle project and its CI workflow.
5. Integrate Compose dependencies into the real app without changing package ID,
   signing configuration, or existing user data.
6. Extract the existing Activity's feature logic into screen-level ViewModels
   and repositories.
7. Replace screens incrementally, beginning with the home screen.
8. Add Room/DataStore/Media3 only alongside the corresponding implemented features.
9. Add unit/UI tests and compare release APK behavior before merging.

## Acceptance criteria

- The existing `main` branch remains unchanged until review and explicit merge.
- The prototype builds successfully in CI.
- Existing application ID and signing identity are preserved during integration.
- Arabic/Persian RTL, Persian digits, and the current visual identity are checked.
- Quran and supplication source texts are validated; no placeholder religious
  content is presented as authoritative.
- No screen is marked complete until its actions, persistence, and error states work.
