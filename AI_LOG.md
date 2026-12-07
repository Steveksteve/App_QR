# Journal de développement IA — QR Safe Pro

Chaque entrée : date et objectif, outil et modèle, prompts clés, ce qui a été accepté / modifié /
rejeté, erreurs de l'outil et comment elles ont été détectées. Le bilan réflexif est à la fin.

> Les sections marquées **[À compléter]** sont à remplir après les tests sur appareil.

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
Le reste a été compilé dans Android Studio.

**[À compléter]** Erreurs de compilation trouvées dans Android Studio et corrections :
- …

### Tests sur appareil **[À compléter]**

- Appareil / émulateur utilisé : …
- Scénarios vérifiés : QR sûr, lien raccourci, lien dangereux (page de test Safe Browsing), mode avion,
  refus de la caméra (une fois, puis définitivement), rotation pendant l'analyse, puce NFC, alertes.
- Testée par d'autres personnes : …

---

## Bilan réflexif

> Brouillon à relire et à reformuler avec mes propres mots avant la remise.

**Où l'IA m'a fait gagner le plus de temps.** Sur tout le code « de structure » : configuration
Gradle, Room, navigation, intégration CameraX + ML Kit, les deux langues de l'interface. Ce sont des
parties longues à écrire mais bien documentées, que l'outil produit vite. Elle m'a aussi aidée à
trouver et cadrer l'idée au départ.

**Où elle m'a induite en erreur.** Sur la logique propre à mon app, celle qu'aucune doc ne donne :
les règles de détection. L'IA a écrit du code qui semblait correct mais qui ratait un cas évident
(`amel1`) et qui aurait signalé des sites légitimes (« finance »). Sans les tests unitaires, ces
erreurs seraient passées inaperçues, parce que le code « avait l'air juste ». Elle a aussi produit
des erreurs de compilation simples (priorité des opérateurs, type nullable) qu'il fallait relire.

**Ce que je ferais différemment.** Commencer le code beaucoup plus tôt et par petites étapes, avec un
commit et une entrée de journal à chaque séance, au lieu de tout faire à la fin. Écrire les tests des
règles **avant** de demander le code à l'IA, et donner à l'agent le fichier `AGENTS.md` dès le premier
jour pour ne pas réexpliquer l'architecture à chaque demande.
