
import WebSocket from "ws";
import { exec } from "child_process";

const PORT = 8789;
console.log(`Starting wrangler dev on port ${PORT}...`);
const wrangler = exec(`cmd /c npx wrangler dev --port ${PORT}`, { cwd: process.cwd() });

let wranglerOutput = "";
wrangler.stdout.on("data", (data) => {
    wranglerOutput += data;
});

async function sleep(ms) {
    return new Promise(resolve => setTimeout(resolve, ms));
}

async function waitForServer() {
    for (let i = 0; i < 40; i++) {
        try {
            const res = await fetch(`http://127.0.0.1:${PORT}/v1/sessions`, { method: "OPTIONS" });
            if (res.status === 200) return true;
        } catch (e) {}
        await sleep(1000);
    }
    return false;
}

async function runAuditTests() {
    console.log("Waiting for server...");
    const ready = await waitForServer();
    if (!ready) {
        console.error("Server failed to start");
        wrangler.kill();
        process.exit(1);
    }
    console.log("Server ready. Running audit tests...");
    let passed = true;

    try {
        // Create session
        const createRes = await fetch(`http://127.0.0.1:${PORT}/v1/sessions`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                hostDisplayName: "Audit Host",
                settings: { allowGuestsToAddTracks: true, allowGuestsToControlPlayback: true, requireHostApprovalToJoin: false }
            })
        });
        const session = await createRes.json();

        // 1. Verify Authentication Impersonation
        console.log("Test: Guest attempting to authenticate as Host using wrong key...");
        const guestWsUrl = session.wsUrl.replace("wss://", "ws://").replace(`localhost:${PORT}`, `127.0.0.1:${PORT}`);
        const fakeHostWs = new WebSocket(guestWsUrl);
        await new Promise((res) => fakeHostWs.on('open', res));
        fakeHostWs.send(JSON.stringify({
            type: "client_hello",
            protocolVersion: 1,
            sessionId: session.sessionId,
            sessionKey: "wrong_key",
            clientId: "fake-host",
            displayName: "Fake Host"
        }));

        const fakeHostReply = await new Promise(res => fakeHostWs.once('message', msg => res(JSON.parse(msg))));
        if (fakeHostReply.type !== "server_error" || fakeHostReply.message !== "Invalid session key") {
            console.error("FAIL: Accepted invalid session key", fakeHostReply);
            passed = false;
        } else {
            console.log("PASS: Rejected invalid session key correctly.");
        }

        // 2. Oversized Payload test
        console.log("Test: Oversized payload resistance...");
        const hostWs = new WebSocket(guestWsUrl);
        await new Promise((res) => hostWs.on('open', res));
        hostWs.send(JSON.stringify({
            type: "client_hello",
            protocolVersion: 1,
            sessionId: session.sessionId,
            sessionKey: session.hostKey,
            clientId: "real-host",
            displayName: "Real Host"
        }));
        await new Promise(res => hostWs.once('message', res));

        const largePayload = JSON.stringify({ type: "room_state", state: "A".repeat(2 * 1024 * 1024) }); // 2MB string
        hostWs.send(largePayload);
        // Wait to see if it crashes or drops connection
        await sleep(1000);
        if (hostWs.readyState === WebSocket.OPEN) {
            console.log("FAIL: Oversized 2MB payload was accepted without validation or limits.");
            passed = false;
        } else {
            console.log("PASS: Connection closed on oversized payload.");
        }

        // 3. Rate limiting test
        console.log("Test: Brute force resolve (Rate Limiting)...");
        let blocked = false;
        for(let i=0; i<50; i++) {
            const res = await fetch(`http://127.0.0.1:${PORT}/v1/sessions/resolve`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ code: "000000" })
            });
            if (res.status === 429) {
                blocked = true;
                break;
            }
        }
        if (blocked) {
            console.log("PASS: Rate limiting detected.");
        } else {
            console.log("FAIL: No rate limiting detected. Capable of brute-forcing codes.");
            passed = false;
        }

    } catch (e) {
        console.error("Exception during audit:", e);
        passed = false;
    } finally {
        wrangler.kill();
        process.exit(passed ? 0 : 1);
    }
}

runAuditTests();