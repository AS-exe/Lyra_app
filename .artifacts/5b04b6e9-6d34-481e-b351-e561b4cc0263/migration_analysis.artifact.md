# Migration Analysis: Lyra Listen Together Infrastructure

This document outlines the strategy for migrating the "Listen Together" online backend from the legacy Velune infrastructure to a new Lyra-owned production environment, while preserving the existing Android synchronization logic.

## 1. Unchanged Android Classes
These classes define the protocol, clock synchronization, and local playback logic. They are robust and will remain 100% unchanged:
- [TogetherModels.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherModels.kt): Core data models (`TogetherTrack`, `TogetherRoomState`).
- [TogetherMessages.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherMessages.kt): Protocol definitions and message types.
- [TogetherJson.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherJson.kt): Shared Kotlinx Serialization configuration.
- [TogetherClock.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherClock.kt): NTP-based latency compensation logic.
- [TogetherLink.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherLink.kt): Deep link and compact code encoding/decoding.
- [TogetherServer.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherServer.kt): Local LAN hosting server.
- [TogetherGuestPlaybackPlanner.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherGuestPlaybackPlanner.kt): Heuristics for applying remote state to local player.

## 2. Modified Android Classes
These classes require logic adjustments to interact with the new backend:
- [MusicService.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/playback/MusicService.kt):
    - Remove hardcoded "Velune" tokens.
    - Update `startTogetherOnlineHost` and `joinTogetherOnline` to use the new authentication flow.
- [TogetherClient.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherClient.kt):
    - Update WebSocket connection headers and URL resolution logic.
- [TogetherOnlineHost.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherOnlineHost.kt):
    - Update relay handshake and connection state management.

## 3. Replaced Android Classes
- [TogetherOnlineEndpoint.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherOnlineEndpoint.kt): Replaced with a dynamic configuration provider that points to the Lyra production URL.
- [TogetherOnlineApi.kt](file:///C:/Users/abhij/AndroidStudioProjects/Lyra1/app/src/main/kotlin/com/nikhil/yt/together/TogetherOnlineApi.kt): Replaced with a more resilient implementation that uses modern Ktor features and handles the new session lifecycle.

---

## 4. Lyra Backend Design (Relay Architecture)
The new backend will be a **Stateless Proxy Relay** implemented in Go or Node.js, fully compatible with the existing JSON protocol.

### REST Endpoints
| Endpoint | Method | Description |
| :--- | :--- | :--- |
| `/v1/together/sessions` | `POST` | Creates a new room. Returns `sessionId`, `hostKey`, and `joinCode`. |
| `/v1/together/sessions/resolve` | `POST` | Resolves a `joinCode` to a `sessionId` and `guestKey`. |

### WebSocket Endpoint
- `GET /v1/together/ws`
- **Query Params**: `sessionId`, `key` (hostKey or guestKey).
- **Behavior**: Acts as a room-based pub/sub. The Host broadcasts to all Guests. Guests send requests only to the Host.

---

## 5. Communication Flow

1.  **Host Creation**:
    *   App calls `POST /sessions` -> Receives `sessionId` and `hostKey`.
    *   App establishes WebSocket to `/ws?sessionId={id}&key={hostKey}`.
2.  **Guest Join**:
    *   App calls `POST /sessions/resolve` with `code` -> Receives `sessionId` and `guestKey`.
    *   App establishes WebSocket to `/ws?sessionId={id}&key={guestKey}`.
3.  **Synchronization**:
    *   Host broadcasts `RoomStateMessage` through the WebSocket relay.
    *   Relay identifies all connections in the same `sessionId` and forwards the message.
    *   Guests receive the state and apply it locally using `TogetherClock`.
4.  **Heartbeats**:
    *   App sends `HeartbeatPing` every 2 seconds.
    *   Relay returns `HeartbeatPong` immediately to maintain connection and measure RTT.

---

## 6. Velune Infrastructure Redirection Points

| Location | Original Dependency | Redirection Plan |
| :--- | :--- | :--- |
| `TogetherOnlineEndpoint.kt` | `velune-server.onrender.com` | Update to `api.lyra-music.app` (or equivalent). |
| `MusicService.kt:L1294` | `VeluneAdminToken` | Move to a secure `BuildConfig` or fetch from remote config. |
| `MusicService.kt:L1428` | `velune_server_token` | Standardize on a unified "Together Service Token". |
| `TogetherMessages.kt` | Velune Protocol Header | Maintain compatibility but update `User-Agent`. |

---

## 7. Phased Migration Plan

### Phase 1: Endpoint & Auth Abstraction
*   **Goal**: Decouple the code from Velune URLs and tokens.
*   **Work**: Create a `TogetherConfig` class to provide URLs and tokens. Update `TogetherOnlineEndpoint` to use this config.
*   **Status**: Compiles, still points to Velune (functionality preserved).

### Phase 2: Lyra API Client Implementation
*   **Goal**: Implement the new REST client in `TogetherOnlineApi.kt`.
*   **Work**: Support the new session creation and resolution JSON schemas.
*   **Status**: Compiles, feature-flagged.

### Phase 3: WebSocket Relay Switch
*   **Goal**: Redirect WebSocket connections to Lyra relay.
*   **Work**: Update `TogetherClient` and `TogetherOnlineHost` to use the Lyra `/ws` endpoint.
*   **Status**: Compiles, Online mode transitions to Lyra.

### Phase 4: Cleanup & Hardening
*   **Goal**: Remove legacy code and improve resilience.
*   **Work**: Delete old Velune-specific logic. Add retry-on-reconnect logic to the WebSocket layer.
*   **Status**: Final production state.
