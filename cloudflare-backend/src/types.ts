export interface TogetherOnlineCreateSessionRequest {
    hostDisplayName: string;
    settings: TogetherRoomSettings;
}

export interface TogetherOnlineCreateSessionResponse {
    sessionId: string;
    code: string;
    hostKey: string;
    guestKey: string;
    wsUrl: string;
    settings: TogetherRoomSettings;
}

export interface TogetherOnlineResolveRequest {
    code: string;
}

export interface TogetherOnlineResolveResponse {
    sessionId: string;
    guestKey: string;
    wsUrl: string;
    settings: TogetherRoomSettings;
}

export interface TogetherRoomSettings {
    allowGuestsToAddTracks: boolean;
    allowGuestsToControlPlayback: boolean;
    requireHostApprovalToJoin: boolean;
}

export type ServerRole = "HOST" | "GUEST";

export type TogetherMessage =
    | ClientHello
    | ServerWelcome
    | ServerError
    | RoomStateMessage
    | ControlRequest
    | AddTrackRequest
    | JoinDecision
    | JoinRequest
    | ParticipantJoined
    | ParticipantLeft
    | HeartbeatPing
    | HeartbeatPong
    | ClientLeave
    | KickParticipant
    | BanParticipant;

export interface ClientHello {
    type: "client_hello";
    protocolVersion: number;
    sessionId: string;
    sessionKey: string;
    clientId: string;
    displayName: string;
}

export interface ServerWelcome {
    type: "server_welcome";
    protocolVersion: number;
    sessionId: string;
    participantId: string;
    role: ServerRole;
    isPending: boolean;
    settings: TogetherRoomSettings;
}

export interface ServerError {
    type: "server_error";
    sessionId?: string | null;
    message: string;
    code?: string | null;
}

export interface RoomStateMessage {
    type: "room_state";
    state: any;
}

export interface ControlRequest {
    type: "control_request";
    sessionId: string;
    participantId: string;
    action: any;
}

export interface AddTrackRequest {
    type: "add_track_request";
    sessionId: string;
    participantId: string;
    track: any;
    mode: "PLAY_NEXT" | "ADD_TO_QUEUE";
}

export interface JoinDecision {
    type: "join_decision";
    sessionId: string;
    participantId: string;
    approved: boolean;
}

export interface JoinRequest {
    type: "join_request";
    sessionId: string;
    participant: any;
}

export interface ParticipantJoined {
    type: "participant_joined";
    sessionId: string;
    participant: any;
}

export interface ParticipantLeft {
    type: "participant_left";
    sessionId: string;
    participantId: string;
    reason?: string | null;
}

export interface HeartbeatPing {
    type: "heartbeat_ping";
    sessionId: string;
    pingId: number;
    clientElapsedRealtimeMs: number;
}

export interface HeartbeatPong {
    type: "heartbeat_pong";
    sessionId: string;
    pingId: number;
    clientElapsedRealtimeMs: number;
    serverElapsedRealtimeMs: number;
}

export interface ClientLeave {
    type: "client_leave";
    sessionId: string;
    participantId: string;
}

export interface KickParticipant {
    type: "kick";
    sessionId: string;
    participantId: string;
    reason?: string | null;
}

export interface BanParticipant {
    type: "ban";
    sessionId: string;
    participantId: string;
    reason?: string | null;
}
