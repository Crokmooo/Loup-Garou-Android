// Une room = un groupe de joueurs qui enchaîne des parties.
// Toute la logique du maître du jeu (phases, votes, morts, victoire) vit ici.

import { randomBytes, randomUUID } from 'node:crypto';
import { Camp, Role, campOf, fitComposition, shuffle } from './roles.js';

export const Status = Object.freeze({ LOBBY: 'LOBBY', IN_GAME: 'IN_GAME', ENDED: 'ENDED' });

export const Phase = Object.freeze({
  LOBBY: 'LOBBY',
  NIGHT_INTRO: 'NIGHT_INTRO',
  NIGHT_WOLVES: 'NIGHT_WOLVES',
  NIGHT_SEER: 'NIGHT_SEER',
  NIGHT_WITCH: 'NIGHT_WITCH',
  DAY_ANNOUNCE: 'DAY_ANNOUNCE',
  HUNTER: 'HUNTER',
  DAY_DEBATE: 'DAY_DEBATE',
  DAY_VOTE: 'DAY_VOTE',
  DAY_RESULT: 'DAY_RESULT',
  ENDED: 'ENDED',
});

export const Cause = Object.freeze({
  DEVOURED: 'DEVOURED',
  POISONED: 'POISONED',
  VOTED: 'VOTED',
  SHOT: 'SHOT',
  LEFT: 'LEFT',
});

export const Action = Object.freeze({
  WOLF_VOTE: 'WOLF_VOTE',
  SEER_LOOK: 'SEER_LOOK',
  WITCH: 'WITCH',
  DAY_VOTE: 'DAY_VOTE',
  HUNTER_SHOOT: 'HUNTER_SHOOT',
});

/** Durées fixes (en secondes) des étapes qui ne dépendent pas des réglages de la room. */
export const FixedDurations = Object.freeze({
  NIGHT_INTRO: 12,
  DAY_ANNOUNCE: 8,
  DAY_RESULT: 6,
  ABSENT_ROLE: 5,
});

export const CHAT_MAX_LENGTH = 200;

export class GameError extends Error {
  constructor(code, httpStatus = 409) {
    super(code);
    this.code = code;
    this.httpStatus = httpStatus;
  }
}

export class Room {
  constructor({
    code,
    settings,
    minPlayers = 6,
    random = Math.random,
    timers = { setTimeout, clearTimeout },
    now = Date.now,
    onChange = () => {},
    onKick = () => {},
  }) {
    this.code = code;
    this.settings = settings;
    this.minPlayers = minPlayers;
    this.random = random;
    this.timers = timers;
    this.now = now;
    this.onChange = onChange;
    this.onKick = onKick;

    /** @type {Map<string, object>} ordre d'insertion = ordre d'arrivée */
    this.players = new Map();
    this.hostId = null;
    this._resetGame();
  }

  // ---------------------------------------------------------------- Lobby

  addPlayer({ name, avatarUrl, isBot = false }) {
    if (this.status !== Status.LOBBY) throw new GameError('GAME_ALREADY_STARTED');
    if (this.players.size >= this.settings.maxPlayers) throw new GameError('ROOM_FULL');
    const lower = name.toLowerCase();
    if ([...this.players.values()].some((p) => p.name.toLowerCase() === lower)) {
      throw new GameError('NAME_TAKEN');
    }
    const player = {
      id: randomUUID(),
      token: randomBytes(24).toString('hex'),
      name,
      avatarUrl: avatarUrl ?? null,
      isBot,
      ready: isBot,
      connected: isBot,
      alive: true,
      role: null,
    };
    this.players.set(player.id, player);
    if (!this.hostId) this.hostId = player.id;
    this._changed();
    return player;
  }

  findByToken(token) {
    if (!token) return null;
    return [...this.players.values()].find((p) => p.token === token) ?? null;
  }

  setConnected(playerId, connected) {
    const player = this.players.get(playerId);
    if (!player || player.isBot) return;
    player.connected = connected;
    this._changed();
  }

  setReady(playerId, ready) {
    if (this.status !== Status.LOBBY) throw new GameError('NOT_IN_LOBBY');
    this._player(playerId).ready = Boolean(ready);
    this._changed();
  }

  kick(byId, targetId) {
    this._requireHost(byId);
    if (this.status !== Status.LOBBY) throw new GameError('NOT_IN_LOBBY');
    if (byId === targetId) throw new GameError('CANNOT_KICK_SELF', 400);
    const target = this._player(targetId);
    this.players.delete(target.id);
    this.onKick(target);
    this._changed();
  }

  /** Départ volontaire. Retourne true si la room est vide (plus aucun humain). */
  leave(playerId) {
    const player = this._player(playerId);
    if (this.status === Status.IN_GAME) {
      player.connected = false;
      player.left = true;
      if (player.alive) {
        this._kill([player.id], Cause.LEFT, { triggersHunter: false });
        const winner = this._winner();
        if (winner) this._end(winner);
      }
    } else {
      this.players.delete(player.id);
    }
    if (this.hostId === player.id) this._transferHost();
    this._changed();
    return this.humanCount() === 0;
  }

  humanCount() {
    return [...this.players.values()].filter((p) => !p.isBot && !p.left).length;
  }

  start(byId) {
    this._requireHost(byId);
    if (this.status !== Status.LOBBY) throw new GameError('GAME_ALREADY_STARTED');
    const everyone = [...this.players.values()];
    if (everyone.length < this.minPlayers) throw new GameError('NOT_ENOUGH_PLAYERS');
    if (everyone.some((p) => p.id !== this.hostId && !p.ready)) throw new GameError('PLAYERS_NOT_READY');

    const deck = shuffle(fitComposition(this.settings.composition, everyone.length), this.random);
    everyone.forEach((player, index) => {
      player.role = deck[index];
      player.alive = true;
      player.left = false;
    });
    this.status = Status.IN_GAME;
    this.gameId = randomUUID();
    this.day = 1;
    this._enterPhase(Phase.NIGHT_INTRO, FixedDurations.NIGHT_INTRO,
      'La nuit tombe sur le village. Découvre ton rôle en secret.');
  }

  /** « Rejouer » : retour au lobby avec les mêmes joueurs. */
  restart() {
    if (this.status !== Status.ENDED) return;
    for (const [id, player] of this.players) {
      if (player.left) this.players.delete(id);
    }
    for (const player of this.players.values()) {
      player.ready = player.isBot;
      player.alive = true;
      player.role = null;
    }
    if (!this.players.has(this.hostId)) this._transferHost();
    this._resetGame();
    this._changed();
  }

  skipDebate(byId) {
    this._requireHost(byId);
    if (this.phase !== Phase.DAY_DEBATE) throw new GameError('WRONG_PHASE');
    this._startVote();
  }

  dispose() {
    this._clearTimers();
  }

  // --------------------------------------------------------------- Chat

  canChat(playerId) {
    const player = this.players.get(playerId);
    return this.status === Status.IN_GAME && this.phase === Phase.DAY_VOTE && Boolean(player?.alive);
  }

  sendChat(playerId, rawText) {
    if (!this.canChat(playerId)) throw new GameError('CHAT_CLOSED', 403);
    const text = typeof rawText === 'string' ? rawText.replace(/\s+/g, ' ').trim() : '';
    if (text.length === 0 || text.length > CHAT_MAX_LENGTH) throw new GameError('INVALID_MESSAGE', 400);
    this.chat.push({ id: ++this.chatSeq, day: this.day, playerId, text });
    this._changed();
  }

  // ------------------------------------------------------------ Actions

  /** Ce que ce joueur peut faire maintenant : { kind, targets } ou null. */
  availableAction(playerId) {
    const player = this.players.get(playerId);
    if (!player || this.status !== Status.IN_GAME) return null;
    const alive = this._alive();
    const others = alive.filter((p) => p.id !== player.id).map((p) => p.id);

    switch (this.phase) {
      case Phase.NIGHT_WOLVES:
        if (!player.alive || player.role !== Role.WEREWOLF) return null;
        return { kind: Action.WOLF_VOTE, targets: alive.filter((p) => p.role !== Role.WEREWOLF).map((p) => p.id) };
      case Phase.NIGHT_SEER:
        if (!player.alive || player.role !== Role.SEER || this.night.seerDone) return null;
        return { kind: Action.SEER_LOOK, targets: others };
      case Phase.NIGHT_WITCH:
        if (!player.alive || player.role !== Role.WITCH || this.night.witchDone) return null;
        return { kind: Action.WITCH, targets: this.potions.death ? others : [] };
      case Phase.DAY_VOTE: {
        if (!player.alive) return null;
        const pool = this.vote.candidates ?? alive.map((p) => p.id);
        return { kind: Action.DAY_VOTE, targets: pool.filter((id) => id !== player.id) };
      }
      case Phase.HUNTER:
        if (this.pendingHunters[0] !== player.id) return null;
        return { kind: Action.HUNTER_SHOOT, targets: others };
      default:
        return null;
    }
  }

  handleAction(playerId, message) {
    const player = this._player(playerId);
    switch (message?.type) {
      case 'READY':
        return this.setReady(playerId, message.ready);
      case 'KICK':
        return this.kick(playerId, message.playerId);
      case 'SKIP':
        return this.skipDebate(playerId);
      case 'RESTART':
        return this.restart();
      case 'CHAT':
        return this.sendChat(playerId, message.text);
      case Action.WOLF_VOTE:
      case Action.SEER_LOOK:
      case Action.WITCH:
      case Action.DAY_VOTE:
      case Action.HUNTER_SHOOT:
        return this._gameAction(player, message);
      default:
        throw new GameError('UNKNOWN_ACTION', 400);
    }
  }

  _gameAction(player, message) {
    const available = this.availableAction(player.id);
    if (!available || available.kind !== message.type) throw new GameError('ACTION_NOT_ALLOWED', 403);
    const { targetId } = message;
    const validTarget = (id) => available.targets.includes(id);

    switch (message.type) {
      case Action.WOLF_VOTE: {
        if (!validTarget(targetId)) throw new GameError('INVALID_TARGET', 400);
        this.night.wolfVotes.set(player.id, targetId);
        const wolves = this._alive().filter((p) => p.role === Role.WEREWOLF);
        const choices = new Set(wolves.map((w) => this.night.wolfVotes.get(w.id)));
        if (wolves.every((w) => this.night.wolfVotes.has(w.id)) && choices.size === 1) return this._endWolves();
        return this._changed();
      }
      case Action.SEER_LOOK: {
        if (!validTarget(targetId)) throw new GameError('INVALID_TARGET', 400);
        this.night.seerDone = true;
        this.seerResults.push({ day: this.day, playerId: targetId, role: this.players.get(targetId).role });
        return this._endSeer();
      }
      case Action.WITCH: {
        const save = Boolean(message.save) && this.potions.life && this.night.victimId !== null;
        const killId = message.killTargetId ?? null;
        if (killId !== null && !validTarget(killId)) throw new GameError('INVALID_TARGET', 400);
        this.night.witchDone = true;
        this.night.witchSave = save;
        this.night.witchKillId = killId;
        return this._endWitch();
      }
      case Action.DAY_VOTE: {
        if (!validTarget(targetId)) throw new GameError('INVALID_TARGET', 400);
        this.vote.votes.set(player.id, targetId);
        if (this._alive().every((p) => this.vote.votes.has(p.id))) return this._endVote();
        return this._changed();
      }
      case Action.HUNTER_SHOOT: {
        if (!validTarget(targetId)) throw new GameError('INVALID_TARGET', 400);
        return this._resolveHunter(targetId);
      }
    }
  }

  // -------------------------------------------------------- Déroulé MJ

  _startNight() {
    this.night = freshNight();
    this.lastDeaths = [];
    this._enterPhase(Phase.NIGHT_WOLVES, this.settings.nightSeconds,
      `Nuit ${this.day} — les loups-garous se réveillent et choisissent une victime.`);
  }

  _endWolves() {
    const tally = countVotes(this.night.wolfVotes);
    let victimId = pickTop(tally, this.random);
    if (!victimId) {
      // Action par défaut : les loups dévorent quelqu'un au hasard.
      const prey = this._alive().filter((p) => p.role !== Role.WEREWOLF);
      victimId = prey.length ? prey[Math.floor(this.random() * prey.length)].id : null;
    }
    this.night.victimId = victimId;
    const seerAlive = this._aliveWithRole(Role.SEER);
    this._enterPhase(Phase.NIGHT_SEER, seerAlive ? this.settings.nightSeconds : FixedDurations.ABSENT_ROLE,
      'Les loups se rendorment. La voyante se réveille et sonde l\'âme d\'un joueur.');
  }

  _endSeer() {
    const witchCanAct = this._aliveWithRole(Role.WITCH) && (this.potions.life || this.potions.death);
    this._enterPhase(Phase.NIGHT_WITCH, witchCanAct ? this.settings.nightSeconds : FixedDurations.ABSENT_ROLE,
      'La voyante se rendort. La sorcière se réveille et peut utiliser ses potions.');
  }

  _endWitch() {
    const { victimId, witchSave, witchKillId } = this.night;
    if (witchSave) this.potions.life = false;
    if (witchKillId) this.potions.death = false;

    this.lastDeaths = [];
    if (victimId && !witchSave) this._kill([victimId], Cause.DEVOURED);
    if (witchKillId) this._kill([witchKillId], Cause.POISONED); // sans effet si déjà dévoré

    const names = this.lastDeaths.map((d) => this.players.get(d.playerId).name);
    const text = names.length === 0
      ? 'Le village se réveille. Miracle : personne n\'est mort cette nuit.'
      : `Le village se réveille. Cette nuit, ${joinNames(names)} ${names.length > 1 ? 'ont' : 'a'} perdu la vie.`;
    this._enterPhase(Phase.DAY_ANNOUNCE, FixedDurations.DAY_ANNOUNCE, text);
    this.afterDeaths = () => this._startDebate();
  }

  _startDebate() {
    this.vote = freshVote();
    this._enterPhase(Phase.DAY_DEBATE, this.settings.debateSeconds,
      `Jour ${this.day} — le village débat à voix haute. Qui sont les loups ?`);
  }

  _startVote(candidates = null) {
    this.vote = { votes: new Map(), candidates, revote: candidates !== null };
    const text = candidates
      ? `Égalité ! Nouveau vote entre ${joinNames(candidates.map((id) => this.players.get(id).name))}.`
      : 'Le débat est clos : votez pour éliminer un suspect.';
    this._enterPhase(Phase.DAY_VOTE, this.settings.voteSeconds, text);
  }

  _endVote() {
    const tally = countVotes(this.vote.votes);
    const max = Math.max(0, ...tally.values());
    const top = [...tally.entries()].filter(([, count]) => count === max && max > 0).map(([id]) => id);
    this.events.push({ day: this.day, type: 'VOTE', targetId: top.length === 1 ? top[0] : null, votes: max });

    if (top.length > 1 && !this.vote.revote) return this._startVote(top);

    this.lastDeaths = [];
    let text;
    if (top.length === 1) {
      this._kill([top[0]], Cause.VOTED);
      const victim = this.players.get(top[0]);
      text = `Le village a éliminé ${victim.name}. C'était ${roleLabel(victim.role)}.`;
    } else {
      text = top.length > 1 ? 'Nouvelle égalité : personne n\'est éliminé aujourd\'hui.' : 'Personne n\'a voté : personne n\'est éliminé.';
    }
    this._enterPhase(Phase.DAY_RESULT, FixedDurations.DAY_RESULT, text);
    this.afterDeaths = () => {
      this.day += 1;
      this._startNight();
    };
  }

  /** Après une annonce de morts : tir du chasseur éventuel, puis victoire, puis suite. */
  _continueAfterDeaths() {
    if (this.pendingHunters.length > 0) {
      const hunter = this.players.get(this.pendingHunters[0]);
      return this._enterPhase(Phase.HUNTER, this.settings.nightSeconds,
        `${hunter.name} était chasseur : dans un dernier souffle, il emporte quelqu'un avec lui.`);
    }
    const winner = this._winner();
    if (winner) return this._end(winner);
    return this.afterDeaths();
  }

  _resolveHunter(targetId) {
    this.pendingHunters.shift();
    this.lastDeaths = [];
    if (targetId) this._kill([targetId], Cause.SHOT);
    this._continueAfterDeaths();
  }

  _onPhaseTimeout() {
    switch (this.phase) {
      case Phase.NIGHT_INTRO:
        return this._startNight();
      case Phase.NIGHT_WOLVES:
        return this._endWolves();
      case Phase.NIGHT_SEER:
        return this._endSeer();
      case Phase.NIGHT_WITCH:
        return this._endWitch();
      case Phase.DAY_ANNOUNCE:
      case Phase.DAY_RESULT:
        return this._continueAfterDeaths();
      case Phase.DAY_DEBATE:
        return this._startVote(this.vote?.candidates ?? null);
      case Phase.DAY_VOTE:
        return this._endVote();
      case Phase.HUNTER:
        return this._resolveHunter(null); // action par défaut : le chasseur ne tire pas
      default:
        return undefined;
    }
  }

  _end(winner) {
    this.status = Status.ENDED;
    this.winner = winner;
    this._enterPhase(Phase.ENDED, 0,
      winner === Camp.VILLAGE ? 'Tous les loups sont morts : le village a gagné !' : 'Les loups-garous ont dévoré le village !');
  }

  // ------------------------------------------------------------ Outils

  _kill(ids, cause, { triggersHunter = true } = {}) {
    for (const id of ids) {
      const player = this.players.get(id);
      if (!player || !player.alive) continue;
      player.alive = false;
      const death = { day: this.day, playerId: id, role: player.role, cause };
      this.events.push({ ...death, type: 'DEATH' });
      this.lastDeaths.push(death);
      if (triggersHunter && player.role === Role.HUNTER) this.pendingHunters.push(id);
    }
  }

  _winner() {
    const alive = this._alive();
    const wolves = alive.filter((p) => campOf(p.role) === Camp.WOLVES).length;
    if (wolves === 0) return Camp.VILLAGE;
    if (wolves >= alive.length - wolves) return Camp.WOLVES;
    return null;
  }

  _enterPhase(phase, seconds, narration) {
    this._clearTimers();
    this.phase = phase;
    this.narration = narration;
    this.phaseDurationMs = seconds * 1000;
    this.phaseEndsAt = seconds > 0 ? this.now() + seconds * 1000 : null;
    if (seconds > 0) {
      this.phaseTimer = this.timers.setTimeout(() => this._onPhaseTimeout(), seconds * 1000);
    }
    this._changed();
    this._scheduleBots();
  }

  /** Les bots (mode démo) jouent un coup aléatoire valide après un petit délai. */
  _scheduleBots() {
    for (const bot of this.players.values()) {
      if (!bot.isBot) continue;
      const available = this.availableAction(bot.id);
      if (!available) continue;
      const delay = 1500 + Math.floor(this.random() * 2500);
      const handle = this.timers.setTimeout(() => {
        const still = this.availableAction(bot.id);
        if (!still || still.kind !== available.kind) return;
        const pick = still.targets[Math.floor(this.random() * still.targets.length)] ?? null;
        try {
          if (still.kind === Action.WITCH) this.handleAction(bot.id, { type: Action.WITCH, save: this.random() < 0.5, killTargetId: null });
          else this.handleAction(bot.id, { type: still.kind, targetId: pick });
        } catch {
          // un bot ne doit jamais faire tomber la partie
        }
      }, delay);
      this.botTimers.push(handle);
    }
  }

  _clearTimers() {
    if (this.phaseTimer) this.timers.clearTimeout(this.phaseTimer);
    this.phaseTimer = null;
    for (const handle of this.botTimers ?? []) this.timers.clearTimeout(handle);
    this.botTimers = [];
  }

  _resetGame() {
    this._clearTimers();
    this.status = Status.LOBBY;
    this.phase = Phase.LOBBY;
    this.narration = 'En attente des joueurs…';
    this.gameId = null;
    this.day = 0;
    this.phaseEndsAt = null;
    this.phaseDurationMs = 0;
    this.night = freshNight();
    this.vote = freshVote();
    this.potions = { life: true, death: true };
    this.seerResults = [];
    this.events = [];
    this.lastDeaths = [];
    this.pendingHunters = [];
    this.afterDeaths = () => {};
    this.winner = null;
    this.chat = [];
    this.chatSeq = 0;
  }

  _transferHost() {
    const next = [...this.players.values()].find((p) => !p.isBot && !p.left);
    this.hostId = next?.id ?? null;
  }

  _requireHost(playerId) {
    if (playerId !== this.hostId) throw new GameError('NOT_HOST', 403);
  }

  _player(id) {
    const player = this.players.get(id);
    if (!player) throw new GameError('PLAYER_NOT_FOUND', 404);
    return player;
  }

  _alive() {
    return [...this.players.values()].filter((p) => p.alive);
  }

  _aliveWithRole(role) {
    return this._alive().some((p) => p.role === role);
  }

  _changed() {
    this.onChange(this);
  }
}

// ---------------------------------------------------------------- helpers

const freshNight = () => ({
  wolfVotes: new Map(),
  victimId: null,
  seerDone: false,
  witchDone: false,
  witchSave: false,
  witchKillId: null,
});

const freshVote = () => ({ votes: new Map(), candidates: null, revote: false });

export function countVotes(votes) {
  const tally = new Map();
  for (const target of votes.values()) {
    if (target) tally.set(target, (tally.get(target) ?? 0) + 1);
  }
  return tally;
}

/** Cible la plus votée ; en cas d'égalité, tirage au sort. */
export function pickTop(tally, random = Math.random) {
  const max = Math.max(0, ...tally.values());
  if (max === 0) return null;
  const top = [...tally.entries()].filter(([, count]) => count === max).map(([id]) => id);
  return top[Math.floor(random() * top.length)];
}

const joinNames = (names) =>
  names.length <= 1 ? (names[0] ?? '') : `${names.slice(0, -1).join(', ')} et ${names.at(-1)}`;

const roleLabel = (role) => ({
  [Role.VILLAGER]: 'un villageois',
  [Role.WEREWOLF]: 'un loup-garou',
  [Role.SEER]: 'la voyante',
  [Role.WITCH]: 'la sorcière',
  [Role.HUNTER]: 'le chasseur',
}[role] ?? 'un inconnu');
