# Smart Radio Quality & Lifecycle Investigation Report

## 1. Duplicate-Track Generation
* **Confirmed Root Cause (Metadata Duplication)**: `SmartRadioQueue.kt` deduplicates tracks using `pool.distinctBy { it.id }` and the `seenIds` set. However, YouTube frequently hosts multiple versions of the exact same song (e.g., Official Music Video, Official Audio, Lyrics Video) with different `id`s. Because deduplication strictly checks the YouTube Video ID, these identical songs bypass the filter and enter the queue.
* **Confirmed Root Cause (Pivot Stagnation)**: In `nextPage()`, if `fetchAndFilter(pivotEndpoint)` returns an empty list (e.g., if all fetched candidates are already in `seenIds`), `currentPivotId` is not updated. The next time `nextPage()` is called, it queries the exact same stagnant pivot, returning empty again, breaking endless scrolling.
* **Recommended Fix**: Fallback to checking a normalized `title` + `artist` combination in `seenIds` to catch duplicate songs with different video IDs. Ensure `currentPivotId` advances even if the immediate fetch yields low results.

## 2. Seed-Song Relevance
* **Confirmed Root Cause (Diluted Candidate Pool)**: In `fetchAndFilter`, the engine queries both the strict radio playlist (`RDAMVM`) and the generic "Up Next" endpoint (`WatchEndpoint(videoId = endpoint.videoId)`). The generic "Up Next" endpoint often aggressively converges on mainstream/popular hits rather than respecting the seed's niche genre. By blindly merging and shuffling both pools, highly relevant radio tracks are displaced by generic pop recommendations.
* **Recommended Fix**: Prioritize the `RDAMVM` results. Only fallback to `related` endpoints if the radio endpoint returns too few candidates.

## 3. Mood Relevance
* **Confirmed Root Cause (Lost Parameters)**: YouTube Music encodes mood filters (e.g., "Upbeat", "Chill", "Deep") in the `params` field of the `WatchEndpoint`.
* **Evidence**: In `SmartRadioQueue.kt` (Lines 37 & 54), the queue hardcodes its own endpoint:
  ```kotlin
  val radioEndpoint = WatchEndpoint(videoId = seed.id, playlistId = "RDAMVM${seed.id}")
  ```
  This completely drops the `params` field that might have been passed from the UI (like `YouTubeSongMenu`). Consequently, the candidate retrieval mechanism never sends the mood parameter to the YouTube API, forcing the radio into a generic mix.
* **Recommended Fix**: Modify `SmartRadioQueue` to accept an optional `params: String?` in its constructor, and inject `params = this.params` into the generated `WatchEndpoint`s.

## 4. Queue Lifecycle and Regeneration
* **Confirmed Root Cause (Loss of Endless State)**: When the queue is serialized and restored across app restarts (`QueueExt.kt`), `SmartRadioQueue` successfully restores the `restoredItems` and rebuilds `seenIds`. However, it loses its `lastArtistName` state, making it briefly susceptible to adding consecutive duplicate artists on the first `nextPage()` call post-restore.
* **Recommended Fix**: Persist or dynamically reconstruct `lastArtistName` from the last item in `restoredItems` during `getInitialStatus()` to maintain seamless consecutive-artist filtering across app restarts.

## Conclusion
The symptoms share overlapping root causes: **Strict ID-only deduplication** allows duplicate content, **hardcoded endpoints** destroy user mood preferences, and **blindly mixing generic "Up Next" results with Radio results** destroys seed-song relevance. These can be fixed natively within `SmartRadioQueue.kt` and `QueueExt.kt` without external dependencies.