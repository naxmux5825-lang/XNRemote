"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { spawn } = require("node:child_process");
const net = require("node:net");
const WebSocket = require("ws");

let child;
let baseUrl;

function freePort() {
  return new Promise((resolve, reject) => {
    const server = net.createServer();
    server.once("error", reject);
    server.listen(0, "127.0.0.1", () => {
      const address = server.address();
      const port = address.port;
      server.close((error) => error ? reject(error) : resolve(port));
    });
  });
}

function wait(ms) {
  return new Promise(resolve => setTimeout(resolve, ms));
}

async function waitForHealth(url) {
  for (let i = 0; i < 60; i += 1) {
    try {
      const response = await fetch(url + "/health");
      if (response.ok) return;
    } catch (_) {}
    await wait(100);
  }
  throw new Error("Signaling service did not become healthy");
}

function connect(url) {
  return new Promise((resolve, reject) => {
    const ws = new WebSocket(url);
    ws.once("open", () => resolve(ws));
    ws.once("error", reject);
  });
}

function nextMessage(ws, predicate = () => true, timeoutMs = 2500) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      ws.off("message", onMessage);
      reject(new Error("Timed out waiting for signaling message"));
    }, timeoutMs);
    function onMessage(raw) {
      const message = JSON.parse(raw.toString());
      if (!predicate(message)) return;
      clearTimeout(timer);
      ws.off("message", onMessage);
      resolve(message);
    }
    ws.on("message", onMessage);
  });
}

function send(ws, payload) {
  ws.send(JSON.stringify(payload));
}

test("signaling requires owner approval before relaying WebRTC messages", async (t) => {
  const port = await freePort();
  baseUrl = `http://127.0.0.1:${port}`;
  child = spawn(process.execPath, ["src/server.js"], {
    cwd: __dirname + "/..",
    env: { ...process.env, PORT: String(port) },
    stdio: "ignore"
  });
  t.after(() => {
    if (child && !child.killed) child.kill("SIGTERM");
  });
  await waitForHealth(baseUrl);

  const wsUrl = `ws://127.0.0.1:${port}`;
  const owner = await connect(wsUrl);
  const peer = await connect(wsUrl);
  t.after(() => {
    owner.close();
    peer.close();
  });

  const createdPromise = nextMessage(owner, m => m.type === "pairing_created");
  send(owner, { type: "create_pairing" });
  const created = await createdPromise;
  assert.match(created.code, /^\d{6}$/);
  assert.equal(created.expiresInSeconds, 90);

  const duplicateOwnerPromise = nextMessage(owner, m => m.type === "error");
  send(owner, { type: "create_pairing" });
  assert.equal((await duplicateOwnerPromise).code, "ALREADY_IN_SESSION");

  const ownerRequestPromise = nextMessage(owner, m => m.type === "approval_required");
  const peerWaitingPromise = nextMessage(peer, m => m.type === "waiting_for_approval");
  send(peer, { type: "join_pairing", code: created.code, deviceLabel: "Test Android" });
  const [request, waiting] = await Promise.all([ownerRequestPromise, peerWaitingPromise]);
  assert.ok(request.requestId);
  assert.equal(request.peerLabel, "Test Android");
  assert.equal(waiting.type, "waiting_for_approval");

  const duplicatePeerPromise = nextMessage(peer, m => m.type === "error");
  send(peer, { type: "join_pairing", code: created.code, deviceLabel: "Second attempt" });
  assert.equal((await duplicatePeerPromise).code, "ALREADY_IN_SESSION");

  const malformedPromise = nextMessage(peer, m => m.type === "error");
  send(peer, { type: "webrtc_offer", payload: { sdp: "" } });
  assert.equal((await malformedPromise).code, "INVALID_SIGNAL_PAYLOAD");

  const malformedIcePromise = nextMessage(peer, m => m.type === "error");
  send(peer, {
    type: "webrtc_ice",
    payload: { candidate: "candidate:bad", sdpMid: "0", sdpMLineIndex: -1 }
  });
  assert.equal((await malformedIcePromise).code, "INVALID_SIGNAL_PAYLOAD");

  const notPairedPromise = nextMessage(peer, m => m.type === "error");
  send(peer, { type: "webrtc_offer", payload: { sdp: "must-not-relay-before-approval" } });
  assert.equal((await notPairedPromise).code, "NOT_PAIRED");

  const ownerPairedPromise = nextMessage(owner, m => m.type === "paired");
  const peerPairedPromise = nextMessage(peer, m => m.type === "paired");
  send(owner, { type: "approve_pairing", requestId: request.requestId });
  await Promise.all([ownerPairedPromise, peerPairedPromise]);

  const relayedPromise = nextMessage(peer, m => m.type === "webrtc_offer");
  send(owner, { type: "webrtc_offer", payload: { sdp: "approved-session-offer" } });
  const relayed = await relayedPromise;
  assert.equal(relayed.payload.sdp, "approved-session-offer");

  const endedPromise = nextMessage(peer, m => m.type === "session_ended");
  send(owner, { type: "end_session" });
  await endedPromise;
});

test("invalid pairing codes are rejected", async (t) => {
  const port = await freePort();
  const childProcess = spawn(process.execPath, ["src/server.js"], {
    cwd: __dirname + "/..",
    env: { ...process.env, PORT: String(port) },
    stdio: "ignore"
  });
  t.after(() => childProcess.kill("SIGTERM"));
  await waitForHealth(`http://127.0.0.1:${port}`);
  const ws = await connect(`ws://127.0.0.1:${port}`);
  t.after(() => ws.close());

  const errorPromise = nextMessage(ws, m => m.type === "error");
  send(ws, { type: "join_pairing", code: "12x", deviceLabel: "Test" });
  assert.equal((await errorPromise).code, "INVALID_CODE");
});
