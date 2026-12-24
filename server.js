const http = require("http");
const WebSocket = require("ws");

const PORT = Number(process.env.PORT || 8080);
const MAX_PLAYERS = 2;
const BODY_LIMIT = 256 * 1024;
const ROOM_TTL_MS = 2 * 60 * 60 * 1000;

const rooms = new Map();
const httpRooms = new Map();

function sendJson(res, status, data) {
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET,POST,PATCH,DELETE,OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type"
  });
  res.end(JSON.stringify(data));
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    let body = "";
    let size = 0;
    let aborted = false;

    req.on("data", (chunk) => {
      if (aborted) return;
      size += chunk.length;
      if (size > BODY_LIMIT) {
        aborted = true;
        reject(new Error("TOO_LARGE"));
        req.destroy();
        return;
      }
      body += chunk.toString("utf8");
    });

    req.on("end", () => {
      if (aborted) return;
      if (!body) return resolve({});
      try {
        resolve(JSON.parse(body));
      } catch {
        reject(new Error("BAD_JSON"));
      }
    });

    req.on("error", (err) => {
      if (!aborted) reject(err);
    });
  });
}

function makeRoomKey() {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let key = "";
  for (let i = 0; i < 6; i++) key += chars[Math.floor(Math.random() * chars.length)];
  return key;
}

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

function syncPlayers(key) {
  const httpRoom = httpRooms.get(key);
  const wsRoom = rooms.get(key);
  if (httpRoom && wsRoom && wsRoom.peers.size > 0) {
    httpRoom.players = Array.from(wsRoom.peers.values()).map((p) => p.nick);
  }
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

const server = http.createServer(async (req, res) => {
  const parsed = new URL(req.url || "/", "http://localhost");
  const pathname = parsed.pathname;

  if (req.method === "OPTIONS") {
    res.writeHead(204, {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET,POST,PATCH,DELETE,OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type"
    });
    res.end();
    return;
  }

  if (pathname === "/health") {
    sendJson(res, 200, {
      ok: true,
      rooms: Math.max(rooms.size, httpRooms.size),
      maxPlayers: MAX_PLAYERS
    });
    return;
  }

  if (pathname === "/api/rooms" && req.method === "POST") {
    let body;
    try {
      body = await readBody(req);
    } catch (e) {
      return sendJson(res, e.message === "TOO_LARGE" ? 413 : 400, { ok: false, error: e.message });
    }
    const key = String(body.key || body.roomKey || makeRoomKey()).trim().toUpperCase();
    const room = {
      key,
      players: [body.host || body.nick || "Игрок 1"],
      mode: body.mode || null,
      state: body.state || {},
      updatedAt: Date.now()
    };
    httpRooms.set(key, room);
    getRoom(key);
    sendJson(res, 201, { ok: true, key, room });
    return;
  }

  const joinMatch = pathname.match(/^\/api\/rooms\/([^/]+)\/join$/);
  if (joinMatch && req.method === "POST") {
    const key = decodeURIComponent(joinMatch[1]).trim().toUpperCase();
    const room = httpRooms.get(key);
    if (!room) return sendJson(res, 404, { ok: false, error: "ROOM_NOT_FOUND" });
    syncPlayers(key);
    if (room.players.length >= MAX_PLAYERS) {
      return sendJson(res, 409, { ok: false, error: "ROOM_FULL" });
    }
    let body;
    try {
      body = await readBody(req);
    } catch (e) {
      return sendJson(res, e.message === "TOO_LARGE" ? 413 : 400, { ok: false, error: e.message });
    }
    room.players.push(body.nick || "Игрок 2");
    room.updatedAt = Date.now();
    sendJson(res, 200, { ok: true, key, room });
    return;
  }

  const roomMatch = pathname.match(/^\/api\/rooms\/([^/]+)$/);
  if (roomMatch) {
    const key = decodeURIComponent(roomMatch[1]).trim().toUpperCase();

    if (req.method === "GET") {
      const room = httpRooms.get(key);
      if (!room) return sendJson(res, 404, { ok: false, error: "ROOM_NOT_FOUND" });
      syncPlayers(key);
      return sendJson(res, 200, { ok: true, key, room });
    }

    if (req.method === "PATCH") {
      const room = httpRooms.get(key);
      if (!room) return sendJson(res, 404, { ok: false, error: "ROOM_NOT_FOUND" });
      let body;
      try {
        body = await readBody(req);
      } catch (e) {
        return sendJson(res, e.message === "TOO_LARGE" ? 413 : 400, { ok: false, error: e.message });
      }
      if (body.mode !== undefined) room.mode = body.mode;
      if (body.state && typeof body.state === "object") {
        room.state = { ...room.state, ...body.state };
      }
      room.updatedAt = Date.now();
      return sendJson(res, 200, { ok: true, key, room });
    }

    if (req.method === "DELETE") {
      httpRooms.delete(key);
      const wsRoom = rooms.get(key);
      if (wsRoom) {
        for (const [, p] of wsRoom.peers) {
          try { p.ws.close(4004, "Room deleted"); } catch {}
        }
        rooms.delete(key);
      }
      return sendJson(res, 200, { ok: true });
    }
  }

  res.writeHead(200, { "Content-Type": "text/plain; charset=utf-8" });
  res.end("Duel Zagadok WebSocket Server OK");
});

const wss = new WebSocket.Server({ server });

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
  syncPlayers(roomKey);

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
    syncPlayers(roomKey);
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
  const now = Date.now();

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
          ts: now,
          payload: {}
        }));
      }
    }
    syncPlayers(roomKey);
    if (room.peers.size === 0) rooms.delete(roomKey);
  }

  for (const [key, room] of httpRooms.entries()) {
    const wsRoom = rooms.get(key);
    if ((!wsRoom || wsRoom.peers.size === 0) && now - (room.updatedAt || 0) > ROOM_TTL_MS) {
      httpRooms.delete(key);
    }
  }
}, 20000);

wss.on("close", () => clearInterval(heartbeat));

server.listen(PORT, () => {
  console.log(`[server.js] WebSocket server listening on port ${PORT} (max ${MAX_PLAYERS} players/room)`);
});
