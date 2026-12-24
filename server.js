const http = require("http");
const WebSocket = require("ws");

const PORT = Number(process.env.PORT || 8080);
const MAX_PLAYERS = 2;

const rooms = new Map();

const server = http.createServer((req, res) => {
  if (req.url === "/health") {
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ ok: true, rooms: rooms.size, maxPlayers: MAX_PLAYERS }));
    return;
  }
  res.writeHead(200, { "Content-Type": "text/plain; charset=utf-8" });
  res.end("Duel Zagadok WebSocket Server OK");
});

const wss = new WebSocket.Server({ server });

function getRoom(key) {
  if (!rooms.has(key)) {
    rooms.set(key, {
      peers: new Map(),
      round: 1,
      turn: 0,
      updatedAt: Date.now()
    });
  }
  return rooms.get(key);
}

function broadcastRoom(key, evt, excludeClientId = null) {
  const room = rooms.get(key);
  if (!room) return;
  const raw = JSON.stringify(evt);
  for (const [peerId, peer] of room.peers.entries()) {
    if (excludeClientId && peerId === excludeClientId) continue;
    if (peer.ws.readyState === WebSocket.OPEN) {
      peer.ws.send(raw);
    }
  }
}

wss.on("connection", (ws, req) => {
  const url = new URL(req.url || "/", "wss://localhost");
  const roomKey = String(url.searchParams.get("room") || "").trim().toUpperCase();
  const clientId = String(url.searchParams.get("clientId") || "p_" + Math.random().toString(36).slice(2, 10));
  const nick = String(url.searchParams.get("nick") || "Игрок").slice(0, 24);
  const requestedRole = Number(url.searchParams.get("role") || 0) === 1 ? 1 : 0;

  if (!roomKey) {
    ws.close(4000, "Missing room key");
    return;
  }

  const room = getRoom(roomKey);

  if (!room.peers.has(clientId) && room.peers.size >= MAX_PLAYERS) {
    ws.send(JSON.stringify({
      v: 1,
      type: "error",
      roomKey,
      payload: { code: "ROOM_FULL", message: "В комнате уже максимум 2 игрока" }
    }));
    ws.close(4003, "Room full");
    return;
  }

  const takenRoles = new Set(Array.from(room.peers.values()).map((p) => p.role));
  const assignedRole = !takenRoles.has(requestedRole) ? requestedRole : (takenRoles.has(0) ? 1 : 0);

  room.peers.set(clientId, { ws, role: assignedRole, nick, alive: true });
  room.updatedAt = Date.now();

  ws.send(JSON.stringify({
    v: 1,
    type: "join",
    roomKey,
    senderId: "server",
    role: assignedRole,
    round: room.round,
    turn: room.turn,
    ts: Date.now(),
    payload: {
      assignedRole,
      playersCount: room.peers.size,
      maxPlayers: MAX_PLAYERS
    }
  }));

  broadcastRoom(roomKey, {
    v: 1,
    type: "join",
    roomKey,
    senderId: clientId,
    role: assignedRole,
    nick,
    round: room.round,
    turn: room.turn,
    ts: Date.now(),
    payload: {
      role: assignedRole,
      nick,
      playersCount: room.peers.size,
      maxPlayers: MAX_PLAYERS
    }
  }, clientId);

  ws.on("pong", () => {
    const peer = room.peers.get(clientId);
    if (peer) peer.alive = true;
  });

  ws.on("message", (rawData) => {
    let evt;
    try {
      evt = JSON.parse(String(rawData));
    } catch {
      return;
    }
    if (!evt || typeof evt.type !== "string") return;

    const peer = room.peers.get(clientId);
    if (!peer) return;
    peer.alive = true;
    room.updatedAt = Date.now();

    if (evt.type === "ping") {
      ws.send(JSON.stringify({
        v: 1,
        type: "pong",
        roomKey,
        senderId: "server",
        round: room.round,
        turn: room.turn,
        ts: Date.now(),
        payload: { echoTs: evt.ts || Date.now() }
      }));
      return;
    }

    if (evt.type === "state" || evt.type === "action") {
      const incomingRound = Number(evt.round);
      const incomingTurn = Number(evt.turn);

      const isChat = evt.payload && (evt.payload.mode === "chat" || evt.payload.kind === "chat" || evt.payload.action?.kind === "chat");
      if (!isChat && Number.isFinite(incomingRound) && incomingRound < room.round) {
        ws.send(JSON.stringify({
          v: 1,
          type: "error",
          roomKey,
          senderId: "server",
          round: room.round,
          turn: room.turn,
          ts: Date.now(),
          payload: { code: "STALE_ROUND", message: "Устаревший номер раунда" }
        }));
        return;
      }

      if (Number.isFinite(incomingRound) && incomingRound >= room.round) {
        room.round = incomingRound;
      }
      if (Number.isFinite(incomingTurn) && (incomingTurn === 0 || incomingTurn === 1)) {
        room.turn = incomingTurn;
      }

      const relayed = {
        ...evt,
        roomKey,
        senderId: clientId,
        role: peer.role,
        nick: peer.nick,
        round: room.round,
        turn: room.turn,
        ts: Date.now()
      };
      broadcastRoom(roomKey, relayed, clientId);
    }
  });

  ws.on("close", () => {
    room.peers.delete(clientId);
    broadcastRoom(roomKey, {
      v: 1,
      type: "action",
      roomKey,
      senderId: clientId,
      role: assignedRole,
      nick,
      round: room.round,
      turn: room.turn,
      ts: Date.now(),
      payload: { kind: "leave", role: assignedRole, nick, playersCount: room.peers.size }
    });
    if (room.peers.size === 0) {
      rooms.delete(roomKey);
    }
  });
});

const heartbeat = setInterval(() => {
  for (const [roomKey, room] of rooms.entries()) {
    for (const [clientId, peer] of room.peers.entries()) {
      if (!peer.alive) {
        try { peer.ws.terminate(); } catch {}
        room.peers.delete(clientId);
        continue;
      }
      peer.alive = false;
      if (peer.ws.readyState === WebSocket.OPEN) {
        peer.ws.ping();
        peer.ws.send(JSON.stringify({
          v: 1,
          type: "ping",
          roomKey,
          senderId: "server",
          round: room.round,
          turn: room.turn,
          ts: Date.now(),
          payload: {}
        }));
      }
    }
    if (room.peers.size === 0) rooms.delete(roomKey);
  }
}, 20000);

wss.on("close", () => clearInterval(heartbeat));

server.listen(PORT, () => {
  console.log(`[server.js] WebSocket server listening on port ${PORT} (max ${MAX_PLAYERS} players/room)`);
});
