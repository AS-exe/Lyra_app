# Implementation Plan - Verification and Robust Connection of Update Screen

This plan details the steps to verify the connection between the Update screen and the backend, and to fix issues found during the code review—specifically around version comparison and string normalization.

## User Review Required

> [!IMPORTANT]
> The `versionName` in `build.gradle.kts` currently has a trailing space (`"1.1.2 "`). This will cause string comparison with GitHub version strings (e.g., `"1.1.2"`) to fail. I will implement string normalization (trimming and 'v' prefix removal) to ensure the comparison works correctly.

## Proposed Changes

### Update Logic Improvements

#### [MODIFY] [UpdateScreen.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/ui/screens/settings/UpdateScreen.kt)
- Update the `isUpToDate` logic to use a helper function that normalizes version strings.
- Normalize `currentVersion` and `latestVersion` by trimming whitespace and removing the 'v' prefix if present.

#### [MODIFY] [UpdateNotificationManager.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/utils/UpdateNotificationManager.kt)
- Update the background check logic to use the same normalization for consistency.

### Verification of Connections

- **Current Version**: Verified as backed by `BuildConfig.VERSION_NAME`.
- **Primary Button**: Verified as triggering `Updater.getLatestReleaseInfo()`.
- **Download Logic**: Verified as using system `DownloadManager` with `Updater.getLatestDownloadUrl()`.
- **Install Logic**: Verified as using `FileProvider` to launch the APK installer.
- **Auto-Update Toggle**: Verified as connected to `EnableUpdateNotificationKey`.
- **What's New**: Verified as displaying `releaseNotes` from the backend.

## Verification Plan

### Automated Tests
- Run `:app:assembleDebug` to ensure compilation.

### Manual Verification
- Inspect the code changes to ensure normalization handles trailing spaces and 'v' prefixes.
- Verify that no UI elements are using hardcoded mock data for update status.
