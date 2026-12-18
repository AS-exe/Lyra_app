
import WebSocket from "ws";
import { exec } from "child_process";

const PORT = 8788;
console.log(`Starting wrangler dev on port ${PORT}...`);
const wrangler = exec(`cmd /c npx wrangler dev --port ${PORT}`, { cwd: process.cwd() });

let wranglerOutput = "";
wrangler.stdout.on("data", (data) => {
    wranglerOutput += data;
    console.log(`[wrangler] ${data}`);
});
wrangler.stderr.on("data", (data) => {
    console.error(`[wrangler err] ${data}`);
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

async function runTests() {
    console.log("Waiting for server...");
    const ready = await waitForServer();
    if (!ready) {
        console.error("Server failed to start");
        wrangler.kill();
        process.exit(1);
    }
    console.log("Server ready. Running tests...");
    let passed = true;

    try {
        // Test 1: Invalid Session Resolve
        const invalidRes = await fetch(`http://127.0.0.1:${PORT}/v1/sessions/resolve`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ code: "000000" })
        });
        if (invalidRes.status !== 404) throw new Error(`Expected 404, got ${invalidRes.status}`);
        console.log("✓ Invalid session resolves to 404 correctly.");

        // Test 2: Create Session
        const createRes = await fetch(`http://127.0.0.1:${PORT}/v1/sessions`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                hostDisplayName: "Test Host",
                settings: {
                    allowGuestsToAddTracks: true,
                    allowGuestsToControlPlayback: true,
                    requireHostApprovalToJoin: false
                }
            })
        });
        if (createRes.status !== 200) throw new Error(`Create failed: ${createRes.status}`);
        const session = await createRes.json();
        console.log(`✓ Created session with code ${session.code}`);

        // Test 3: Resolve Session
        const resolveRes = await fetch(`http://127.0.0.1:${PORT}/v1/sessions/resolve`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ code: session.code })
        });
        if (resolveRes.status !== 200) throw new Error(`Resolve failed: ${resolveRes.status}`);
        const resolved = await resolveRes.json();
        if (resolved.sessionId !== session.sessionId) throw new Error("Session ID mismatch");
        console.log("✓ Resolved session matches.");

        // Test 4: Connect Host
        const hostWsUrl = session.wsUrl.replace("wss://", "ws://").replace(`localhost:${PORT}`, `127.0.0.1:${PORT}`);
        const hostWs = new WebSocket(hostWsUrl);
        await new Promise((res, rej) => {
            hostWs.on('open', res);
            hostWs.on('error', rej);
        });

        hostWs.send(JSON.stringify({
            type: "client_hello",
            protocolVersion: 1,
            sessionId: session.sessionId,
            sessionKey: session.hostKey,
            clientId: "host-client",
            displayName: "Test Host"
        }));

        const hostWelcome = await new Promise(res => hostWs.once('message', msg => res(JSON.parse(msg))));
        if (hostWelcome.role !== "HOST") throw new Error("Expected role HOST");
        console.log("✓ Host connected and welcomed.");

        // Test 5: Connect Guest
        const guestWsUrl = resolved.wsUrl.replace("wss://", "ws://").replace(`localhost:${PORT}`, `127.0.0.1:${PORT}`);
        const guestWs = new WebSocket(guestWsUrl);
        await new Promise((res, rej) => {
            guestWs.on('open', res);
            guestWs.on('error', rej);
        });

        guestWs.send(JSON.stringify({
            type: "client_hello",
            protocolVersion: 1,
            sessionId: resolved.sessionId,
            sessionKey: resolved.guestKey,
            clientId: "guest-client",
            displayName: "Test Guest"
        }));

        const guestWelcome = await new Promise(res => guestWs.once('message', msg => res(JSON.parse(msg))));
        if (guestWelcome.role !== "GUEST") throw new Error("Expected role GUEST");
        console.log("✓ Guest connected and welcomed.");

        // Test 6: Heartbeat Ping/Pong
        hostWs.send(JSON.stringify({
            type: "heartbeat_ping",
            sessionId: session.sessionId,
            pingId: 1,
            clientElapsedRealtimeMs: 1000
        }));
        const pongMsg = await new Promise(res => hostWs.once('message', msg => res(JSON.parse(msg))));
        if (pongMsg.type !== "heartbeat_pong") throw new Error("Expected heartbeat_pong");
        console.log("✓ Heartbeat pong received.");

        // Test 7: Message Relay (Host -> Guest)
        const roomStateMsg = { type: "room_state", state: { isPlaying: true } };
        hostWs.send(JSON.stringify(roomStateMsg));
        const guestRecvMsg = await new Promise(res => guestWs.once('message', msg => res(JSON.parse(msg))));
        if (guestRecvMsg.type !== "room_state") throw new Error("Guest did not receive room_state");
        console.log("✓ Host-to-Guest relay successful.");

        // Test 8: Message Relay (Guest -> Host)
        const controlMsg = { type: "control_request", sessionId: resolved.sessionId, participantId: guestWelcome.participantId, action: { type: "play" } };
        guestWs.send(JSON.stringify(controlMsg));
        const hostRecvMsg = await new Promise(res => hostWs.once('message', msg => res(JSON.parse(msg))));
        if (hostRecvMsg.type !== "control_request") throw new Error("Host did not receive control_request");
        console.log("✓ Guest-to-Host relay successful.");

        // Cleanup
        hostWs.close();
        guestWs.close();

    } catch (e) {
        console.error("Test failed:", e);
        passed = false;
    } finally {
        wrangler.kill();
        process.exit(passed ? 0 : 1);
    }
}

runTests();
