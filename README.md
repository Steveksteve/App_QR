# QR Safe Pro

**Scannez, comprenez, puis cliquez.**

QR Safe Pro vérifie un QR code ou une puce NFC *avant* que vous ouvriez le lien. L'app suit le
lien jusqu'à sa vraie destination, cherche les signes d'arnaque (faux domaines, lettres
déguisées, liens raccourcis, sites tout juste créés…) et donne un score de risque sur 100 avec
un verdict expliqué. Le lien ne s'ouvre que si vous le décidez.

Projet final du cours de développement Android (Kotlin + Jetpack Compose), 2026.

## Le problème

Les arnaques par QR code (*quishing*) se multiplient : faux QR collés sur les parcmètres et les
bornes de recharge, faux avis de colis, fausses pages de paiement. L'appareil photo du téléphone
ouvre le lien sans rien vérifier, et un domaine comme `paypa1.com` ou `amel1-remboursement.xyz`
est très difficile à repérer à l'œil nu.

## Fonctionnalités

| # | Fonctionnalité | Détails |
|---|---|---|
| 1 | **Scan QR et NFC** | Caméra (CameraX + ML Kit, sur l'appareil) ou puce NFC (NDEF). Saisie manuelle si la caméra est refusée. Rien ne s'ouvre automatiquement. |
| 2 | **Analyse hors ligne** | 11 règles locales : http, adresse IP, « @ » trompeur, raccourcisseur, imitation de marque (distance de Levenshtein + lettres déguisées), marque dans un faux domaine, mélange d'alphabets, punycode, extension à risque, hébergeur gratuit, sous-domaines en cascade. ~60 marques surveillées. |
| 3 | **Analyse en ligne** | Suivi de 10 redirections max sans charger la page, Google Safe Browsing, âge du domaine via RDAP (< 30 jours = signalé). Repli automatique sur l'analyse locale si le réseau coupe. |
| 4 | **Verdict expliqué** | Score 0-100, verdict sûr / suspect / dangereux, chaque raison en une phrase. Ouvrir, copier, partager, revérifier. Confirmation obligatoire pour ouvrir un lien dangereux. |
| 5 | **Historique et alertes** | Historique Room filtrable par verdict. Revérification hebdomadaire (WorkManager) et notification si un lien devient dangereux. |

Bonus : application bilingue **français / anglais**, thème clair et sombre, tests unitaires.

## Captures d'écran

Les captures sont dans [`store/screenshots/`](store/screenshots/).

| Scan | Verdict | Historique | Réglages |
|---|---|---|---|
| ![Scan](store/screenshots/1-scan.png) | ![Verdict](store/screenshots/2-verdict-A.png) | ![Historique](store/screenshots/3-historique.png) | ![Réglages](store/screenshots/4-reglages.png) |

| Autre verdict | Autre verdict |
|---|---|
| ![Verdict](store/screenshots/2-verdict-B.png) | ![Verdict](store/screenshots/2-verdict-C.png) |

## Architecture

Architecture en couches (UI → ViewModel → Repository → sources de données), injection de
dépendances manuelle via `AppContainer`.

```mermaid
flowchart LR
    subgraph UI["UI (Compose)"]
        S[ScanScreen] --> SV[ScanViewModel]
        R[ResultScreen] --> RV[ResultViewModel]
        H[HistoryScreen] --> HV[HistoryViewModel]
        ST[SettingsScreen] --> STV[SettingsViewModel]
    end
    RV --> REPO[ScanRepository]
    HV --> REPO
    STV --> PREFS[SettingsStore]
    STV --> SCHED[RecheckScheduler]
    REPO --> DB[(Room)]
    REPO --> ENG[AnalysisEngine]
    ENG --> UA[UrlAnalyzer<br/>Kotlin pur]
    ENG --> LI[LinkInspector]
    ENG --> SB[SafeBrowsingClient]
    ENG --> RD[RdapClient]
    W[RecheckWorker] --> REPO
    NFC[MainActivity NFC] --> NAV[AppNavHost]
```

```
app/src/main/java/com/qrsafepro/app/
├── domain/        Kotlin pur (testable sur JVM) : modèles, UrlAnalyzer, Scoring, listes de référence
├── data/
│   ├── local/     Room : ScanEntity, ScanDao, AppDatabase
│   ├── remote/    OkHttp : LinkInspector, SafeBrowsingClient, RdapClient, NetworkMonitor
│   ├── repository AnalysisEngine (orchestration) + ScanRepository (point d'accès unique)
│   └── prefs/     SettingsStore
├── ui/            un dossier par écran (Screen + ViewModel), navigation, composants, thème
├── work/          RecheckWorker, RecheckScheduler, AlertNotifier
├── nfc/           NfcEvents (lecture NDEF)
├── AppContainer.kt, QrSafeApp.kt, MainActivity.kt
```

Points clés :
- **Lifecycle** : état dans les ViewModels (`StateFlow`), id du scan analysé gardé dans
  `SavedStateHandle` → une rotation ne relance pas l'analyse ; la caméra est liée au lifecycle.
- **Permissions** : caméra demandée au premier appui sur « Autoriser la caméra », avec écran
  explicatif et lien vers les réglages après un refus définitif ; notifications (Android 13+)
  demandées à l'activation des alertes.
- **Hors ligne** : l'analyse locale donne toujours un verdict ; les vérifications en ligne
  indisponibles sont signalées dans la liste des raisons.

## Installation et compilation

Prérequis : Android Studio (Ladybug ou plus récent), JDK 17+, un appareil ou émulateur Android 8.0+ (API 26).

```bash
git clone <url-du-repo>
cd QRSafePro
```

1. Ouvrir le dossier dans Android Studio et laisser Gradle synchroniser.
2. *(Optionnel mais recommandé)* Ajouter une clé Google Safe Browsing dans `local.properties`
   (ce fichier n'est jamais commité) :
   ```properties
   SAFE_BROWSING_API_KEY=votre_cle
   ```
   Clé gratuite : Google Cloud Console → activer « Safe Browsing API » → Identifiants → Créer une clé API.
   Sans clé, l'app fonctionne et indique que cette vérification n'est pas configurée.
3. Lancer l'app (▶) sur un appareil ou un émulateur.

Ligne de commande :

```bash
./gradlew assembleDebug          # APK de debug
./gradlew testDebugUnitTest      # tests unitaires
```

## Tests

`app/src/test/` : tests JVM des règles de détection (sites officiels non signalés, imitations,
alphabets mélangés, IP, « @ », raccourcisseurs…), du score, de la sérialisation Room et du
ViewModel de scan (anti-doublon, validation de la saisie).

URL de démo utiles (aucune n'est ouverte par l'app) :
- `https://www.impots.gouv.fr` → sûr
- `https://bit.ly/...` → redirections affichées
- `https://amel1-remboursement.xyz/carte` → dangereux (imitation d'ameli + extension à risque)
- `http://192.168.1.10/paiement` → suspect (IP + http)
- `https://testsafebrowsing.appspot.com/s/phishing.html` → dangereux via Safe Browsing (page de test officielle de Google)

## Développement assisté par IA

- Instructions de l'agent : [`AGENTS.md`](AGENTS.md)
- Journal et bilan réflexif : [`AI_LOG.md`](AI_LOG.md)

## Store listing et confidentialité

Dossier [`store/`](store/) : titre, descriptions FR/EN, icône 512×512, screenshots, politique de confidentialité.

## Limites connues

- La liste des suffixes de domaine est volontairement courte (pas la Public Suffix List complète).
- Les redirections faites en JavaScript ou par balise `meta refresh` ne sont pas suivies.
- L'API Safe Browsing Lookup v4 est réservée à un usage non commercial ; une publication commerciale
  passerait par Google Web Risk.
