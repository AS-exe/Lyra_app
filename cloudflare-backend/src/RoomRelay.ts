import { DurableObject } from "cloudflare:workers";
import { Env } from "./RoomRegistry";
import { TogetherMessage, ClientHello, ServerWelcome, HeartbeatPing, HeartbeatPong, ServerRole, ServerError } from "./types";

interface SessionInfo {
    hostKey: string;
    guestKey: string;
    settings: any;
    code: string;
    createdAt: number;
}

interface Participant {
    id: string;
    role: ServerRole;
    ws: WebSocket;
}

export class RoomRelay extends DurableObject {
    private participants = new Map<string, Participant>();
    private _env: Env;

    constructor(ctx: DurableObjectState, env: Env) {
        super(ctx, env);
        this._env = env;
        this.ctx.storage.sql.exec(`
            CREATE TABLE IF NOT EXISTS RoomState (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                hostKey TEXT NOT NULL,
                guestKey TEXT NOT NULL,
                settingsJson TEXT NOT NULL,
                code TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                sessionId TEXT
            )
        `);
    }

    async fetch(request: Request): Promise<Response> {
        const url = new URL(request.url);

        if (request.method === "POST" && url.pathname === "/init") {
            const info = await request.json() as SessionInfo;
            const sessionId = url.searchParams.get("sessionId") || "unknown";
            this.ctx.storage.sql.exec(
                `INSERT OR REPLACE INTO RoomState (id, hostKey, guestKey, settingsJson, code, createdAt, sessionId) VALUES (1, ?, ?, ?, ?, ?, ?)`,
                info.hostKey, info.guestKey, JSON.stringify(info.settings), info.code, info.createdAt, sessionId
            );
            // Set alarm for 2 hours
            this.ctx.storage.setAlarm(Date.now() + 2 * 60 * 60 * 1000);
            return new Response("OK");
        }

        if (request.method === "GET" && url.pathname === "/info") {
            const result = this.ctx.storage.sql.exec(`SELECT * FROM RoomState WHERE id = 1`).toArray() as any[];
            if (result.length > 0) {
                const row = result[0];
                return new Response(JSON.stringify({
                    hostKey: row.hostKey,
                    guestKey: row.guestKey,
                    settings: JSON.parse(row.settingsJson),
                    code: row.code
                }), { status: 200, headers: { "Content-Type": "application/json" } });
            } else {
                return new Response("Not Found", { status: 404 });
            }
        }

        if (request.headers.get("Upgrade") === "websocket") {
            const pair = new WebSocketPair();
            const client = pair[0];
            const server = pair[1];

            this.ctx.acceptWebSocket(server);
            return new Response(null, { status: 101, webSocket: client });
        }

        return new Response("Method not allowed", { status: 405 });
    }

    private getRoomState(): any {
        const result = this.ctx.storage.sql.exec(`SELECT * FROM RoomState WHERE id = 1`).toArray();
        if (result.length > 0) return result[0];
        return null;
    }

    async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer) {
        // Push alarm forward 2 hours on any message
        this.ctx.storage.setAlarm(Date.now() + 2 * 60 * 60 * 1000);

        if (typeof message !== "string") return;

        let msg: TogetherMessage;
        try {
            msg = JSON.parse(message) as TogetherMessage;
        } catch (e) {
            return;
        }

        const participantId = this.getParticipantIdByWs(ws);

        if (msg.type === "client_hello") {
            const hello = msg as ClientHello;
            const state = this.getRoomState();
            if (!state) {
                const err: ServerError = { type: "server_error", sessionId: hello.sessionId, message: "Room not found", code: null };
                ws.send(JSON.stringify(err));
                ws.close(1008, "Room not found");
                return;
            }

            let role: ServerRole | null = null;
            if (hello.sessionKey === state.hostKey) {
                role = "HOST";
            } else if (hello.sessionKey === state.guestKey) {
                role = "GUEST";
            }

            if (!role) {
                const err: ServerError = { type: "server_error", sessionId: hello.sessionId, message: "Invalid session key", code: null };
                ws.send(JSON.stringify(err));
                ws.close(1008, "Invalid session key");
                return;
            }

            // In Kotlin, the server creates the participant ID. We generate a UUID.
            const newParticipantId = crypto.randomUUID();
            this.participants.set(newParticipantId, { id: newParticipantId, role, ws });

            const settings = JSON.parse(state.settingsJson);
            const isPending = role === "GUEST" ? !!settings.requireHostApprovalToJoin : false;

            const welcome: ServerWelcome = {
                type: "server_welcome",
                protocolVersion: 1,
                sessionId: hello.sessionId,
                participantId: newParticipantId,
                role: role,
                isPending: isPending,
                settings: settings
            };
            ws.send(JSON.stringify(welcome));

            const participant = {
                id: newParticipantId,
                name: hello.displayName.trim() || "Guest",
                isHost: role === "HOST",
                isPending: isPending,
                isConnected: true
            };

            if (role === "GUEST") {
                if (isPending) {
                    const joinReq = {
                        type: "join_request",
                        sessionId: hello.sessionId,
                        participant: participant
                    };
                    this.sendToHost(JSON.stringify(joinReq));
                } else {
                    const partJoined = {
                        type: "participant_joined",
                        sessionId: hello.sessionId,
                        participant: participant
                    };
                    this.broadcast(JSON.stringify(partJoined), null as any);
                }
            }
            return;
        }

        if (!participantId) return;

        const me = this.participants.get(participantId)!;

        if (msg.type === "heartbeat_ping") {
            const ping = msg as HeartbeatPing;
            const pong: HeartbeatPong = {
                type: "heartbeat_pong",
                sessionId: ping.sessionId,
                pingId: ping.pingId,
                clientElapsedRealtimeMs: ping.clientElapsedRealtimeMs,
                serverElapsedRealtimeMs: Date.now()
            };
            ws.send(JSON.stringify(pong));
            return;
        }

        // Explicit Validation and Broad Relay Logic based on Role
        const type = msg.type;

        if (me.role === "HOST") {
            // Host is allowed to send state and general broadcast events
            const hostAllowedTypes = ["room_state", "participant_joined", "participant_left", "join_decision", "kick", "ban"];
            if (hostAllowedTypes.includes(type)) {
                this.broadcast(message, ws);
            }
        } else if (me.role === "GUEST") {
            // Guest sends controls/requests which must only reach the Host
            const guestAllowedTypes = ["control_request", "add_track_request", "join_request", "client_leave"];
            if (guestAllowedTypes.includes(type)) {
                this.sendToHost(message);
            }
        }
    }

    async webSocketClose(ws: WebSocket, code: number, reason: string, wasClean: boolean) {
        this.ctx.storage.setAlarm(Date.now() + 2 * 60 * 60 * 1000);
        const participantId = this.getParticipantIdByWs(ws);
        if (participantId) {
            const me = this.participants.get(participantId);
            this.participants.delete(participantId);
            if (me && me.role === "GUEST") {
                const state = this.getRoomState();
                if (state) {
                    const msg = {
                        type: "participant_left",
                        sessionId: state.sessionId || "unknown",
                        participantId: participantId,
                        reason: "Disconnected"
                    };
                    this.broadcast(JSON.stringify(msg), ws);
                }
            }
        }
    }

    async webSocketError(ws: WebSocket, error: unknown) {
        this.webSocketClose(ws, 1006, "Error", false);
    }

    async alarm() {
        const state = this.getRoomState();
        if (state) {
            const registryId = this._env.ROOM_REGISTRY.idFromName("global");
            const registry = this._env.ROOM_REGISTRY.get(registryId);
            await registry.fetch(new Request(`http://dummy/remove/${state.code}`, { method: "DELETE" }));

            this.ctx.storage.sql.exec(`DELETE FROM RoomState`);

            for (const p of this.participants.values()) {
                p.ws.close(1001, "Room expired due to inactivity");
            }
            this.participants.clear();
        }
    }

    private getParticipantIdByWs(ws: WebSocket): string | null {
        for (const [id, p] of this.participants.entries()) {
            if (p.ws === ws) return id;
        }
        return null;
    }

    private broadcast(msg: string, senderWs: WebSocket) {
        for (const p of this.participants.values()) {
            if (p.ws !== senderWs) {
                p.ws.send(msg);
            }
        }
    }

    private sendToHost(msg: string) {
        for (const p of this.participants.values()) {
            if (p.role === "HOST") {
                p.ws.send(msg);
            }
        }
    }
}
