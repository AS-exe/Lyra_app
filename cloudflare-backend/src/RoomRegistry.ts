import { DurableObject } from "cloudflare:workers";

export interface Env {
    ROOM_REGISTRY: DurableObjectNamespace;
    ROOM_RELAY: DurableObjectNamespace;
}

export class RoomRegistry extends DurableObject {
    constructor(ctx: DurableObjectState, env: Env) {
        super(ctx, env);
        this.ctx.storage.sql.exec(`
            CREATE TABLE IF NOT EXISTS CodeMap (
                code TEXT PRIMARY KEY,
                sessionId TEXT NOT NULL,
                createdAt INTEGER NOT NULL
            )
        `);
        this.ctx.storage.sql.exec(`
            CREATE TABLE IF NOT EXISTS RateLimit (
                ip TEXT PRIMARY KEY,
                attempts INTEGER NOT NULL,
                windowStart INTEGER NOT NULL
            )
        `);
    }

    async fetch(request: Request): Promise<Response> {
        const url = new URL(request.url);

        if (request.method === "POST" && url.pathname === "/register") {
            const { code, sessionId } = await request.json() as { code: string, sessionId: string };
            try {
                this.ctx.storage.sql.exec(`INSERT INTO CodeMap (code, sessionId, createdAt) VALUES (?, ?, ?)`, code, sessionId, Date.now());
                return new Response("OK", { status: 200 });
            } catch (e: any) {
                return new Response("Conflict", { status: 409 });
            }
        }

        if (request.method === "GET" && url.pathname.startsWith("/resolve/")) {
            const clientIp = request.headers.get("X-Client-IP") || "unknown";
            const now = Date.now();
            const WINDOW_MS = 60 * 1000;
            const MAX_ATTEMPTS = 15;

            const rlResult = this.ctx.storage.sql.exec(`SELECT attempts, windowStart FROM RateLimit WHERE ip = ?`, clientIp).toArray();
            if (rlResult.length > 0) {
                const row = rlResult[0] as { attempts: number, windowStart: number };
                if (now - row.windowStart < WINDOW_MS) {
                    if (row.attempts >= MAX_ATTEMPTS) {
                        return new Response("Too many requests", { status: 429 });
                    }
                    this.ctx.storage.sql.exec(`UPDATE RateLimit SET attempts = attempts + 1 WHERE ip = ?`, clientIp);
                } else {
                    this.ctx.storage.sql.exec(`UPDATE RateLimit SET attempts = 1, windowStart = ? WHERE ip = ?`, now, clientIp);
                }
            } else {
                this.ctx.storage.sql.exec(`INSERT INTO RateLimit (ip, attempts, windowStart) VALUES (?, 1, ?)`, clientIp, now);
            }

            const code = url.pathname.substring("/resolve/".length);
            const result = this.ctx.storage.sql.exec(`SELECT sessionId FROM CodeMap WHERE code = ?`, code).toArray() as any[];
            if (result.length > 0) {
                return new Response(JSON.stringify({ sessionId: result[0].sessionId }), { status: 200 });
            } else {
                return new Response(JSON.stringify({ error: "Not Found", code: "404" }), { status: 404 });
            }
        }

        if (request.method === "DELETE" && url.pathname.startsWith("/remove/")) {
            const code = url.pathname.substring("/remove/".length);
            this.ctx.storage.sql.exec(`DELETE FROM CodeMap WHERE code = ?`, code);
            return new Response("OK", { status: 200 });
        }

        return new Response("Method not allowed", { status: 405 });
    }
}
