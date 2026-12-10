// Serveur HTTP (REST pour les rooms) + WebSocket (état de partie en temps réel).

import http from 'node:http';
import express from 'express';
import { WebSocketServer } from 'ws';
import { GameError, Room, Status } from './room.js';
import { viewFor } from './view.js';

const CODE_ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
const ROLE_KEYS = ['WEREWOLF', 'SEER', 'WITCH', 'HUNTER', 'VILLAGER'];
const IDLE_ROOM_TTL_MS = 30 * 60 * 1000;

export function createApp({ minPlayers = 6, allowBots = true, log = console.log } = {}) {
  /** @type {Map<string, Room>} */
  const rooms = new Map();
  /** @type {Map<string, Map<string, Set<import('ws').WebSocket>>>} code -> playerId -> sockets */
  const sockets = new Map();
  const pendingBroadcast = new Set();

  // ------------------------------------------------------------ helpers

  const newCode = () => {
    let code;
    do {
      code = Array.from({ length: 5 }, () => CODE_ALPHABET[Math.floor(Math.random() * CODE_ALPHABET.length)]).join('');
    } while (rooms.has(code));
    return code;
  };

  const broadcast = (room) => {
    // Regroupe plusieurs changements dans le même tick en un seul envoi.
    if (pendingBroadcast.has(room.code)) return;
    pendingBroadcast.add(room.code);
    queueMicrotask(() => {
      pendingBroadcast.delete(room.code);
      room.lastActivity = Date.now();
      for (const [playerId, set] of sockets.get(room.code) ?? []) {
        const payload = JSON.stringify({ type: 'STATE', state: viewFor(room, playerId) });
        for (const ws of set) if (ws.readyState === ws.OPEN) ws.send(payload);
      }
    });
  };

  const closePlayerSockets = (code, playerId, message) => {
    const set = sockets.get(code)?.get(playerId);
    if (!set) return;
    for (const ws of set) {
      if (message && ws.readyState === ws.OPEN) ws.send(JSON.stringify(message));
      ws.close(4000, message?.type ?? 'closed');
    }
    sockets.get(code).delete(playerId);
  };

  const destroyRoom = (room) => {
    room.dispose();
    for (const playerId of [...(sockets.get(room.code)?.keys() ?? [])]) closePlayerSockets(room.code, playerId, { type: 'ROOM_CLOSED' });
    sockets.delete(room.code);
    rooms.delete(room.code);
    log(`[room ${room.code}] fermée`);
  };

  const findRoom = (code) => {
    const room = rooms.get(String(code ?? '').toUpperCase());
    if (!room) throw new GameError('ROOM_NOT_FOUND', 404);
    return room;
  };

  const authenticate = (req, room) => {
    const header = req.get('authorization') ?? '';
    const token = header.startsWith('Bearer ') ? header.slice(7) : null;
    const player = room.findByToken(token);
    if (!player) throw new GameError('UNAUTHORIZED', 401);
    return player;
  };

  // ------------------------------------------------------------ REST

  const app = express();
  app.use(express.json({ limit: '16kb' }));

  app.get('/health', (_req, res) => res.json({ status: 'ok', rooms: rooms.size }));

  app.post('/api/rooms', (req, res) => {
    const name = validateName(req.body?.name);
    const settings = validateSettings(req.body?.settings);
    const code = newCode();
    const room = new Room({
      code,
      settings,
      minPlayers,
      onChange: broadcast,
      onKick: (player) => closePlayerSockets(code, player.id, { type: 'KICKED' }),
    });
    rooms.set(code, room);
    sockets.set(code, new Map());
    const player = room.addPlayer({ name, avatarUrl: validateAvatar(req.body?.avatarUrl) });
    log(`[room ${code}] créée par ${name}`);
    res.status(201).json(sessionOf(room, player));
  });

  app.post('/api/rooms/:code/join', (req, res) => {
    const room = findRoom(req.params.code);
    const name = validateName(req.body?.name);
    const player = room.addPlayer({ name, avatarUrl: validateAvatar(req.body?.avatarUrl) });
    res.json(sessionOf(room, player));
  });

  app.get('/api/rooms/:code/session', (req, res) => {
    const room = findRoom(req.params.code);
    const player = authenticate(req, room);
    if (player.left) throw new GameError('UNAUTHORIZED', 401);
    res.json(sessionOf(room, player));
  });

  app.post('/api/rooms/:code/start', (req, res) => {
    const room = findRoom(req.params.code);
    room.start(authenticate(req, room).id);
    res.status(204).end();
  });

  app.post('/api/rooms/:code/leave', (req, res) => {
    const room = findRoom(req.params.code);
    const player = authenticate(req, room);
    closePlayerSockets(room.code, player.id, null);
    if (room.leave(player.id)) destroyRoom(room);
    res.status(204).end();
  });

  app.post('/api/rooms/:code/bots', (req, res) => {
    if (!allowBots) throw new GameError('BOTS_DISABLED', 403);
    const room = findRoom(req.params.code);
    const player = authenticate(req, room);
    if (player.id !== room.hostId) throw new GameError('NOT_HOST', 403);
    const count = Math.min(Number(req.body?.count) || 1, room.settings.maxPlayers - room.players.size);
    for (let i = 0; i < count; i++) {
      room.addPlayer({ name: botName(room), avatarUrl: null, isBot: true });
    }
    res.status(204).end();
  });

  app.use((_req, _res, next) => next(new GameError('NOT_FOUND', 404)));

  // eslint-disable-next-line no-unused-vars
  app.use((error, _req, res, _next) => {
    if (error instanceof GameError) return res.status(error.httpStatus).json({ error: error.code });
    if (error?.type === 'entity.parse.failed') return res.status(400).json({ error: 'INVALID_JSON' });
    log(error);
    return res.status(500).json({ error: 'INTERNAL_ERROR' });
  });

  // ------------------------------------------------------------ WebSocket

  const server = http.createServer(app);
  const wss = new WebSocketServer({ noServer: true });

  server.on('upgrade', (req, socket, head) => {
    const url = new URL(req.url, 'http://localhost');
    const room = rooms.get((url.searchParams.get('room') ?? '').toUpperCase());
    const player = room?.findByToken(url.searchParams.get('token'));
    if (url.pathname !== '/ws' || !room || !player || player.left) {
      socket.write('HTTP/1.1 401 Unauthorized\r\n\r\n');
      socket.destroy();
      return;
    }
    wss.handleUpgrade(req, socket, head, (ws) => onConnection(ws, room, player));
  });

  const onConnection = (ws, room, player) => {
    const roomSockets = sockets.get(room.code);
    if (!roomSockets.has(player.id)) roomSockets.set(player.id, new Set());
    roomSockets.get(player.id).add(ws);
    ws.isAlive = true;
    ws.on('pong', () => { ws.isAlive = true; });

    room.setConnected(player.id, true);
    ws.send(JSON.stringify({ type: 'STATE', state: viewFor(room, player.id) }));

    ws.on('message', (raw) => {
      let message;
      try {
        message = JSON.parse(raw.toString());
      } catch {
        return ws.send(JSON.stringify({ type: 'ERROR', error: 'INVALID_JSON' }));
      }
      try {
        room.handleAction(player.id, message);
      } catch (error) {
        const code = error instanceof GameError ? error.code : 'INTERNAL_ERROR';
        if (!(error instanceof GameError)) log(error);
        ws.send(JSON.stringify({ type: 'ERROR', error: code }));
      }
    });

    ws.on('close', () => {
      const set = sockets.get(room.code)?.get(player.id);
      set?.delete(ws);
      if (set && set.size === 0 && room.players.has(player.id)) room.setConnected(player.id, false);
    });
  };

  // Ping régulier pour détecter les connexions mortes + nettoyage des rooms abandonnées.
  const heartbeat = setInterval(() => {
    for (const ws of wss.clients) {
      if (!ws.isAlive) { ws.terminate(); continue; }
      ws.isAlive = false;
      ws.ping();
    }
    const now = Date.now();
    for (const room of [...rooms.values()]) {
      const anyoneConnected = [...room.players.values()].some((p) => !p.isBot && p.connected);
      if (!anyoneConnected && now - (room.lastActivity ?? now) > IDLE_ROOM_TTL_MS) destroyRoom(room);
    }
  }, 25_000);
  heartbeat.unref();

  const close = () => new Promise((resolve) => {
    clearInterval(heartbeat);
    for (const room of [...rooms.values()]) destroyRoom(room);
    for (const ws of wss.clients) ws.terminate();
    server.closeAllConnections?.();
    server.close(() => resolve());
  });

  return { server, rooms, close };
}

// ---------------------------------------------------------------- validation

function validateName(raw) {
  const name = typeof raw === 'string' ? raw.trim() : '';
  if (name.length < 3 || name.length > 16) throw new GameError('INVALID_NAME', 400);
  return name;
}

function validateAvatar(raw) {
  if (typeof raw !== 'string' || raw.length > 512) return null;
  return /^https:\/\//.test(raw) ? raw : null;
}

function validateSettings(raw = {}) {
  const int = (value, min, max, fallback) => {
    const n = Number.isInteger(value) ? value : fallback;
    if (n < min || n > max) throw new GameError('INVALID_SETTINGS', 400);
    return n;
  };
  const maxPlayers = int(raw.maxPlayers, 6, 16, 8);
  const composition = {};
  for (const key of ROLE_KEYS) composition[key] = int(raw.composition?.[key], 0, 16, 0);
  if (composition.WEREWOLF < 1) composition.WEREWOLF = 1;
  return {
    maxPlayers,
    composition,
    nightSeconds: int(raw.nightSeconds, 10, 120, 30),
    debateSeconds: int(raw.debateSeconds, 30, 600, 120),
    voteSeconds: int(raw.voteSeconds, 15, 180, 60),
  };
}

const sessionOf = (room, player) => ({
  roomCode: room.code,
  playerId: player.id,
  token: player.token,
  status: room.status,
  isHost: room.hostId === player.id,
});

const BOT_NAMES = ['Bot Gaston', 'Bot Mireille', 'Bot Lucien', 'Bot Odette', 'Bot Firmin', 'Bot Huguette',
  'Bot Marcel', 'Bot Simone', 'Bot Ernest', 'Bot Germaine', 'Bot Albert', 'Bot Paulette', 'Bot Jules',
  'Bot Yvette', 'Bot Raoul', 'Bot Josette'];

const botName = (room) => {
  const taken = new Set([...room.players.values()].map((p) => p.name));
  return BOT_NAMES.find((name) => !taken.has(name)) ?? `Bot ${room.players.size + 1}`;
};

export { Status };
