# Instructions pour l'agent IA — QR Safe Pro

Ce fichier est lu par l'agent (Claude, Copilot, Gemini…) avant chaque tâche. Il évolue
avec le projet : son historique Git montre comment l'encadrement de l'outil a été ajusté.

## Le projet

App Android qui vérifie un QR code ou une puce NFC **avant** d'ouvrir le lien : elle suit les
redirections, applique des règles locales, interroge Google Safe Browsing et RDAP, puis donne
un score sur 100 et un verdict expliqué (sûr / suspect / dangereux). Historique Room, alertes
hebdomadaires par WorkManager.

## Architecture (à respecter strictement)

```
ui/            Composables + ViewModels (un dossier par écran : scan, result, history, settings)
  navigation/  Routes et NavHost — seul endroit qui connaît les routes
  components/  Composants partagés (verdict, constats)
  theme/       Couleurs et thème
domain/        Kotlin pur, AUCUN import android.* : modèles, règles d'analyse, score
data/
  local/       Room (entité, DAO, base)
  remote/      OkHttp : LinkInspector, SafeBrowsingClient, RdapClient, NetworkMonitor
  repository/  AnalysisEngine (orchestration) + ScanRepository (seul point d'accès de l'UI)
  prefs/       Réglages (SharedPreferences)
work/          Worker de revérification + notifications
nfc/           Lecture des puces NFC
AppContainer   Injection de dépendances manuelle (pas de Hilt)
```

- Un ViewModel ne parle **qu'au repository**, jamais à Room ni à OkHttp.
- Un Composable ne reçoit que de l'état et des callbacks ; pas de logique métier dedans.
- L'état d'écran est exposé en `StateFlow` et collecté avec `collectAsStateWithLifecycle()`.
- Ce qui doit survivre à la rotation ou à la mort du process passe par `SavedStateHandle`.

## Bibliothèques autorisées

Celles de `gradle/libs.versions.toml` uniquement : Compose + Material 3, Navigation Compose,
Room (KSP), CameraX, ML Kit Barcode Scanning, WorkManager, OkHttp, `org.json` (inclus dans Android).
**Ne pas ajouter** de bibliothèque (Retrofit, Hilt, Gson…) sans le demander d'abord.

## Règles

1. **Aucune clé d'API dans le code ni dans un prompt.** La clé Safe Browsing est lue depuis
   `local.properties` (`SAFE_BROWSING_API_KEY=...`), exclu par `.gitignore`, et exposée via `BuildConfig`.
2. L'app doit fonctionner **sans clé et sans réseau** : chaque vérification en ligne a un repli
   et l'analyse locale donne toujours un verdict.
3. Ne jamais ouvrir un lien automatiquement. Ne jamais charger ni afficher la page analysée
   (requêtes HEAD/GET sans lire le contenu, redirections suivies à la main).
4. Toute nouvelle règle de détection va dans `domain/analysis/UrlAnalyzer.kt`, avec :
   un `FindingType` (poids + gravité), un texte dans `values/strings.xml` **et** `values-fr/strings.xml`,
   et **au moins un test** positif + un test de non-faux-positif dans `UrlAnalyzerTest`.
5. Tous les textes visibles passent par les ressources (FR + EN). Pas de texte en dur dans l'UI.
6. Permissions demandées au moment de l'action (caméra au premier scan, notifications à l'activation
   des alertes), avec un écran clair en cas de refus. Pas de nouvelle permission sans le demander.
7. Pas de code mort, pas de code dupliqué, commentaires en français qui expliquent le *pourquoi*.
8. Après une modification : `./gradlew testDebugUnitTest` doit passer.

## Pièges déjà rencontrés (à ne pas refaire)

- En Kotlin, `and` a une priorité **plus faible** que `==` : écrire `(x and 0x80) == 0`.
- Le chiffre `1` imite aussi bien `l` (paypa1) que `i` (amel1) : tester les deux variantes.
- Les marques qui sont des mots courants (orange, apple…) : seulement en mot entier (`distinctive = false`).
- Pour les noms de 6-7 lettres, une faute de frappe n'est retenue que si la première lettre est la même
  ("finance" n'imite pas "binance").
