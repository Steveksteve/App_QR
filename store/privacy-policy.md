# Politique de confidentialité — QR Safe Pro

*Dernière mise à jour : 2 décembre 2026*

QR Safe Pro vérifie si un lien contenu dans un QR code ou une puce NFC présente des signes d'arnaque. L'application est conçue pour collecter le moins de données possible.

## Données traitées

| Donnée | Utilisation | Où elle va |
|---|---|---|
| Images de la caméra | Lire le QR code, en temps réel, sur le téléphone (ML Kit). | Nulle part : aucune image n'est enregistrée ni envoyée. |
| Contenu du QR code / de la puce NFC / adresse saisie | Analyse du lien et historique. | Stocké uniquement sur le téléphone (base locale). |
| Adresse du lien et des redirections | Vérification dans les listes de sites dangereux. | Envoyée à **Google Safe Browsing** (Google LLC). |
| Nom de domaine du lien | Connaître la date de création du domaine. | Envoyé au service public **RDAP** (rdap.org puis le registre du domaine). |
| Requête vers le site du lien | Suivre ses redirections, sans afficher ni télécharger la page. | Le site lui-même voit une requête venant de votre connexion. |
| Réglage des alertes | Activer la revérification hebdomadaire. | Stocké sur le téléphone. |

L'application **ne collecte pas** : nom, e-mail, compte, contacts, localisation, identifiant publicitaire. Elle ne contient **ni publicité, ni outil de mesure d'audience, ni pisteur**.

## Permissions

- **Caméra** : lire les QR codes. Demandée seulement quand vous appuyez sur « Autoriser la caméra ». Facultative : la saisie manuelle et le NFC restent disponibles.
- **NFC** : lire les puces NFC quand l'app est ouverte.
- **Internet / état du réseau** : vérifications en ligne ; l'app sait si elle doit passer en mode hors ligne.
- **Notifications** (Android 13+) : alertes hebdomadaires, seulement si vous les activez.

## Conservation et suppression

L'historique reste sur votre téléphone jusqu'à ce que vous le supprimiez (un scan ou tout l'historique, depuis l'app) ou que vous désinstalliez l'application. La sauvegarde automatique Android est désactivée pour cette app.

## Services tiers

- Google Safe Browsing : https://policies.google.com/privacy
- RDAP : protocole public des registres de noms de domaine (https://about.rdap.org)

## Contact

Pour toute question : katiasakri15@gmail.com.

---

# Privacy policy — QR Safe Pro (English summary)

QR Safe Pro keeps your scan history on your phone only. Camera images are processed on the device and never stored or sent. To check a link, its address (and redirect chain) is sent to Google Safe Browsing, its domain name to the public RDAP service, and the app contacts the site to follow redirects without displaying the page. No account, no ads, no analytics, no tracking. Delete one scan or your whole history at any time from the app.
