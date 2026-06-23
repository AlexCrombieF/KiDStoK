# KiDStoK

An Android digital-wellbeing app for kids that interleaves short learning tasks into
time spent scrolling supported apps (e.g. TikTok). While a child scrolls, an
**Accessibility Service** counts swipes; every *N* swipes it draws a full-screen
**overlay** with a maths/language task. Correct → keep scrolling. Wrong too many
times → configurable behaviour (reveal answer, lock cooldown, or easier task).

This repo is the **MVP vertical slice** described in the build brief §5: a working
`swipe-count → overlay → single task → attempts → resolve` loop, content loaded
from JSON, with PIN-gated parent settings.

> ⚠️ The goal is **not** to block TikTok — it's to add low-friction learning moments
> to time kids would spend anyway. Parents/teachers control the rules.

---

## Status (what's built)

| Brief §5 item | Status |
|---|---|
| Accessibility service detects supported app + counts swipes (logs to Logcat) | ✅ |
| Overlay after N swipes with one task + input | ✅ |
| 3 attempts → correct dismisses & resets; exhausted → failure policy | ✅ |
| Parent settings (swipes, attempts, subjects), PIN-gated | ✅ |
| Tasks loaded from bundled JSON content pack (not hardcoded) | ✅ |
| Time-based fallback when scroll events are sparse/absent | ✅ |
| Unit tests for the pure-Kotlin core | ✅ |

---

## Architecture

Single Gradle module (`:app`) for now, with packages mirroring the brief's intended
`:core` / `:service` / `:app` split so extracting modules later is mechanical:

```
com.kidstok
├── core
│   ├── model      Task, ContentPack, ParentSettings, enums   (pure Kotlin, no Android)
│   ├── engine     TaskEngine, AttemptController               (pure Kotlin, unit-tested)
│   └── content    ContentRepository (loads JSON from assets)
├── data           SettingsRepository (DataStore), SessionLog
├── service        SwipeMonitorService (AccessibilityService),
│                  OverlayManager, OverlayHost, OverlayUiState
└── ui             MainActivity, ParentSettingsScreen, TaskOverlay (Compose)
```

`core.model` and `core.engine` have **no Android imports** — the same content/logic
can later drive a web/revision build. Content lives in `app/src/main/assets/content/*.json`.

---

## Build & run

Requires **Android Studio** (bundles JDK 17; system JDK 8 here is too old for AGP 8.5).

1. Open the project root in Android Studio. On first sync it generates the missing
   `gradle/wrapper/gradle-wrapper.jar` (not committed). If you build from CLI with a
   system Gradle ≥ 8, run `gradle wrapper --gradle-version 8.9` first.
2. Run the `app` config on a device/emulator (min SDK 26).
3. On the home screen, grant **both** permissions:
   - **Accessibility** → enables `SwipeMonitorService`.
   - **Display over other apps** (overlay fallback).
4. Open a supported app (TikTok) and scroll. After 5 swipes the task overlay appears.
   - Watch `adb logcat -s KiDStoK/Service KiDStoK/Session OverlayManager` to see swipe
     counts and the trigger fire.
5. **Parent Settings** are PIN-gated — first open prompts you to create a 4-digit PIN.

Run core tests: `./gradlew :app:testDebugUnitTest`

---

## Known risks & limitations (read before relying on this)

- **`TYPE_VIEW_SCROLLED` is an unreliable swipe counter.** It fires many times per
  fling (we debounce to ~1 per gesture), can fire for horizontal scroll (we filter
  by `scrollDeltaY` on API 28+), and **TikTok's video feed sometimes emits no scroll
  events at all**. The **time-based fallback** in `SwipeMonitorService` fires a task
  after ~90s in a supported app if swipe counting doesn't reach the threshold.
- **Overlay z-order.** We use `TYPE_ACCESSIBILITY_OVERLAY` (no `SYSTEM_ALERT_WINDOW`
  needed). Some OEM/secure surfaces can suppress it; the overlay permission + manifest
  `SYSTEM_ALERT_WINDOW` are kept for a `TYPE_APPLICATION_OVERLAY` fallback path.
- **A child can still press Home** to leave the host app; we intentionally don't trap
  the device. They've left TikTok, which is fine.
- **PIN tamper-resistance** is against a *child*, not a rooted device. Acceptable MVP
  threat model.
- **Google Play policy** ⚠️ Apps using `AccessibilityService` for non-accessibility
  purposes face **manual review and frequent rejection/removal**. Realistic
  distribution is sideload / MDM / Play "personal & family" with a strong in-listing
  disclosure. Plan for this early.
- **iOS is not feasible for per-swipe interruption.** Apple's Screen Time stack
  (FamilyControls / DeviceActivity / ManagedSettings) only allows app shielding and
  time/open-based limits — no scroll events, no arbitrary overlays. An iOS build would
  fall back to time-based or app-open-based gating.

## Supported host apps

Seeded in `ParentSettings.supportedApps`:
`com.zhiliaoapp.musically` (TikTok global), `com.ss.android.ugc.trill` (region variant),
`com.zhiliaoapp.musically.go` (TikTok Lite). Instagram (`com.instagram.android`) is
declared in `<queries>` but off by default.

## Roadmap (designed for, not yet built)

Age-range content filtering (stubbed via `ageBandMin/Max`), downloadable teacher packs,
revision mode, Room-backed `SessionLog` + parent dashboard, more host apps, adaptive
difficulty. See brief §9.
