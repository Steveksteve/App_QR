# Journal de développement IA — QR Safe Pro

Chaque entrée : date et objectif, outil et modèle, prompts clés, ce qui a été accepté / modifié /
rejeté, erreurs de l'outil et comment elles ont été détectées. Le bilan réflexif est à la fin.

---

## Entrée 1 — 12 octobre 2026 · Choix du sujet et pitch

- **Objectif** : trouver une idée d'app originale et utile, puis rédiger le pitch (1-2 pages, mockups).
- **Outil** : Claude (claude.ai).
- **Prompts clés** : « propose des idées d'app Android originales et utiles » → « plus original » →
  « j'adore QR Safe, propose autre chose de la sorte » → « même délire mais mieux et plus impressionnant ».
- **Accepté** : l'idée « QR Safe Pro » (QR + NFC, suivi des redirections, âge du domaine, détection
  des faux domaines). Choisie parce qu'elle répond à un vrai problème actuel (quishing) et qu'elle est
  liée à la cybersécurité, mon domaine visé.
- **Rejeté** : les idées trop risquées pour le cours (détecteur de caméras cachées : détection des
  reflets difficile à fiabiliser ; détecteur de traqueurs Bluetooth : demande une localisation en
  arrière-plan, interdite par la consigne).
- **Modifié** : la première version du pitch « sonnait trop IA » (trop de gras, phrases trop lisses).
  Je l'ai fait réécrire à la première personne, plus simple et plus court.

---

## Entrée 2 — 2 décembre 2026 · Implémentation complète de l'app

- **Objectif** : coder l'app entière à partir du pitch et de la consigne (architecture, Room,
  permissions, lifecycle, hardware + API + notifications), puis les livrables du repo.
- **Outil** : Claude (claude.ai, environnement de code dans le cloud), modèle configuré `claude-opus-5-5`.
- **Prompt clé** : « maintenant faut faire l'appli en suivant les instructions » + la consigne PDF
  et le pitch fournis en contexte.

### Décisions d'architecture (et pourquoi)

| Décision | Raison |
|---|---|
| Injection manuelle (`AppContainer`) au lieu de Hilt, prévu dans le pitch | 5 dépendances seulement ; Hilt ajoute kapt/KSP et de la « magie » difficile à expliquer à l'oral. |
| OkHttp + `org.json` au lieu de Retrofit | 2 appels API seulement (Safe Browsing, RDAP) ; moins de bibliothèques et de plugins à configurer. |
| `domain/` en Kotlin pur, sans `android.*` | Toutes les règles de détection sont testables sur JVM, sans émulateur. |
| Redirections suivies **à la main** (`followRedirects(false)`) + requêtes HEAD | Voir chaque étape de la chaîne sans télécharger ni afficher la page. |
| Le chiffrement (http/https) est jugé sur la **destination finale** | `http://site.fr` qui redirige vers `https://site.fr` est normal : éviter un faux positif. |
| Permission caméra demandée sur un bouton, pas au lancement | Consigne « au bon moment » : l'utilisateur sait pourquoi on la demande. |
| Saisie manuelle toujours disponible | L'app reste utile si la caméra est refusée ou absente. |

### Erreurs introduites par l'IA, détectées et corrigées

1. **Le chiffre « 1 » n'imitait que « l »** — `amel1-remboursement.xyz` n'était pas reconnu comme
   imitation de « ameli ». *Détecté par* le test `disguisedTokenWithDigit_isLookalike` qui échouait.
   *Corrigé* : `lookalikeVariants()` essaie les deux lectures (1→l et 1→i).
2. **Score trop bas pour une imitation évidente** — imitation de marque (40) + extension `.xyz` (15)
   = 55, donc seulement « suspect ». *Détecté par* le même test (attendu : dangereux). *Corrigé* : poids
   de `LOOKALIKE_DOMAIN` passé à 45 (seuil « dangereux » = 60).
3. **Faux positif probable « finance » → « binance »** — la distance de Levenshtein vaut 1.
   *Détecté en relisant* la règle. *Corrigé* : pour les noms de 6-7 lettres, la première lettre doit
   être identique ; test `unrelatedCommonWords_areNotFlaggedAsBrands` ajouté (avec « apply » et « orange »).
4. **Priorité des opérateurs** dans le décodage NFC : `status and 0x80 == 0` est lu par Kotlin comme
   `status and (0x80 == 0)` → erreur de compilation. *Détecté en relecture*, corrigé avec des parenthèses.
5. **Ajout d'un `Finding?` dans une `MutableList<Finding>`** (résultat RDAP qui peut être nul) →
   erreur de type. *Détecté en relecture*, corrigé avec `?.let { findings += it }`.
6. **Premier essai d'algorithme pour les marques** : la vérification « domaine officiel » se faisait
   marque par marque, donc un site officiel d'une marque pouvait être signalé comme imitation d'une
   marque testée avant. *Corrigé* : on vérifie d'abord si le domaine est officiel pour **n'importe
   quelle** marque.

### Limite de l'outil

L'environnement de l'IA n'avait pas accès au SDK Android (téléchargements Google bloqués) : seule la
partie Kotlin pur (`domain/`, `FindingsCodec`) a pu être compilée et testée par l'IA (23 tests OK).
Le reste a été compilé sur mon Mac, en ligne de commande (`./gradlew`).

---

## Entrée 3 — 2 au 8 décembre 2026 · Build, relecture, commits et tests

- **Objectif** : compiler l'app sur ma machine, relire le code partie par partie, le commiter au fil
  de la semaine, la tester sur émulateur et préparer les livrables (captures, store, support PDF).
- **Outil** : Claude (claude.ai) pour m'aider à diagnostiquer les erreurs et me donner les commandes.
- **Méthode** : j'ai repris le code dans un repo Git neuf et je l'ai commité moi-même, une partie par
  commit (24 parties), après relecture de chaque partie.

### Erreurs rencontrées et corrections

- **Build impossible, erreur « 25.0.3 »** : la commande fournie par l'IA utilisait le Java fourni
  avec Android Studio (version 25), trop récent pour Gradle 8.11. *Détecté* au premier
  `./gradlew assembleDebug`. *Corrigé* en passant au JDK 21
  (`JAVA_HOME=$(/usr/libexec/java_home -v 21)`). Ensuite, le build et les tests sont passés du premier coup.
- **Dossier `.kotlin/` absent du `.gitignore`** : ce cache créé par Kotlin 2.0 apparaissait dans
  `git status`. *Repéré par moi*, ajouté au `.gitignore` dans un commit à part.
- **Pas d'émulateur ni d'outils SDK en ligne de commande** : les commandes de l'IA supposaient qu'ils
  existaient. Installés à la main (`sdkmanager`, `avdmanager`) pour créer un Pixel 8 sous Android 15.
- **Fausse clé Safe Browsing** : en gardant la valeur d'exemple `ta_cle_ici` dans `local.properties`,
  l'app affichait « Safe Browsing : activé » alors que Google refusait la clé, et chaque analyse
  indiquait « vérification indisponible ». *Repéré en testant l'écran Réglages*, corrigé en retirant la
  ligne : l'app affiche maintenant honnêtement « non configuré ».

### Tests sur émulateur (Pixel 8, Android 15 / API 35)

| Test | Résultat |
|---|---|
| Permission caméra : écran explicatif, puis demande au clic | OK, aperçu caméra affiché après autorisation |
| `https://amel1-remboursement.xyz/carte` | Dangereux (70) : imitation d'« ameli », extension .xyz, site inexistant |
| `https://impots.gouv.fr` | Sûr (5), 2 redirections suivies jusqu'à `/accueil` |
| `http://192.168.1.10/paiement` | Suspect (55) : adresse IP, connexion non chiffrée |
| Historique et filtres par verdict | OK |
| Interface en anglais puis en français | OK, tous les textes traduits |
| NFC | L'émulateur n'en a pas : l'app l'indique sans planter |

**Problème restant** : la vérification de l'âge du domaine (RDAP) renvoie « indisponible pour le
moment », même pour `impots.gouv.fr`. L'app continue sans cette information, ce qui est le repli
prévu, mais la cause reste à trouver.

**Non testé faute de temps** : refus définitif de la caméra, rotation pendant l'analyse, mode avion,
alertes hebdomadaires, vraie puce NFC, tests par d'autres personnes.

### Support du projet

Le support (3 diapositives qui répondent aux 5 questions du professeur) a été généré avec Claude à
partir du projet, puis exporté en PDF dans `slides/`.

---

## Bilan réflexif

**Où l'IA m'a fait gagner le plus de temps.** Sur tout le code « de structure » : configuration
Gradle, Room, navigation, intégration CameraX + ML Kit, les deux langues de l'interface. Ce sont des
parties longues à écrire mais bien documentées, que l'outil produit vite. Elle m'a aussi aidée à
trouver et cadrer l'idée au départ.

**Où elle m'a induite en erreur.** Sur la logique propre à mon app, celle qu'aucune doc ne donne :
les règles de détection. L'IA a écrit du code qui semblait correct mais qui ratait un cas évident
(`amel1`) et qui aurait signalé des sites légitimes (« finance »). Sans les tests unitaires, ces
erreurs seraient passées inaperçues, parce que le code « avait l'air juste ». Elle a aussi produit
des erreurs de compilation simples (priorité des opérateurs, type nullable) qu'il fallait relire.
Enfin, ses commandes supposaient un environnement qui n'était pas le mien (Java 25, pas d'émulateur,
pas d'outils SDK) : j'ai dû lire les messages d'erreur moi-même pour comprendre ce qui bloquait.

**Ce que je ferais différemment.** Commencer le code beaucoup plus tôt et par petites étapes, avec un
commit et une entrée de journal à chaque séance, au lieu de tout faire à la fin. Écrire les tests des
règles **avant** de demander le code à l'IA, et donner à l'agent le fichier `AGENTS.md` dès le premier
jour pour ne pas réexpliquer l'architecture à chaque demande. Et installer puis tester l'environnement
(JDK, SDK, émulateur) dès le début : c'est là que j'ai perdu le plus de temps, pas sur le code.
