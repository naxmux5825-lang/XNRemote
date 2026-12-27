"use strict";

const http = require("node:http");
const crypto = require("node:crypto");
const { WebSocketServer, WebSocket } = require("ws");

const PORT = Number(process.env.PORT || 8080);
const CODE_TTL_MS = 90_000;
const MAX_MESSAGE_BYTES = 16 * 1024;
const MAX_ATTEMPTS_PER_WINDOW = 12;
const RATE_WINDOW_MS = 60_000;

const server = http.createServer((req, res) => {
  if (req.url === "/health") {
    res.writeHead(200, { "content-type": "application/json" });
    return res.end(JSON.stringify({ ok: true, service: "xnremote-signaling" }));
  }
  res.writeHead(404);
  res.end("Not found");
});

const wss = new WebSocketServer({
  server,
  maxPayload: MAX_MESSAGE_BYTES
});

const clients = new Map();
const pairingsByCode = new Map();
const pairingsById = new Map();
const attempts = new Map();

// Detect half-open mobile connections when a network drops without a clean TCP close.
const heartbeat = setInterval(() => {
  for (const ws of wss.clients) {
    if (ws.isAlive === false) { ws.terminate(); continue; }
    ws.isAlive = false;
    ws.ping();
  }
}, 25_000);
heartbeat.unref();

function randomCode() {
  return crypto.randomInt(0, 1_000_000).toString().padStart(6, "0");
}

function send(ws, payload) {
  if (ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify(payload));
  }
}

function clientIp(req) {
  // Configure trusted proxy handling before using X-Forwarded-For in production.
  return req.socket.remoteAddress || "unknown";
}

function allowedAttempt(ip) {
  const now = Date.now();
  const entry = attempts.get(ip) || { count: 0, start: now };
  if (now - entry.start > RATE_WINDOW_MS) {
    entry.count = 0;
    entry.start = now;
  }
  entry.count += 1;
  attempts.set(ip, entry);
  return entry.count <= MAX_ATTEMPTS_PER_WINDOW;
}

function removePairing(pairing) {
  if (!pairing) return;
  pairingsByCode.delete(pairing.code);
  pairingsById.delete(pairing.id);
  for (const participant of [pairing.owner, pairing.peer]) {
    if (!participant) continue;
    if (participant.pairingId === pairing.id) participant.pairingId = null;
    clients.delete(participant.id);
  }
}

function cleanExpired() {
  const now = Date.now();
  for (const pairing of pairingsById.values()) {
    if (pairing.expiresAt <= now && !pairing.approved) {
      send(pairing.owner.ws, { type: "pairing_expired" });
      if (pairing.peer) send(pairing.peer.ws, { type: "pairing_expired" });
      removePairing(pairing);
    }
  }
}
setInterval(cleanExpired, 10_000).unref();

wss.on("connection", (ws, req) => {
  const ip = clientIp(req);
  const client = { id: crypto.randomUUID(), ws, ip, pairingId: null };
  ws.isAlive = true;
  ws.on("pong", () => { ws.isAlive = true; });
  clients.set(client.id, client);

  ws.on("message", (raw) => {
    let msg;
    try {
      msg = JSON.parse(raw.toString());
    } catch {
      send(ws, { type: "error", code: "INVALID_JSON" });
      return;
    }

    if (!msg || typeof msg.type !== "string") {
      send(ws, { type: "error", code: "INVALID_MESSAGE" });
      return;
    }

    if (msg.type === "create_pairing" || msg.type === "join_pairing") {
      if (!allowedAttempt(ip)) {
        send(ws, { type: "error", code: "RATE_LIMITED" });
        ws.close(1008, "Rate limited");
        return;
      }
    }

    if (msg.type === "create_pairing") {
      if (client.pairingId) {
        send(ws, { type: "error", code: "ALREADY_IN_SESSION" });
        return;
      }
      let code;
      do { code = randomCode(); } while (pairingsByCode.has(code));
      const pairing = {
        id: crypto.randomUUID(),
        code,
        owner: client,
        peer: null,
        approved: false,
        expiresAt: Date.now() + CODE_TTL_MS
      };
      client.pairingId = pairing.id;
      pairingsByCode.set(code, pairing);
      pairingsById.set(pairing.id, pairing);
      send(ws, {
        type: "pairing_created",
        code,
        expiresInSeconds: Math.floor(CODE_TTL_MS / 1000)
      });
      return;
    }

    if (msg.type === "join_pairing") {
      if (client.pairingId) {
        send(ws, { type: "error", code: "ALREADY_IN_SESSION" });
        return;
      }
      const code = String(msg.code || "");
      if (!/^\d{6}$/.test(code)) {
        send(ws, { type: "error", code: "INVALID_CODE" });
        return;
      }
      const pairing = pairingsByCode.get(code);
      if (!pairing || pairing.expiresAt <= Date.now() || pairing.peer) {
        send(ws, { type: "error", code: "CODE_UNAVAILABLE" });
        return;
      }
      pairing.peer = client;
      client.pairingId = pairing.id;
      send(pairing.owner.ws, {
        type: "approval_required",
        requestId: pairing.id,
        peerLabel: String(msg.deviceLabel || "Android device").slice(0, 48)
      });
      send(ws, { type: "waiting_for_approval" });
      return;
    }

    if (msg.type === "approve_pairing" || msg.type === "reject_pairing") {
      const pairing = pairingsById.get(String(msg.requestId || ""));
      if (!pairing || pairing.owner !== client || !pairing.peer || pairing.expiresAt <= Date.now()) {
        send(ws, { type: "error", code: "PAIRING_NOT_FOUND" });
        return;
      }
      if (msg.type === "reject_pairing") {
        send(pairing.peer.ws, { type: "pairing_rejected" });
        removePairing(pairing);
        return;
      }
      pairing.approved = true;
      pairingsByCode.delete(pairing.code);
      send(pairing.owner.ws, { type: "paired", peerId: pairing.peer.id });
      send(pairing.peer.ws, { type: "paired", peerId: pairing.owner.id });
      return;
    }

    const relayTypes = new Set(["webrtc_offer", "webrtc_answer", "webrtc_ice"]);
    if (relayTypes.has(msg.type)) {
      const payload = msg.payload;
      const validObject = payload && typeof payload === "object" && !Array.isArray(payload);
      const validSdp = (msg.type !== "webrtc_offer" && msg.type !== "webrtc_answer") ||
        (typeof payload?.sdp === "string" && payload.sdp.length > 0 && payload.sdp.length <= 12_000);
      const validIce = msg.type !== "webrtc_ice" ||
        (typeof payload?.candidate === "string" && payload.candidate.length > 0 &&
         payload.candidate.length <= 2_048 &&
         (payload.sdpMid == null || typeof payload.sdpMid === "string") &&
         Number.isInteger(payload.sdpMLineIndex) && payload.sdpMLineIndex >= 0);
      if (!validObject || !validSdp || !validIce) {
        send(ws, { type: "error", code: "INVALID_SIGNAL_PAYLOAD" });
        return;
      }
      const pairing = pairingsById.get(client.pairingId);
      if (!pairing || !pairing.approved) {
        send(ws, { type: "error", code: "NOT_PAIRED" });
        return;
      }
      const target = pairing.owner === client ? pairing.peer : pairing.owner;
      if (!target) {
        send(ws, { type: "error", code: "PEER_OFFLINE" });
        return;
      }
      // Relay only signaling payloads; do not accept arbitrary commands.
      send(target.ws, {
        type: msg.type,
        payload: msg.payload
      });
      return;
    }

    if (msg.type === "end_session") {
      const pairing = pairingsById.get(client.pairingId);
      if (pairing) {
        const other = pairing.owner === client ? pairing.peer : pairing.owner;
        if (other) send(other.ws, { type: "session_ended" });
        removePairing(pairing);
      }
      return;
    }

    send(ws, { type: "error", code: "UNKNOWN_MESSAGE_TYPE" });
  });

  ws.on("close", () => {
    const pairing = pairingsById.get(client.pairingId);
    if (pairing) {
      const other = pairing.owner === client ? pairing.peer : pairing.owner;
      if (other) send(other.ws, { type: "peer_disconnected" });
      removePairing(pairing);
    }
    clients.delete(client.id);
  });
});

server.listen(PORT, "0.0.0.0", () => {
  console.log("XN Remote signaling listening on port " + PORT);
});
