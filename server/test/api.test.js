import { test } from 'node:test';
import assert from 'node:assert/strict';
import { WebSocket } from 'ws';
import { createApp } from '../src/app.js';

async function withServer(fn) {
  const app = createApp({ minPlayers: 2, log: () => {} });
  await new Promise((resolve) => app.server.listen(0, resolve));
  const base = `http://127.0.0.1:${app.server.address().port}`;
  try {
    await fn(base, app);
  } finally {
    await app.close();
  }
}

const post = (url, body, token) => fetch(url, {
  method: 'POST',
  headers: { 'content-type': 'application/json', ...(token ? { authorization: `Bearer ${token}` } : {}) },
  body: JSON.stringify(body ?? {}),
});

test('créer, rejoindre, erreurs métier', async () => {
  await withServer(async (base) => {
    const created = await post(`${base}/api/rooms`, { name: 'Max', settings: { maxPlayers: 6, composition: { WEREWOLF: 1 } } });
    assert.equal(created.status, 201);
    const host = await created.json();
    assert.match(host.roomCode, /^[A-Z2-9]{5}$/);

    const joined = await post(`${base}/api/rooms/${host.roomCode.toLowerCase()}/join`, { name: 'Léa' });
    assert.equal(joined.status, 200);

    assert.equal((await (await post(`${base}/api/rooms/ZZZZZ/join`, { name: 'Tom' })).json()).error, 'ROOM_NOT_FOUND');
    assert.equal((await (await post(`${base}/api/rooms/${host.roomCode}/join`, { name: 'lÉa' })).json()).error, 'NAME_TAKEN');
    assert.equal((await post(`${base}/api/rooms/${host.roomCode}/join`, { name: 'ab' })).status, 400);
    assert.equal((await post(`${base}/api/rooms/${host.roomCode}/start`, {}, 'mauvais-token')).status, 401);
  });
});

test('WebSocket : état initial puis mise à jour en temps réel', async () => {
  await withServer(async (base) => {
    const host = await (await post(`${base}/api/rooms`, { name: 'Max' })).json();
    const ws = new WebSocket(`${base.replace('http', 'ws')}/ws?room=${host.roomCode}&token=${host.token}`);
    const states = [];
    ws.on('message', (raw) => states.push(JSON.parse(raw.toString())));
    await new Promise((resolve) => ws.on('open', resolve));
    await post(`${base}/api/rooms/${host.roomCode}/bots`, { count: 3 }, host.token);
    await new Promise((resolve) => setTimeout(resolve, 100));

    const last = states.at(-1);
    assert.equal(last.type, 'STATE');
    assert.equal(last.state.players.length, 4);
    assert.equal(last.state.you.isHost, true);

    assert.equal((await post(`${base}/api/rooms/${host.roomCode}/start`, {}, host.token)).status, 204);
    await new Promise((resolve) => setTimeout(resolve, 100));
    assert.equal(states.at(-1).state.phase, 'NIGHT_INTRO');
    assert.ok(states.at(-1).state.you.role, 'le joueur connaît son rôle');
    ws.close();
  });
});
