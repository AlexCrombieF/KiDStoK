# KiDStoK

An Android digital-wellbeing app for kids that interleaves short learning tasks into
time spent scrolling supported apps (e.g. TikTok). While a child scrolls, an
**Accessibility Service** counts swipes; every *N* swipes it draws a full-screen
**overlay** with a maths/language task. Correct → keep scrolling. Wrong too many
times → configurable behaviour (reveal answer, lock cooldown, or easier task).

> ⚠️ The goal is **not** to block TikTok — it's to add low-friction learning moments
> to time kids would spend anyway. Parents/teachers control the rules.

---

## What's built

### v0.1 — vertical slice (brief §5)
- Accessibility service detects supported apps + counts swipes (debounced,
  vertical-only on API 28+), with a **time-based fallback** for when TikTok
  emits no scroll events.
- Full-screen task overlay via `TYPE_ACCESSIBILITY_OVERLAY` (Compose).
- Attempts flow with all three failure policies (reveal / lock / easier).
- PIN-gated parent settings; tasks loaded from bundled JSON content packs.

### v0.2 — teacher packs & student experience
- **Teacher Mode** (PIN-gated): create/edit content packs **in the app** —
  multiple choice, numeric, or text tasks with difficulty, age band, and an
  explanation shown to the child.
- **Share packs as files**: export any pack to a JSON file (send it via email/
  Drive/WhatsApp), import a pack file on another device. Same schema as the
  bundled packs; imports are validated with friendly error messages.
- **Hot reload**: the running service picks up new/edited packs automatically.
- **Adaptive difficulty**: per subject, sustained success (≥80% over recent
  tasks) raises the difficulty target, struggling (≤40%) lowers it. Toggleable
  in Parent Settings.
- **Built-in Language pack** (spelling, opposites, plurals, grammar) + a bigger
  Maths pack with a 1–5 difficulty spread.
- **Correct-answer celebration** with the task's explanation, auto-dismissing.
- **Persistent progress**: per-day, per-subject counters survive restarts;
  home screen shows today + recent days.
- **Full parent controls**: failure policy, cooldown length, age band,
  adaptive toggle, watched apps (TikTok/Instagram), change PIN.
- **"Try a sample task"**: preview the real overlay in-app — no TikTok or
  permissions needed. Great for testing and for teachers checking their tasks.

---

## Architecture

Single Gradle module (`:app`), with packages mirroring the brief's intended
`:core` / `:service` / `:app` split so extracting modules later is mechanical:

```
com.kidstok
├── core
│   ├── model      Task, ContentPack, ParentSettings, enums   (pure Kotlin, no Android)
│   ├── engine     TaskEngine (adaptive), AttemptController    (pure Kotlin, unit-tested)
│   └── content    ContentRepository, PackValidator
├── data           SettingsRepository (DataStore), PackStore (teacher packs),
│                  ProgressStore + SessionLog (persistent progress)
├── service        SwipeMonitorService (AccessibilityService),
│                  OverlayManager, OverlayHost, OverlayUiState
└── ui             MainActivity, ParentSettingsScreen, PinGate, SampleTaskPreview,
    ├── overlay    TaskOverlay (Compose)
    └── teacher    TeacherModeScreen, PackEditorScreen
```

`core.model` and `core.engine` have **no Android imports** — the same content/logic
can later drive a web/revision build. Content lives in
`app/src/main/assets/content/*.json` (built-in) and `filesDir/packs/*.json`
(teacher-created/imported).

## Content pack schema

Teacher-exported files and bundled assets use the same JSON:

```json
{
  "id": "teacher-abc123",
  "title": "Year 3 Times Tables",
  "source": "teacher",
  "subjects": ["MATHS"],
  "tasks": [
    {
      "id": "t-1",
      "subject": "MATHS",
      "type": "MULTIPLE_CHOICE",
      "ageBandMin": 7, "ageBandMax": 9,
      "difficulty": 2,
      "prompt": "What is 3 × 8?",
      "choices": ["21", "24", "27", "32"],
      "answer": "24",
      "explanation": "3 × 8 = 24."
    }
  ]
}
```

`type` is `MULTIPLE_CHOICE` | `NUMERIC_INPUT` | `TEXT_INPUT`; `choices` is null
for the input types. `difficulty` is 1–5 (used by adaptive difficulty).

---

## How to run it

You need **Android Studio** (free, bundles its own JDK) and an Android phone
or emulator (min Android 8.0 / SDK 26).

1. **Clone & open**: `git clone https://github.com/AlexCrombieF/KiDStoK.git`,
   then in Android Studio: *Open* → select the `KiDStoK` folder. Wait for the
   first Gradle sync (it downloads dependencies). The Gradle wrapper is
   committed, so `./gradlew` builds work straight from a clone.
2. **Run**: pick your device in the toolbar and press ▶ (Run 'app').
   - Real phone: enable *Developer options → USB debugging*, plug in via USB.
   - Emulator: create one via *Device Manager* (pick a Play Store image if you
     want to install TikTok on it).
3. **Quickest test — no TikTok needed**: tap **"Try a sample task"** on the
   home screen. That's the real overlay + real content, in-app.
4. **Full test with TikTok**:
   - On the home screen, grant **Accessibility** (enables the swipe monitor)
     and **Display over other apps**.
   - Open TikTok and scroll — after 5 swipes (default) the task overlay appears.
   - Watch it live: `adb logcat -s KiDStoK/Service KiDStoK/Session OverlayManager`
5. **Teacher Mode**: home → *Teacher Mode* → enter/create the PIN → *New pack*.
   Add tasks, save — the service uses them on the next trigger. *Export* writes
   a JSON file you can share; *Import* loads one you received.
6. Unit tests: `./gradlew :app:testDebugUnitTest`

---

## Known risks & limitations (read before relying on this)

- **`TYPE_VIEW_SCROLLED` is an unreliable swipe counter.** It fires many times per
  fling (we debounce to ~1 per gesture), can fire for horizontal scroll (we filter
  by `scrollDeltaY` on API 28+), and **TikTok's feed often emits no scroll events**
  (verified on Android 14: synthetic swipes emitted none; real finger swipes did).
  Three-layer strategy in `SwipeMonitorService`, all verified against real TikTok:
  1. real scroll events when the app provides them;
  2. debounced `TYPE_WINDOW_CONTENT_CHANGED` events as a swipe proxy when it
     doesn't (TikTok emits ~one per video advance; suppressed while real scroll
     events are flowing so a gesture is never counted twice);
  3. the ~90s time-based fallback as a last resort.
  Known trade-off: in proxy mode, live UI updates (like-counters) can also count,
  so passive watching may accumulate "swipes" — acceptable for the MVP, and a
  per-task minimum interval is the planned refinement.
- **The soft keyboard and system UI are ignored for app-switch detection** —
  otherwise opening the IME to type an answer dismissed the overlay (found on
  device). IME windows are identified via the accessibility window list because
  reading `ENABLED_INPUT_METHODS` throws `SecurityException` on targetSdk 34+.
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

Configurable in Parent Settings. TikTok (`com.zhiliaoapp.musically`,
`com.ss.android.ugc.trill`, `com.zhiliaoapp.musically.go`) is on by default;
Instagram (`com.instagram.android`) is a toggle.

## Roadmap (designed for, not yet built)

Cloud-synced teacher packs & an authoring portal (PackValidator is already the
shared rulebook), revision mode with exam-board packs, Room-backed session log +
parent dashboard across devices, more host apps (YouTube/Reddit), richer adaptive
tuning. See brief §9.
