import { test } from 'node:test';
import assert from 'node:assert/strict';
import { Room, Phase, Status, Cause, CHAT_MAX_LENGTH } from '../src/room.js';
import { Role, fitComposition } from '../src/roles.js';
import { viewFor } from '../src/view.js';

// Timers manuels : aucune attente réelle, on déclenche les fins de phase à la main.
const manualTimers = { setTimeout: () => ({}), clearTimeout: () => {} };

function setupRoom(roles) {
  const room = new Room({
    code: 'TEST1',
    settings: {
      maxPlayers: 16,
      composition: { WEREWOLF: 1 },
      nightSeconds: 30,
      debateSeconds: 60,
      voteSeconds: 30,
    },
    minPlayers: 2,
    timers: manualTimers,
    random: () => 0,
  });
  const players = roles.map((_, i) => room.addPlayer({ name: `Joueur${i}` }));
  players.forEach((p) => room.setReady(p.id, true));
  room.start(players[0].id);
  // On impose les rôles pour des scénarios déterministes.
  players.forEach((p, i) => { p.role = roles[i]; });
  return { room, players };
}

test('fitComposition remplit avec des villageois et borne les loups', () => {
  const deck = fitComposition({ WEREWOLF: 5, SEER: 1, WITCH: 1, HUNTER: 1 }, 6);
  assert.equal(deck.length, 6);
  assert.equal(deck.filter((r) => r === Role.WEREWOLF).length, 2);
  assert.ok(deck.includes(Role.SEER));
});

test('le lobby refuse les pseudos en double et les rooms pleines', () => {
  const room = new Room({ code: 'X', settings: { maxPlayers: 6, composition: {} }, timers: manualTimers });
  room.addPlayer({ name: 'Léa' });
  assert.throws(() => room.addPlayer({ name: 'léa' }), /NAME_TAKEN/);
  for (let i = 0; i < 5; i++) room.addPlayer({ name: `P${i}xx` });
  assert.throws(() => room.addPlayer({ name: 'Encore' }), /ROOM_FULL/);
});

test('seul l\'hôte lance, et seulement quand tout le monde est prêt', () => {
  const room = new Room({ code: 'X', settings: { maxPlayers: 8, composition: { WEREWOLF: 1 } }, minPlayers: 3, timers: manualTimers });
  const [host, a, b] = ['Hôte', 'Alice', 'Bruno'].map((name) => room.addPlayer({ name }));
  assert.throws(() => room.start(a.id), /NOT_HOST/);
  assert.throws(() => room.start(host.id), /PLAYERS_NOT_READY/);
  room.setReady(a.id, true);
  room.setReady(b.id, true);
  room.start(host.id);
  assert.equal(room.status, Status.IN_GAME);
  assert.equal(room.phase, Phase.NIGHT_INTRO);
});

test('nuit complète : loups, voyante, sorcière sauve, personne ne meurt', () => {
  const { room, players } = setupRoom([Role.WEREWOLF, Role.SEER, Role.WITCH, Role.VILLAGER, Role.VILLAGER]);
  const [wolf, seer, witch, villager] = players;
  room._onPhaseTimeout(); // fin de l'intro
  assert.equal(room.phase, Phase.NIGHT_WOLVES);

  room.handleAction(wolf.id, { type: 'WOLF_VOTE', targetId: villager.id });
  assert.equal(room.phase, Phase.NIGHT_SEER, 'vote unanime = fin anticipée');

  room.handleAction(seer.id, { type: 'SEER_LOOK', targetId: wolf.id });
  assert.deepEqual(viewFor(room, seer.id).seerResults.at(-1), { day: 1, playerId: wolf.id, role: Role.WEREWOLF });
  assert.equal(viewFor(room, villager.id).seerResults.length, 0, 'les autres ne voient pas la vision');

  assert.equal(room.phase, Phase.NIGHT_WITCH);
  assert.equal(viewFor(room, witch.id).witch.victimId, villager.id);
  room.handleAction(witch.id, { type: 'WITCH', save: true, killTargetId: null });

  assert.equal(room.phase, Phase.DAY_ANNOUNCE);
  assert.equal(villager.alive, true);
  assert.equal(room.potions.life, false);
});

test('équité : un villageois ne voit pas les rôles cachés, un loup voit ses coéquipiers', () => {
  const { room, players } = setupRoom([Role.WEREWOLF, Role.WEREWOLF, Role.VILLAGER, Role.VILLAGER, Role.SEER, Role.VILLAGER]);
  const villagerView = viewFor(room, players[2].id);
  assert.equal(villagerView.players.find((p) => p.id === players[0].id).role, null);
  const wolfView = viewFor(room, players[0].id);
  assert.equal(wolfView.players.find((p) => p.id === players[1].id).role, Role.WEREWOLF);
  assert.equal(wolfView.players.find((p) => p.id === players[4].id).role, null);
});

test('vote du jour : égalité -> second vote, nouvelle égalité -> personne', () => {
  const { room, players } = setupRoom([Role.WEREWOLF, Role.VILLAGER, Role.VILLAGER, Role.VILLAGER, Role.VILLAGER]);
  room._onPhaseTimeout(); // intro
  room._onPhaseTimeout(); // loups -> victime par défaut
  room._onPhaseTimeout(); // voyante absente
  room._onPhaseTimeout(); // sorcière absente
  assert.equal(room.phase, Phase.DAY_ANNOUNCE);
  room._onPhaseTimeout(); // annonce -> débat
  assert.equal(room.phase, Phase.DAY_DEBATE);
  room.skipDebate(players[0].id);
  assert.equal(room.phase, Phase.DAY_VOTE);

  const alive = players.filter((p) => p.alive);
  assert.equal(alive.length, 4);
  const [a, b, c, d] = alive;
  room.handleAction(a.id, { type: 'DAY_VOTE', targetId: b.id });
  room.handleAction(b.id, { type: 'DAY_VOTE', targetId: a.id });
  room.handleAction(c.id, { type: 'DAY_VOTE', targetId: a.id });
  room.handleAction(d.id, { type: 'DAY_VOTE', targetId: b.id });

  assert.equal(room.phase, Phase.DAY_VOTE);
  assert.deepEqual(new Set(room.vote.candidates), new Set([a.id, b.id]));
  room._onPhaseTimeout(); // personne ne revote
  assert.equal(room.phase, Phase.DAY_RESULT);
  assert.ok(alive.every((p) => p.alive));
});

test('le chasseur tire en mourant et le village gagne', () => {
  const { room, players } = setupRoom([Role.WEREWOLF, Role.HUNTER, Role.VILLAGER, Role.VILLAGER]);
  const [wolf, hunter] = players;
  room._onPhaseTimeout(); // intro
  room.handleAction(wolf.id, { type: 'WOLF_VOTE', targetId: hunter.id });
  room._onPhaseTimeout(); // voyante absente
  room._onPhaseTimeout(); // sorcière absente
  room._onPhaseTimeout(); // annonce
  assert.equal(room.phase, Phase.HUNTER);
  assert.equal(viewFor(room, hunter.id).action.kind, 'HUNTER_SHOOT');

  room.handleAction(hunter.id, { type: 'HUNTER_SHOOT', targetId: wolf.id });
  assert.equal(room.status, Status.ENDED);
  assert.equal(room.winner, 'VILLAGE');
  assert.equal(room.events.find((e) => e.playerId === wolf.id).cause, Cause.SHOT);
});

test('les loups gagnent quand ils sont aussi nombreux que les villageois', () => {
  const { room, players } = setupRoom([Role.WEREWOLF, Role.VILLAGER, Role.VILLAGER]);
  room._onPhaseTimeout();
  room.handleAction(players[0].id, { type: 'WOLF_VOTE', targetId: players[1].id });
  room._onPhaseTimeout();
  room._onPhaseTimeout();
  room._onPhaseTimeout();
  assert.equal(room.status, Status.ENDED);
  assert.equal(room.winner, 'WOLVES');
  assert.ok(viewFor(room, players[2].id).players.every((p) => p.role !== null), 'fin : tous les rôles révélés');
});

test('rejouer ramène tout le monde au lobby', () => {
  const { room, players } = setupRoom([Role.WEREWOLF, Role.VILLAGER, Role.VILLAGER]);
  room._end('WOLVES');
  room.restart();
  assert.equal(room.status, Status.LOBBY);
  assert.ok(players.every((p) => p.role === null && p.alive && !p.ready));
});

test('une action hors de son tour est refusée', () => {
  const { room, players } = setupRoom([Role.WEREWOLF, Role.VILLAGER, Role.VILLAGER]);
  room._onPhaseTimeout();
  assert.throws(() => room.handleAction(players[1].id, { type: 'WOLF_VOTE', targetId: players[2].id }), /ACTION_NOT_ALLOWED/);
  assert.throws(() => room.handleAction(players[0].id, { type: 'WOLF_VOTE', targetId: players[0].id }), /INVALID_TARGET/);
});

test('chat : ouvert aux vivants pendant le vote seulement, puis vidé le jour suivant', () => {
  const { room, players } = setupRoom([Role.WEREWOLF, Role.VILLAGER, Role.VILLAGER, Role.VILLAGER, Role.VILLAGER]);
  for (let i = 0; i < 5; i++) room._onPhaseTimeout(); // jusqu'au débat
  const [a, b] = players.filter((p) => p.alive);
  const dead = players.find((p) => !p.alive);

  assert.equal(room.phase, Phase.DAY_DEBATE);
  assert.throws(() => room.handleAction(a.id, { type: 'CHAT', text: 'Trop tôt' }), /CHAT_CLOSED/);

  room.skipDebate(players[0].id);
  assert.equal(viewFor(room, a.id).chatOpen, true);
  room.handleAction(a.id, { type: 'CHAT', text: '  C\'est   lui,\nle loup !  ' });
  assert.deepEqual(viewFor(room, b.id).chat, [{ id: 1, playerId: a.id, text: 'C\'est lui, le loup !' }]);

  room.handleAction(a.id, { type: 'CHAT', text: 'Encore' });

  assert.throws(() => room.handleAction(b.id, { type: 'CHAT', text: '   ' }), /INVALID_MESSAGE/);
  assert.throws(() => room.handleAction(b.id, { type: 'CHAT', text: 'x'.repeat(CHAT_MAX_LENGTH + 1) }), /INVALID_MESSAGE/);
  assert.throws(() => room.handleAction(b.id, { type: 'CHAT', text: 42 }), /INVALID_MESSAGE/);

  assert.equal(viewFor(room, dead.id).chatOpen, false);
  assert.equal(viewFor(room, dead.id).chat.length, 2);
  assert.throws(() => room.handleAction(dead.id, { type: 'CHAT', text: 'Vengeance !' }), /CHAT_CLOSED/);

  room._onPhaseTimeout();
  assert.equal(room.phase, Phase.DAY_RESULT);
  assert.equal(viewFor(room, a.id).chatOpen, false);
  assert.equal(viewFor(room, a.id).chat.length, 2);

  room._onPhaseTimeout();
  assert.equal(room.phase, Phase.NIGHT_WOLVES);
  assert.deepEqual(viewFor(room, a.id).chat, []);
});
