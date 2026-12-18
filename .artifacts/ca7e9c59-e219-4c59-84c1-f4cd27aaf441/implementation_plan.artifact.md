# Mini Player UI Modification Plan

The goal is to update the Mini Player (specifically the "Sleek" style) by removing the redundant dedicated Play/Pause button on the right and replacing it with an "Add to Favourites" (Like) button. The Play/Pause functionality is already accessible by tapping the album artwork.

## Proposed Changes

### [Playback & UI]

#### [MODIFY] [MiniPlayerComponents.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/ui/player/MiniPlayerComponents.kt)
- **`SleekMiniPlayerContent`**:
    - Collect `currentSong` from `playerConnection` to track the "liked" state of the current track.
    - Remove the `IconButton` that handles Play/Pause in the right-side action button row.
    - Add a new `IconButton` (or use `MiniPlayerActionButtons`) that displays a heart icon (`R.drawable.favorite` / `R.drawable.favorite_border`) and calls `playerConnection.toggleLike()` when clicked.
    - Ensure the styling (size, padding, tints) remains consistent with the existing "Skip Next" button.

## Verification Plan

### Automated Tests
- None.

### Manual Verification
1.  Open the app and ensure the Mini Player is visible (Sleek style).
2.  Verify that the Play/Pause button on the right is gone.
3.  Verify that a "Heart" (Like) button is now present on the right, next to the "Skip Next" button.
4.  Tapping the artwork should still toggle Play/Pause.
5.  Tapping the heart button should correctly toggle the liked state of the song (check if it updates in the database/UI).
6.  Ensure the "Skip Next" button still works as expected.
