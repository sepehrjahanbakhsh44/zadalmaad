# Visual QA — ZadAlmaad

Scope: final visual quality gate for the Android app. This checklist is intentionally separate from release/build work. No APK was built as part of this phase.

## Static review findings (source inspection only)

Reviewed `MainActivity.kt` and `ZadAlmaadDesignSystem.kt` on `ui/design-system-foundation`.

1. **Language direction needs device verification and likely correction.** The activity currently sets the window decor layout direction to RTL unconditionally during startup. English screens contain some explicit LTR handling, but this is not a complete app-wide LTR strategy. Verify every screen in Persian, Arabic, and English; in English, check navigation order, back/forward affordances, icons, numbers, dates, and mixed-script text.
2. **Dark mode is heuristic rather than semantic.** `applyDarkTheme()` recolors text and drawable backgrounds based on luminance. This can miss custom drawables or recolor intentional light surfaces, icons, and status indicators incorrectly. The semantic dark palette exists, but static review shows the migration is not complete. Inspect every screen in dark mode rather than treating the presence of the palette as proof.
3. **Fixed geometry and accessibility scaling need real-device checks.** The layout helpers apply a screen-size responsive scale to dimensions and text, while the app also uses fixed-height regions. Verify that Android's system font-size/display-size settings do not cause clipping, overlap, truncated labels, or unreachable controls. Do not reduce system font scaling to make a screen pass.
4. **Remaining hardcoded colors are expected to be reviewed individually.** Static source inspection finds many explicit white/color values. Some are intentional (for example, text on a primary button); others may bypass semantic dark tokens. This count is not itself proof of a defect.

## Required device test matrix

Run the following on physical devices or representative emulators, recording device model, Android version, display size, system font scale, app language, and theme for each run.

| Dimension | Required coverage |
|---|---|
| Display size | Compact phone, standard phone, large phone; include a tablet/foldable if supported |
| Android | Minimum supported API, one middle API, latest supported API |
| Theme | Light and dark, including switching theme while the app is running |
| System font | Default, large, largest available accessibility size |
| Display size setting | Default and enlarged |
| Language | Persian (fa), Arabic (ar), English (en) |
| Text direction | RTL, LTR, and mixed Arabic/Persian/Latin numerals and URLs |

## Screen-by-screen checklist

- [ ] Splash and home: header safe areas, cutouts, quick-access cards, daily verse wrapping.
- [ ] Quran: Arabic shaping/diacritics, verse line breaks, translation alignment, font controls, reading progress.
- [ ] Prayers and ziyarat: long Arabic passages, Persian/English translations, card spacing, scroll position.
- [ ] Worship and daily reflection: long prompts, selected states, form controls, keyboard overlap.
- [ ] Dhikr counter: tap target size, counter legibility, reset/confirmation states.
- [ ] Calendar: month navigation, localized dates/digits, event labels, notification states.
- [ ] Settings: language/theme controls, labels at large font sizes, persistence after restart.
- [ ] About: long text wrapping, links, version/build metadata.

## Acceptance criteria

- No clipped, overlapping, or unexpectedly truncated essential text at any tested font scale.
- No horizontal overflow except where explicitly intended (for example, a horizontally navigable control).
- Persian and Arabic shaping, joining, diacritics, punctuation, and RTL ordering are correct.
- English is genuinely LTR, including navigation and mixed-direction content.
- All screens maintain readable contrast and distinguishable states in both themes.
- Controls remain visible, reachable, and operable with enlarged text and display size.
- System bars, display cutouts, keyboard, and gesture/navigation areas do not cover content.
- No regression in navigation, reading progress, counters, calendar actions, or settings persistence.

## Test evidence to attach before release

For every failed case, attach a screenshot and record the device/API, theme, language, font scale, display size, screen, and reproduction steps. Mark each checklist item as Pass, Fail, or Not Tested. A source review alone does not satisfy this gate.

## Current status

- Static source review: completed.
- Physical-device / emulator visual pass: not run in this phase.
- APK/build: intentionally not run, per request.
- Release gate: **not yet passed** until the device matrix and evidence are completed.
