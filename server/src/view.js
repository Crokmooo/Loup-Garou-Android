// Projection de l'état d'une room pour UN joueur donné.
// C'est ici que se joue l'équité : chacun ne reçoit que ce que son rôle a le droit de voir.

import { Role } from './roles.js';
import { Phase, Status } from './room.js';

export function viewFor(room, viewerId) {
  const viewer = room.players.get(viewerId);
  const inGame = room.status === Status.IN_GAME;
  const ended = room.status === Status.ENDED;
  const viewerIsWolf = viewer?.role === Role.WEREWOLF;

  const roleVisible = (player) =>
    player.id === viewerId ||
    ended ||
    (inGame && !player.alive) ||
    (viewerIsWolf && player.role === Role.WEREWOLF);

  const players = [...room.players.values()].map((player) => ({
    id: player.id,
    name: player.name,
    avatarUrl: player.avatarUrl,
    isHost: player.id === room.hostId,
    isBot: player.isBot,
    ready: player.ready,
    connected: player.connected,
    alive: player.alive,
    role: roleVisible(player) ? player.role : null,
  }));

  const action = room.availableAction(viewerId);
  const myVote = room.phase === Phase.NIGHT_WOLVES
    ? room.night.wolfVotes.get(viewerId) ?? null
    : room.phase === Phase.DAY_VOTE ? room.vote.votes.get(viewerId) ?? null : null;

  return {
    roomCode: room.code,
    gameId: room.gameId,
    status: room.status,
    phase: room.phase,
    day: room.day,
    narration: room.narration,
    remainingMs: room.phaseEndsAt ? Math.max(0, room.phaseEndsAt - room.now()) : null,
    phaseDurationMs: room.phaseDurationMs,
    hostId: room.hostId,
    minPlayers: room.minPlayers,
    settings: room.settings,
    you: viewer
      ? { id: viewer.id, role: viewer.role, alive: viewer.alive, isHost: viewer.id === room.hostId }
      : null,
    players,
    action: action ? { kind: action.kind, targets: action.targets } : null,
    myVote,
    wolfVotes: viewerIsWolf && room.phase === Phase.NIGHT_WOLVES ? votesList(room.night.wolfVotes) : [],
    dayVotes: room.phase === Phase.DAY_VOTE ? votesList(room.vote.votes) : [],
    voteCandidates: room.phase === Phase.DAY_VOTE ? room.vote.candidates : null,
    seerResults: viewer?.role === Role.SEER || ended ? room.seerResults : [],
    witch: viewer?.role === Role.WITCH
      ? {
          victimId: room.phase === Phase.NIGHT_WITCH ? room.night.victimId : null,
          hasLifePotion: room.potions.life,
          hasDeathPotion: room.potions.death,
        }
      : null,
    hunterId: room.phase === Phase.HUNTER ? room.pendingHunters[0] ?? null : null,
    deaths: room.events.filter((e) => e.type === 'DEATH').map(({ type, ...death }) => death),
    votes: room.events.filter((e) => e.type === 'VOTE').map(({ type, ...vote }) => vote),
    winner: room.winner,
    chat: room.chat.filter((m) => m.day === room.day).map(({ day, ...message }) => message),
    chatOpen: room.canChat(viewerId),
  };
}

const votesList = (votes) => [...votes.entries()].map(([voterId, targetId]) => ({ voterId, targetId }));
