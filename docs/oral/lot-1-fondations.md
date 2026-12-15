# Lot 1 : fondations, données locales et accueil

Branches `feature/socle-domaine` (Thomas), `feature/donnees-locales` (Maxence) et `feature/design-accueil` (Jérémy), 26 commits, 28 tests unitaires.

## En une minute

Ce lot pose la base de l'app : les modèles et les règles de saisie (`domain`), ce qui est enregistré sur le
téléphone (Room), le thème et les composants partagés, puis le premier écran. L'architecture est en MVVM :
l'écran affiche un état, le ViewModel le calcule, les cas d'usage portent les actions et les repositories
cachent l'origine des données. Les autres lots s'appuient dessus.

## Les fichiers à savoir ouvrir

| Fichier | Pourquoi |
|---|---|
| [`domain/CompositionSuggester.kt`](../../app/src/main/java/fr/lynx/loupgarou/domain/CompositionSuggester.kt) | Répartition des rôles proposée selon le nombre de joueurs |
| [`domain/usecase/ProfilUseCases.kt`](../../app/src/main/java/fr/lynx/loupgarou/domain/usecase/ProfilUseCases.kt) | Forme d'un cas d'usage (`operator fun invoke`) |
| [`data/local/ProfilEntity.kt`](../../app/src/main/java/fr/lynx/loupgarou/data/local/ProfilEntity.kt) | Table `profil` et conversion vers le domaine |
| [`data/repository/LocalProfilRepository.kt`](../../app/src/main/java/fr/lynx/loupgarou/data/repository/LocalProfilRepository.kt) | Implémentation d'une interface de repository |
| [`ui/accueil/AccueilViewModel.kt`](../../app/src/main/java/fr/lynx/loupgarou/ui/accueil/AccueilViewModel.kt) | ViewModel complet et court : le meilleur exemple à montrer |
| [`ui/components/PhaseTimer.kt`](../../app/src/main/java/fr/lynx/loupgarou/ui/components/PhaseTimer.kt) | Composant qui gère son propre état |

## Le trajet à raconter : appuyer sur « Jouer »

1. `AccueilScreen` appelle `onPlay`. Il ne contient aucune logique.
2. `AccueilViewModel.play()` prend le pseudo et l'avatar choisis, puis appelle `SaveProfilUseCase`.
3. Le cas d'usage valide le pseudo (3 à 16 caractères). S'il est mauvais, il renvoie l'erreur et n'écrit rien.
4. S'il est bon, `LocalProfilRepository` l'enregistre avec `ProfilDao.upsert`.
5. Le ViewModel envoie l'événement `OpenRooms`, et `AccueilRoute` change d'écran.

## Les notions à maîtriser

- **StateFlow et Channel** : l'état (`StateFlow`) garde toujours sa dernière valeur et l'écran la relit après une
  rotation. Un événement comme « ouvrir l'écran suivant » passe par un `Channel`, pour ne pas être rejoué.
- **State hoisting** : `AccueilScreen` reçoit son état et des fonctions en paramètres. On peut donc l'afficher
  dans une `@Preview` sans ViewModel. `AccueilRoute` fait le lien entre les deux.
- **Room** : deux tables. `profil` n'a qu'une ligne (`id = 0`) et garde aussi la session de la room en cours.
  `partie` a pour clé `gameId`, avec `OnConflictStrategy.IGNORE` : une partie ne peut pas être enregistrée deux fois.
- **Entity et modèle du domaine** : ce sont deux classes séparées, pour que le reste de l'app ne dépende pas de Room.
- **Recomposition** : `PhaseTimer` garde son temps restant dans son propre état, donc seul le minuteur est redessiné.
  `PlayerGrid` utilise l'id du joueur comme clé stable.

## Questions probables

**Pourquoi des interfaces pour les repositories ?**
Le domaine dépend du contrat, pas de Room ni de Retrofit. En test, on passe un faux repository.

**La répartition des rôles est calculée dans l'app. On peut tricher ?**
Non, c'est une suggestion. Le serveur adapte la composition au nombre réel de joueurs et distribue les rôles.

**Quelle est la règle de répartition ?**
Un loup pour 4 joueurs (au moins 1), la voyante toujours, la sorcière à partir de 7, le chasseur à partir de 9.
Le reste est villageois. À 8 joueurs : 2 loups, voyante, sorcière, 4 villageois.

**Que se passe-t-il sans réseau à l'accueil ?**
Le pseudo vient de Room. Les avatars nouveaux n'ont pas d'URL, et `PlayerAvatar` affiche une pastille avec l'initiale.

**Pourquoi `Clock` est-elle une interface ?**
Pour donner une heure fixe dans les tests. En production, elle lit `SystemClock.elapsedRealtime()`, qui ne change pas
si l'utilisateur modifie l'heure du téléphone.

**Que compte la couverture de 92,6 % ?**
Les lignes de logique. Les composables, le thème, la navigation, Hilt et le code généré sont exclus dans
`app/build.gradle.kts`. Il vaut mieux le dire soi-même.

## Limites à connaître

- Le jeton de session est enregistré en clair dans Room. Il ne sert qu'à reprendre sa place dans une room.
- La base est en version 1 : changer une table demandera une migration.
- Le lien des règles (`RULES_URL`) n'a pas été vérifié.

## Pour vérifier qu'on a compris

1. Changer le seuil de la sorcière de 7 à 8 joueurs et lancer les tests : aucun n'échoue. Expliquer pourquoi, puis
   ajouter le test à 7 joueurs qui manque.
2. Expliquer pourquoi `saveProfil` relit la ligne actuelle avant d'écrire.
3. Ajouter une colonne à `partie` et lister tout ce qu'il faut modifier.
