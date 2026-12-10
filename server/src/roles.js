// Rôles du MVP et règles de composition.

export const Role = Object.freeze({
  VILLAGER: 'VILLAGER',
  WEREWOLF: 'WEREWOLF',
  SEER: 'SEER',
  WITCH: 'WITCH',
  HUNTER: 'HUNTER',
});

export const Camp = Object.freeze({
  VILLAGE: 'VILLAGE',
  WOLVES: 'WOLVES',
});

export const campOf = (role) => (role === Role.WEREWOLF ? Camp.WOLVES : Camp.VILLAGE);

/**
 * Adapte la composition demandée au nombre réel de joueurs présents au lancement.
 * La composition envoyée par l'app n'est qu'une suggestion : c'est le serveur qui tranche.
 */
export function fitComposition(composition, playerCount) {
  const maxWolves = Math.max(1, Math.floor((playerCount - 1) / 2));
  const wolves = clamp(composition?.WEREWOLF ?? 1, 1, maxWolves);
  const deck = Array(wolves).fill(Role.WEREWOLF);

  for (const special of [Role.SEER, Role.WITCH, Role.HUNTER]) {
    const wanted = composition?.[special] ? 1 : 0;
    if (wanted && deck.length < playerCount) deck.push(special);
  }
  while (deck.length < playerCount) deck.push(Role.VILLAGER);
  return deck;
}

export function shuffle(array, random = Math.random) {
  const copy = [...array];
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(random() * (i + 1));
    [copy[i], copy[j]] = [copy[j], copy[i]];
  }
  return copy;
}

const clamp = (value, min, max) => Math.min(max, Math.max(min, value));
