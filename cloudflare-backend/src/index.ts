import { Env } from "./RoomRegistry";
import { TogetherOnlineCreateSessionRequest, TogetherOnlineCreateSessionResponse, TogetherOnlineResolveRequest, TogetherOnlineResolveResponse } from "./types";

export { RoomRegistry } from "./RoomRegistry";
export { RoomRelay } from "./RoomRelay";

function generateCode(): string {
    const array = new Uint32Array(1);
    crypto.getRandomValues(array);
    return (100000 + (array[0] % 900000)).toString();
}

function generateKey(): string {
    return crypto.randomUUID().replace(/-/g, "");
}

export default {
    async fetch(request: Request, env: Env): Promise<Response> {
        const url = new URL(request.url);

        const corsHeaders = {
            "Access-Control-Allow-Origin": "*",
            "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
            "Access-Control-Allow-Headers": "*",
        };

        if (request.method === "OPTIONS") {
            return new Response(null, { headers: corsHeaders });
        }

        const clientIp = request.headers.get("CF-Connecting-IP") || "127.0.0.1";

        // POST /v1/sessions or /sessions
        if (request.method === "POST" && (url.pathname === "/v1/sessions" || url.pathname === "/sessions")) {
            const reqData = await request.json() as TogetherOnlineCreateSessionRequest;
            const sessionId = crypto.randomUUID();
            const registryId = env.ROOM_REGISTRY.idFromName("global");
            const registry = env.ROOM_REGISTRY.get(registryId);

            let code = "";
            let registered = false;

            // Collision check
            for (let i = 0; i < 5; i++) {
                code = generateCode();
                const res = await registry.fetch(new Request(`http://dummy/register`, {
                    method: "POST",
                    body: JSON.stringify({ code, sessionId }),
                    headers: { "Content-Type": "application/json" }
                }));
                if (res.status === 200) {
                    registered = true;
                    break;
                }
            }

            if (!registered) {
                return new Response(JSON.stringify({ error: "Failed to generate unique room code" }), {
                    status: 500,
                    headers: { "Content-Type": "application/json", ...corsHeaders }
                });
            }

            const hostKey = generateKey();
            const guestKey = generateKey();

            const roomId = env.ROOM_RELAY.idFromName(sessionId);
            const room = env.ROOM_RELAY.get(roomId);

            await room.fetch(new Request(`http://dummy/init?sessionId=${sessionId}`, {
                method: "POST",
                body: JSON.stringify({
                    hostKey,
                    guestKey,
                    settings: reqData.settings,
                    code,
                    createdAt: Date.now()
                }),
                headers: { "Content-Type": "application/json" }
            }));

            const wsUrl = url.protocol === "https:" ? `wss://${url.host}/v1/ws/${sessionId}` : `ws://${url.host}/v1/ws/${sessionId}`;

            const response: TogetherOnlineCreateSessionResponse = {
                sessionId,
                code,
                hostKey,
                guestKey,
                wsUrl,
                settings: reqData.settings
            };

            return new Response(JSON.stringify(response), {
                status: 200,
                headers: { "Content-Type": "application/json", ...corsHeaders }
            });
        }

        // POST /v1/sessions/resolve or /sessions/resolve
        if (request.method === "POST" && (url.pathname === "/v1/sessions/resolve" || url.pathname === "/sessions/resolve")) {
            const reqData = await request.json() as TogetherOnlineResolveRequest;
            const registryId = env.ROOM_REGISTRY.idFromName("global");
            const registry = env.ROOM_REGISTRY.get(registryId);

            const resolveRes = await registry.fetch(new Request(`http://dummy/resolve/${reqData.code}`, {
                headers: { "X-Client-IP": clientIp }
            }));

            if (resolveRes.status === 429) {
                return new Response(JSON.stringify({ error: "Too many requests", code: "429" }), {
                    status: 429,
                    headers: { "Content-Type": "application/json", ...corsHeaders }
                });
            }
            if (resolveRes.status === 404) {
                return new Response(JSON.stringify({ error: "Session not found", code: "404" }), {
                    status: 404,
                    headers: { "Content-Type": "application/json", ...corsHeaders }
                });
            }

            const { sessionId } = await resolveRes.json() as { sessionId: string };

            const roomId = env.ROOM_RELAY.idFromName(sessionId);
            const room = env.ROOM_RELAY.get(roomId);
            const infoRes = await room.fetch(new Request(`http://dummy/info`));

            if (infoRes.status === 404) {
                return new Response(JSON.stringify({ error: "Session not found", code: "404" }), {
                    status: 404,
                    headers: { "Content-Type": "application/json", ...corsHeaders }
                });
            }

            const info = await infoRes.json() as any;
            const wsUrl = url.protocol === "https:" ? `wss://${url.host}/v1/ws/${sessionId}` : `ws://${url.host}/v1/ws/${sessionId}`;

            const response: TogetherOnlineResolveResponse = {
                sessionId,
                guestKey: info.guestKey,
                wsUrl,
                settings: info.settings
            };

            return new Response(JSON.stringify(response), {
                status: 200,
                headers: { "Content-Type": "application/json", ...corsHeaders }
            });
        }

        // WebSocket Upgrade
        if (request.method === "GET" && url.pathname.startsWith("/v1/ws/")) {
            const sessionId = url.pathname.substring("/v1/ws/".length);
            const roomId = env.ROOM_RELAY.idFromName(sessionId);
            const room = env.ROOM_RELAY.get(roomId);

            return room.fetch(request);
        }

        return new Response("Not found", { status: 404, headers: corsHeaders });
    }
}
