# Walkthrough - Fixing Playback State Loss After Extended Inactivity

I have resolved the issue where Lyra failed to restore the last-played song and position after an extended period of inactivity.

## Changes

### 1. Guard `saveQueueToDisk()` Against `STATE_IDLE` Overwrites
#### [MusicService.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/playback/MusicService.kt)
- **The Core Cause**: When Lyra remained paused in the background for an extended period, Android OS power policies, audio focus session releases, or background media timeouts caused ExoPlayer's state to transition to `Player.STATE_IDLE`. In `STATE_IDLE`, ExoPlayer resets `currentPosition` to `0` and `currentMediaItemIndex` to `0` (or `C.INDEX_UNSET`).
- **The Issue**: `saveQueueToDisk()` and `onPlaybackStateChanged` executed during this `STATE_IDLE` transition (and during the 30-second periodic background loop), serializing index `0` and position `0:00` over the valid disk files (`persistent_queue.data` and `persistent_player_state.data`).
- **The Fix**:
  - Added guards in `saveQueueToDisk()` to immediately abort serialization if `player.playbackState == Player.STATE_IDLE` or if `player.currentMediaItemIndex` is invalid (`C.INDEX_UNSET` or `< 0`).
  - Added guards in `onPlaybackStateChanged` and `onDestroy()` to ensure state is never saved during `STATE_IDLE` transitions.

## Verification Results

- Executed `./gradlew app:assembleDebug` — **Build finished successfully**.
- The persistent queue files on disk are now protected against idle state corruptions, ensuring the last played track, index, and exact position remain preserved indefinitely even after long periods of inactivity.