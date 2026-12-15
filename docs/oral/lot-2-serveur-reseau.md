# Lot 2 : serveur de jeu et réseau

Branches `feature/serveur-api` (Maxence, 1 commit) et `feature/reseau` (Maxence, 8 commits), 27 tests côté app et 12 côté serveur.

## En une minute

Le serveur Node.js est le maître du jeu : il distribue les rôles, enchaîne les phases, compte les votes et annonce
le vainqueur. L'app envoie des intentions (« je vote contre X ») et affiche l'état reçu. Le REST sert aux rooms,
le WebSocket au temps réel. Chaque joueur reçoit un état filtré selon son rôle : l'app ne peut pas révéler une
information qu'elle n'a jamais reçue.

## Les fichiers à savoir ouvrir

| Fichier | Pourquoi |
|---|---|
| [`server/src/room.js`](../../server/src/room.js) | Moteur du jeu : phases, votes, morts, victoire |
| [`server/src/view.js`](../../server/src/view.js) | Filtre de ce que chaque joueur a le droit de voir |
| [`server/src/app.js`](../../server/src/app.js) | Routes REST, WebSocket, validation des entrées |
| [`data/repository/RemoteGameRepository.kt`](../../app/src/main/java/fr/lynx/loupgarou/data/repository/RemoteGameRepository.kt) | Session, état reçu, reconnexion |
| [`data/network/OkHttpGameSocket.kt`](../../app/src/main/java/fr/lynx/loupgarou/data/network/OkHttpGameSocket.kt) | WebSocket transformé en `Flow` |
| [`data/network/dto/GameStateDto.kt`](../../app/src/main/java/fr/lynx/loupgarou/data/network/dto/GameStateDto.kt) | JSON vers modèle du domaine |
| [`di/`](../../app/src/main/java/fr/lynx/loupgarou/di) | Modules Hilt |

## Le trajet à raconter : un vote de jour

1. `SendActionUseCase` appelle `RemoteGameRepository.send(DayVote(id))`.
2. `toMessage()` produit `{"type":"DAY_VOTE","targetId":"…"}`, envoyé sur le WebSocket.
3. Le serveur appelle `handleAction`, puis `availableAction` : bonne phase ? joueur vivant ? cible autorisée ?
   Sinon, il répond `ERROR`.
4. Le vote est enregistré. Si tous les vivants ont voté, la phase se termine sans attendre le minuteur.
5. Le serveur envoie à chacun son propre état, calculé par `viewFor(room, playerId)`.
6. L'app convertit le JSON avec `toDomainOrNull()` et met à jour son `StateFlow`. Les écrans suivent.

## Les notions à maîtriser

- **REST ou WebSocket** : le REST convient à une demande avec une réponse (créer, rejoindre). Le WebSocket laisse
  le serveur envoyer un changement sans qu'on le demande.
- **Machine à états** : `_enterPhase` fixe la phase, sa durée et son minuteur. `_onPhaseTimeout` dit quoi faire
  quand le temps est écoulé. Une partie ne reste donc jamais bloquée.
- **Reconnexion** : après une coupure, l'app réessaie au bout de 1, 2, 4, 8 puis 10 secondes. Si l'app a été fermée,
  l'écran des rooms relit la session dans Room et la fait vérifier par `GET /session`.
- **Temps restant** : le serveur envoie une durée, pas une heure. L'app l'ajoute à son horloge locale, donc un
  téléphone mal réglé affiche quand même le bon minuteur.
- **DTO nullables** : Gson peut mettre `null` dans un champ Kotlin non nullable. On déclare tout nullable, puis
  `toDomainOrNull()` refuse un état incomplet.
- **`callbackFlow`** : il transforme les callbacks d'OkHttp en `Flow`. `awaitClose` ferme la connexion à l'annulation.
- **Hilt** : `@Binds` relie une interface à son implémentation, `@Provides` construit un objet (Retrofit, Room).
  `RemoteGameRepository` est un singleton : tous les écrans partagent la même connexion.

## Les règles appliquées par le serveur

- **Loups** : la phase s'arrête dès qu'ils sont unanimes. À la fin du temps, la cible la plus votée est choisie, par
  tirage au sort en cas d'égalité. Sans aucun vote, la victime est tirée au hasard.
- **Sorcière** : une potion de vie et une potion de mort pour toute la partie.
- **Chasseur** : il tire en mourant, sauf s'il quitte la partie.
- **Vote** : une égalité entraîne un second vote entre les ex æquo, puis personne n'est éliminé.
- **Victoire** : le village gagne s'il n'y a plus de loup, les loups gagnent dès qu'ils sont aussi nombreux que les autres.

## Questions probables

**Comment empêchez-vous la triche ?**
Les rôles cachés valent `null` dans l'état envoyé, et chaque action est revérifiée par le serveur. Lire le trafic de
son propre téléphone ne révèle donc aucun rôle caché.

**Comment un joueur est-il reconnu ?**
Par un jeton aléatoire de 24 octets reçu en entrant dans la room. Il n'y a pas de compte.

**Pourquoi Docker ?**
Pour lancer le serveur partout avec la même version de Node, en une commande.

**Comment testez-vous une partie sans attendre les minuteurs ?**
`Room` reçoit son hasard, son horloge et ses minuteurs en paramètres. Les tests les remplacent.

**Que se passe-t-il si DiceBear est en panne ?**
L'app teste un premier avatar, avec 4 secondes maximum. En cas d'échec, les avatars n'ont pas d'URL et l'initiale s'affiche.

## Limites à connaître

- Les rooms sont en mémoire : redémarrer le serveur supprime les parties en cours.
- Tout passe en `http` et `ws`, sans chiffrement, et le jeton du WebSocket est dans l'URL. En production, il faudrait
  `https` et `wss`.
- Si un rôle est mort ou absent, sa phase dure 5 secondes au lieu de la durée réglée. Cette différence peut donner un indice.
- « Rejouer » ramène toute la room au lobby, et n'importe quel joueur peut le faire.

## Pour vérifier qu'on a compris

1. Dans `view.js`, trouver la ligne qui permet aux loups de se reconnaître entre eux.
2. Couper le serveur pendant une partie et expliquer ce que fait l'app, puis ce qui se passe quand il revient.
3. Expliquer ce qui change si on remplace `pickTop` par un choix vide en cas d'égalité des loups.
