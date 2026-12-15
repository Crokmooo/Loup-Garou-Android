# Lot 3 : écrans de partie et navigation

Branches `feature/ecrans-rooms-lobby` (Jérémy), `feature/ecrans-nuit-jour` (Thomas), `feature/ecrans-fin-historique` (Maxence) et `feature/navigation` (Jérémy), 19 commits, 31 tests unitaires. L'app complète est sur `develop` et `main`.

## En une minute

Ce lot contient tout ce que le joueur voit pendant une partie : rooms, lobby, nuit, jour, fin et historique.
Les écrans ne décident de rien. Le serveur envoie l'état, une fonction pure le transforme en état d'écran, et
Compose l'affiche. La navigation suit le même principe : quand le serveur passe de la nuit au jour, tous les
téléphones changent d'écran.

## Les fichiers à savoir ouvrir

| Fichier | Pourquoi |
|---|---|
| [`ui/nuit/NuitViewModel.kt`](../../app/src/main/java/fr/lynx/loupgarou/ui/nuit/NuitViewModel.kt) | `toNuitUiState` : un seul écran pour tous les rôles |
| [`ui/jour/JourViewModel.kt`](../../app/src/main/java/fr/lynx/loupgarou/ui/jour/JourViewModel.kt) | Annonce, débat, vote en direct, tir du chasseur |
| [`ui/rooms/RoomsViewModel.kt`](../../app/src/main/java/fr/lynx/loupgarou/ui/rooms/RoomsViewModel.kt) | Création, code, « Réessayer », reprise de session |
| [`ui/lobby/LobbyViewModel.kt`](../../app/src/main/java/fr/lynx/loupgarou/ui/lobby/LobbyViewModel.kt) | `combine` de trois sources d'état |
| [`ui/fin/FinViewModel.kt`](../../app/src/main/java/fr/lynx/loupgarou/ui/fin/FinViewModel.kt) | Résumé et enregistrement dans l'historique |
| [`navigation/LoupGarouNavHost.kt`](../../app/src/main/java/fr/lynx/loupgarou/navigation/LoupGarouNavHost.kt) | Navigation pilotée par l'état |

## Le trajet à raconter : un loup choisit sa victime

1. Le serveur envoie la phase `NIGHT_WOLVES`, avec une action `WOLF_VOTE` et la liste des cibles.
2. `GameState.screen` vaut `NUIT`, donc `LoupGarouNavHost` affiche l'écran de nuit.
3. `toNuitUiState` choisit le mode `WOLVES` et prépare la grille, le texte et le bouton.
   Un villageois n'a pas d'action : il obtient le mode `SLEEPING`.
4. Le loup touche un joueur. Ce choix reste local, dans `NightSelection`.
5. Il confirme : `confirm()` envoie `PlayerAction.WolfVote`. Le serveur renvoie l'état avec le vote compté.

## Les notions à maîtriser

- **Fonction pure** : `toNuitUiState(selection)` ne dépend que de ses paramètres. On la teste sans émulateur.
- **Deux sources d'état** : `combine(gameState, selection)` réunit l'état du serveur et le choix local du joueur.
- **`stepKey`** : la sélection est liée à une étape (`"$day-$phase"`). Quand la phase change, l'ancien choix est ignoré.
- **`WhileSubscribed(5_000)`** : le flux reste actif 5 secondes sans écran, ce qui couvre une rotation.
- **Navigation** : elle n'est automatique qu'entre lobby, nuit, jour et fin (`GAME_ROUTES`). `popUpTo(ROOMS)` évite
  d'empiler les écrans à chaque phase.
- **Thème de nuit** : `NightTheme` est toujours sombre, même si le téléphone est en thème clair.
- **Historique** : `distinctUntilChangedBy { it.gameId }` évite d'enregistrer la même partie à chaque état reçu, et la clé
  primaire de Room protège une seconde fois.

## Questions probables

**Pourquoi un seul écran de nuit et pas un par rôle ?**
La structure est la même (minuteur, narration, grille, bouton). Seul le mode change, et il vient de l'action
autorisée par le serveur.

**Que se passe-t-il si on appuie sur Retour pendant la partie ?**
`BackHandler` l'intercepte et demande confirmation. Quitter fait mourir le personnage.

**Comment le vote s'affiche-t-il en direct ?**
Chaque vote déclenche un nouvel état pour tous. `VoteList` est triée par nombre de votes, puis par nom.

**Comment la carte de rôle reste-t-elle secrète ?**
Elle ne se retourne que pendant un appui long et se referme dès qu'on relâche le doigt.

**Que fait « Réessayer » ?**
`RoomsViewModel` garde la dernière opération et la relance. Le bouton n'apparaît que pour une erreur de réseau, de
délai ou de serveur.

**Pourquoi l'app demande-t-elle l'accès au réseau local ?**
Android 17 l'exige pour joindre le serveur sur le Wi-Fi ou depuis l'émulateur. `MainActivity` le demande au lancement.

## Bug connu, à corriger avant l'oral

**La voyante ne voit pas le résultat de son sondage pendant la nuit.** Dès qu'elle choisit un joueur, le serveur passe
à la phase de la sorcière. Or `toNuitUiState` n'affiche le résultat que pendant `NIGHT_SEER` : l'écran revient donc à
« Le village dort ». Le rôle découvert n'apparaît que la nuit suivante, sous le joueur dans la grille.

Le test « voyante - sonde un joueur puis voit le resultat » passe quand même, car il simule un état que le serveur
n'envoie jamais (phase `NIGHT_SEER` avec un résultat). C'est un bon exemple à expliquer : un test ne vaut que si ses
données ressemblent à la réalité.

## Limites à connaître

- Les réglages de création ne sont pas gardés : l'écran revient à 8 joueurs.
- `GameNavigationViewModel` n'a pas de test.
- Dans le résumé de fin, un second vote après égalité compte comme un vote de plus.
- Les bots n'ont pas d'avatar, seulement leur initiale.

## Pour vérifier qu'on a compris

1. Dire quel `NightMode` obtient une sorcière morte, puis une sorcière vivante pendant le tour des loups.
2. Expliquer ce qui se passerait sans `stepKey`.
3. Suivre, du serveur à l'écran, le passage du débat au vote quand l'hôte appuie sur « Passer directement au vote ».
