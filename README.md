# Dual Screen Reader

An Android sample that renders **different content on both physical screens of a
book-style foldable at the same time**: the book's text on the unfolded inner screen,
and its cover art and reading progress on the outer cover screen.

This is not App Continuity (moving one UI between screens) and not split-screen
multi-window. The app drives a second display surface from the same process.

## How it works

```
MainActivity (inner display: page text)
 ├─ WindowInfoTracker ──► Posture (Unfolded / Folded / NoHinge)
 └─ CoverScreenCoordinator  — decides whether and how to light up the cover
     ├─ RearDisplayPresenter       (preferred)  WindowAreaController
     │     OPERATION_PRESENT_ON_AREA on the TYPE_REAR_FACING window area
     └─ SecondaryDisplayPresenter  (fallback)   DisplayManager + Presentation
           on the first non-host display (PRESENTATION category first)
         └─ CoverContent  — cover_book.xml, inflated with the target display's context
```

| Concern | Where |
|---|---|
| Fold posture (`FoldingFeature`, `WindowLayoutInfo`) | `posture/Posture.kt`, `MainActivity.observePosture()` |
| Finding the cover display (`DisplayManager`, `DisplayListener`) | `cover/SecondaryDisplayPresenter.kt` |
| Showing content on another `Display` (`Presentation`) | `cover/CoverPresentation.kt` |
| Powering the cover panel on while the device is open | `cover/RearDisplayPresenter.kt` |
| Choosing a backend and reacting to changes | `cover/CoverScreenCoordinator.kt` |

### Lifecycle rules

* The cover is driven only while the activity is **STARTED** and the device is **not folded**.
  In `onStop` the coordinator closes the session or presentation, so the cover goes back
  to the system.
* `Posture.Folded` means a hinge was reported earlier and is now missing: the app is
  running on the cover itself, so there is nothing to mirror to.
* Page turns call `cover.state = …`, which updates the live cover view directly and
  does not recreate it.
* The activity handles fold and unfold configuration changes itself (`android:configChanges`),
  so an active cover session survives a posture change.

## Keeping the cover screen on

OEMs turn the cover panel off when the device is unfolded. There are only two
supported ways to override this from a third-party app:

1. **`WindowAreaController.presentContentOnWindowArea`** (rear-display presentation). The
   OEM's WindowManager Extensions power the cover panel on for the session and turn it
   off when the session ends. This is the path that reaches the real cover screen on
   foldables that support it, such as Pixel Fold and the Pixel Fold emulator. On Samsung
   devices, it works only if the One UI build's Extensions report
   `WINDOW_AREA_STATUS_AVAILABLE`. The status line in the app shows the reported value.
2. **`FLAG_KEEP_SCREEN_ON` on the window that lives on that display.** Both backends set it
   (the `Presentation` window flag, and `keepScreenOn` on the rear session's view).

The guide also proposes `SCREEN_BRIGHT_WAKE_LOCK` / `ACQUIRE_CAUSES_WAKEUP` wake locks.
This sample does **not** use them:

* They have been deprecated since API 17 in favour of `FLAG_KEEP_SCREEN_ON`.
* `PowerManager` wake locks apply to the whole device. No public API ties a wake lock
  to a single `Display`.

Samsung "Dual Preview" and "Rear Cam Selfie" are private system and camera features
with no public SDK. Any OEM-specific hook would go in a third `CoverScreenPresenter`
implementation, with no changes needed in the rest of the app.

## Building and running

Requirements: Android Studio Ladybug or newer, JDK 17+, Android SDK 35.

```
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

Ways to test:

* **Pixel Fold / Pixel 9 Pro Fold emulator (API 34+).** Unfold the emulator. If the rear
  display area is available, the cover appears on the outer display ("Cover screen
  active (WindowArea rear display)").
* **Any emulator or phone.** In Developer options, turn on *Simulate secondary displays*.
  The app falls back to the `Presentation` backend and shows the cover in the simulated
  display window ("Presentation on display N").
* **Galaxy Z Fold.** Check the status line. `rear display status: WINDOW_AREA_STATUS_UNSUPPORTED`
  means the One UI build does not expose rear-display presentation to third-party apps.

## Versions

AGP 8.7.3 · Kotlin 2.0.21 · Gradle 8.14.3 · `androidx.window:window` 1.3.0 · minSdk 26 · targetSdk 35.
The WindowArea APIs are `@ExperimentalWindowApi`. The opt-in is set module-wide in `app/build.gradle.kts`.
