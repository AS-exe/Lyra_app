# Implementation Plan - Dedicated Mini Player Styles

This plan introduces a dedicated "Mini Player Style" setting in the appearance options, allowing users to choose between the legacy "Ordinary" style, the floating "Pill" style, and a new "Sleek Card" style.

## User Review Required

> [!IMPORTANT]
> The "Use New Mini Player Design" toggle will be replaced by a selection list.
> The new "Sleek Card" style will combine the best of both worlds: a modern floating card with a linear progress bar and standard rounded artwork.

## Proposed Changes

### Configuration & Settings

#### [MODIFY] [PreferenceKeys.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/constants/PreferenceKeys.kt)
- Define `MiniPlayerStyle` enum:
  ```kotlin
  enum class MiniPlayerStyle {
      ORDINARY, // Legacy flat bar
      FLOATING, // Velune-style floating pill
      SLEEK,    // New Lyra-style floating card
  }
  ```
- Add `MiniPlayerStyleKey = stringPreferencesKey("miniPlayerStyle")`.

#### [MODIFY] [AppearanceSettings.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/ui/screens/settings/AppearanceSettings.kt)
- Replace `useNewMiniPlayerDesign` switch with `EnumListPreference` for `MiniPlayerStyle`.

### UI Components

#### [MODIFY] [MiniPlayerComponents.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/ui/player/MiniPlayerComponents.kt)
- Add `SleekMiniPlayerContent` composable:
    - Left: Rounded square artwork (12dp).
    - Center: Title and Artist (Adaptive contrast).
    - Right: Play/Pause and Next buttons.
    - Bottom: Sleek `LinearProgressIndicator`.

#### [MODIFY] [MiniPlayer.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/ui/player/MiniPlayer.kt)
- Add `SleekMiniPlayer` wrapper composable.
- Refactor `MiniPlayer` to branch based on `MiniPlayerStyle`.

#### [MODIFY] [Player.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/ui/player/Player.kt)
- Update background logic in `BottomSheetPlayer` to treat both `FLOATING` and `SLEEK` as "new" styles for smooth transitions.

## Design Suggestions

- **Visual Balance:** The "Sleek" style will use a 12dp corner radius for artwork, making it consistent with the "Metro" and "Walkman" player styles.
- **Interactive Feedback:** The linear progress bar will use the primary theme color, giving immediate visual feedback on playback status.
- **Gesture Support:** I will wrap the "Sleek" content in `SwipeableMiniPlayerBox` so that users can still swipe left/right to skip tracks, maintaining feature parity with the Velune pill.
- **Compactness:** The "Sleek" card will be slightly less tall than the pill, giving more breathing room to the content behind it.


### Automated Tests
- Build check to ensure no regression in settings or UI logic.
- `analyze_file` on all modified files.

### Manual Verification
- Verify that selecting "Ordinary" restores the legacy flat bar.
- Verify that "Floating" retains the current pill design.
- Verify that "Sleek" displays the new card design with linear progress.
- Ensure all controls (Play, Pause, Swipe, Next) work identically across all styles.
