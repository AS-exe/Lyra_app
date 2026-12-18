# Implementation Plan — Interface Styles (Lyra Signature)

This plan details how to introduce the **Lyra Signature** interface style while preserving the **Lyra Classic** style as the fallback and maintaining strict decoupling from other customization layers (Full-screen player, mini-player, background, and color theme).

## 1. Preferences & Enums
- **`PreferenceKeys.kt`**: Introduce `InterfaceStyleKey` (String) and `InterfaceStyleMigrationKey` (Boolean) DataStore keys, alongside the `InterfaceStyle` enum (`LYRA_CLASSIC`, `LYRA_SIGNATURE`).

## 2. Reusable Token Architecture
- **`InterfaceStyles.kt`** (New File): Introduce `InterfaceTokens`, an `@Immutable` data class holding:
  - `cardShape`, `listCardShape`, `thumbnailShape`
  - `cardElevation`
  - `surfaceContainerColor`
  - `headerStyle`, `textStyleTitle`, `textStyleSubtitle`
  - `itemSpacing`, `itemPadding`
- Export a `LocalInterfaceTokens` `staticCompositionLocalOf`.
- Create factory functions for `classicInterfaceTokens()` and `signatureInterfaceTokens()`.
  - **Lyra Classic**: Retains exact 0.dp elevations, standard title sizes, and `surfaceContainer` colors.
  - **Lyra Signature**: Uses `16.dp` rounded cards, `2.dp` elevations, `surfaceContainerHigh` colors, wider spacing, and bold/premium typography.

## 3. Theme Injection
- **`Theme.kt`**: Update `VeluneTheme` to accept `interfaceStyle` and inject `LocalInterfaceTokens provides resolveInterfaceTokens(interfaceStyle)` into the composition.
- **`MainActivity.kt`**: Read `InterfaceStyleKey` from DataStore. Pass it down to `VeluneTheme`. Include a one-time migration that checks if the user is new (defaults to `LYRA_SIGNATURE`) or an existing user upgrading (defaults to `LYRA_CLASSIC`).

## 4. UI Component Integration
- **`Items.kt`**: Update `GridItem` and `ListItem` root containers to consume `LocalInterfaceTokens.current`.
  - `GridItem` will swap its `Column` for a `Surface` that respects the dynamic `cardShape` and `cardElevation`.
  - `ListItem` will adapt its padding, shape, and text styles to match the active style.

## 5. Settings Screen
- **`AppearanceSettings.kt`**: Read `InterfaceStyleKey` and add an `EnumListPreference` letting the user toggle between "Lyra Classic" and "Lyra Signature" on the fly without a restart.

## User Review Required

> [!IMPORTANT]
> The previous messy attempt has been completely reverted. This plan isolates the interface tokens into a clean composition local architecture, avoiding scattered IF-conditions while guaranteeing independence from existing themes and playback states. Please review this plan, and I will proceed with surgical precision.