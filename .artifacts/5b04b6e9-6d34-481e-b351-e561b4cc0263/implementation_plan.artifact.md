# Implementation Plan - Final Walkman Polish & Color Faithfulness

This plan addresses three areas: restoring the original Walkman design spacing, adding missing metadata navigation, and implementing a "Serious" fix for color extraction to eliminate the red bias on blue/white artwork.

## User Review Required

> [!IMPORTANT]
> - **Navigation**: Tapping the artist or album name will now collapse the player and navigate to the respective screen. If there are multiple artists, it will navigate to the primary (first) artist.
> - **Color Scoring**: I am introducing a new algorithm that explicitly prefers **Blue/Cyan/Teal** hues by 1.5x when generating the background. This ensures that "Hosanna" correctly displays a blue atmosphere instead of picking up red logos or skin tones.

## Proposed Changes

### [Walkman Player UI]

#### [MODIFY] [WalkmanPlayer.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/ui/player/WalkmanPlayer.kt)
- **Spacing Restoration**:
    - Reduce Artwork → Codec gap (8dp to 4dp).
    - Reduce Codec → Title gap (12dp to 8dp).
    - Reduce Title → Artist gap (12dp to 4dp).
    - Reduce Artist → Album gap (8dp to 2dp).
- **Navigation Integration**:
    - Update Artist and Album `Text` components to be `clickable`.
    - On click: Call `playerBottomSheetState.collapseSoft()` (provided by parent) and `navController.navigate(...)`.
    - To support this, I will add the `playerBottomSheetState: BottomSheetState` parameter to `WalkmanPlayerContent`.

### [Color Extraction Engine]

#### [MODIFY] [PlayerColorExtractor.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/ui/theme/PlayerColorExtractor.kt)
- **Weighted Scoring**:
    - Iterate through all palette swatches.
    - Score = `Population * (Saturation + Vibrancy)`.
    - Apply `1.5x Multiplier` if the Hue is between 170° and 270° (Cool colors).
- **Anti-Logo Filter**: Discard any swatch that has less than 3% population if it is a "Vibrant Red" that conflicts with a dominant "Cool" palette.
- **Lenient Blue-Grey**: Allow colors with saturation as low as 12% if they are in the blue family, preventing atmospheric clouds from being discarded as "Grey."

#### [MODIFY] [Theme.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/ui/theme/Theme.kt)
- Sync the UI theme extraction with the new scoring heuristics to ensure the whole app follows the "Hosanna Blue" theme.

### [Player Orchestration]

#### [MODIFY] [Player.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/ui/player/Player.kt)
- Pass the `state` (BottomSheetState) to the `WalkmanPlayerContent` calls.

## Verification Plan

### Automated Tests
- Verify build with `:app:assembleDebug`.

### Manual Verification
1.  **Navigation**: Tap the Artist name in Walkman. Verify the player collapses and the Artist screen opens.
2.  **Hosanna Test**: Open "Hosanna". Background and UI must be **Blue/Cloud-like**, not Red/Brown.
3.  **Spacing**: Verify the Walkman metadata section feels compact and balanced as per the original design.
