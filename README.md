<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHKoth

*King of the Hill hebdomadaire : des zones à tenir dans l'arène, un planning, des récompenses, des victoires et un classement.*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale-3aa655?style=for-the-badge" alt="SkyHand Opale">

</div>

---

## Présentation

King of the Hill hebdomadaire : des zones à tenir dans l'arène, un planning, des récompenses, des victoires et un classement.

Utilisé sur : **Opale**.

## Une partie

- Une zone est un pavé de blocs entiers dans un monde. Une partie dure le nombre de secondes de la zone (`duree-max`).
- Le **capteur** est le premier joueur valide trouvé dans la zone : en ligne, vivant, en survie ou en aventure, hors vanish. Il le reste tant qu'il est dans la zone. Chaque seconde il gagne 1 point ; les autres joueurs présents ne marquent rien, il faut le sortir. Le capteur brille et un hologramme au-dessus de la zone montre son nom et le temps restant.
- À la fin du temps, ou dès qu'un joueur atteint `points-victoire`, le **meilleur score parmi les joueurs en ligne** remporte la zone. Un joueur déconnecté mieux classé est passé : la console écrit son nom et ses points. À égalité, celui qui a atteint le score le premier gagne. Aucun score : la zone est « sans vainqueur » dans le tableau, rien n'est donné. Un arrêt du serveur en pleine partie l'annule.
- Le gagnant reçoit les commandes de la console de la zone (`%player%`, lignes `TOP:n:` pour le n-ième du classement) et une victoire est écrite en base. Après le tableau, chaque participant connecté lit une seule ligne de record personnel, sur son meilleur score.
- Les annonces d'une zone vont aux joueurs de son monde (ou à tout le serveur, ou dans un rayon : `annonces.portee`).

Une **colonne de lumière** monte de chaque zone ouverte, blanche, puis rouge quand un joueur la tient (`faisceau` de `config.yml`). Elle n'existe pas dans le monde : elle est envoyée par paquets aux joueurs proches (deux paquets à la découverte, un à chaque changement de couleur). Les clients Bedrock ne la voient pas (Geyser n'affiche pas les blocs affichés).

Quand la **dernière zone ouverte se ferme**, un seul tableau (`tableau` de `messages.yml`) annonce les vainqueurs à tout le serveur. Une zone qui finit avant les autres n'annonce rien dans le chat : son gagnant reçoit tout de suite ses récompenses, et son nom paraît dans le tableau.

## Planning

`planning.yml` décrit des **paliers** : des horaires cron à cinq champs (fuseau de `config.yml`), les zones du palier et, au choix, une zone tirée au sort parmi celles qui peuvent partir ou toutes. Une zone ne part que si elle est active, complète, libre et si assez de joueurs sont connectés (`minimum-joueurs`) ; une zone sans assez de joueurs n'empêche pas les autres de partir.

Des **annonces avant le départ** (`annonces-avant`, au sommet du fichier pour tous les paliers ou dans un palier) sont envoyées à tous les joueurs connectés quelques secondes avant, seulement si une zone va vraiment partir. Au départ, une **annonce de début** pour tout le serveur (`serveur-debut` de `messages.yml`) peut être cliquable (`annonces.commande-clic`).

## Placeholders

PlaceholderAPI, préfixe `%shkoth_`. Ils lisent des instantanés en mémoire : jamais de requête, utilisables depuis SHTab ou SHTops, y compris les victoires d'un joueur hors ligne.

| Placeholder | Valeur |
|---|---|
| `actif`, `actifs`, `zones_actives` | Une partie tourne (oui/non), leur nombre, leurs noms. |
| `prochain` | « Dans 3 jours », « Demain à 20h00 », « Aujourd'hui à 20h00 », « En cours ». |
| `prochain_delai`, `prochain_date` | « 2j 3h » ; « dimanche 20:00 ». |
| `proche` | oui/non : le joueur est près de la zone en cours la plus proche (`placeholders.distance-proche`). |
| `zone`, `capteur`, `temps`, `score`, `rang` | La zone en cours la plus proche du joueur : son nom, son capteur, le temps restant, les points et le rang du joueur. |
| `partie_top_<n>_nom`, `partie_top_<n>_points` | Le n-ième (1 à 10) de cette partie. |
| `victoires`, `victoires_mois`, `victoires_semaine` | Victoires du joueur. |
| `top_<n>_nom`, `top_<n>_victoires` | Le n-ième (1 à 10) du classement des victoires, recalculé hors du fil principal toutes les 180 s. |

Le plugin ne dessine pas de tableau latéral : dans SHTab, une condition `%shkoth_proche%=oui` affiche le tableau du KoTH aux joueurs proches.

## Données

Une table MariaDB (`shkoth_victoires` : joueur, zone, horodatage) garde une ligne par zone remportée. Elle se crée toute seule. Si la base ne répond pas, les victoires restent en mémoire et sont écrites dès qu'elle répond. Un fichier `reprise.csv` (une victoire par ligne, `uuid;horodatage_en_millisecondes`) placé dans le dossier du plugin est importé une seule fois quand la table est vide, puis renommé en `reprise.csv.importe`. Le record personnel est gardé dans les données du joueur (`shkoth:record`).

Deux évènements : `SHKothCaptureEvent` (zone, joueur qui la tient ou null) au départ, à chaque prise et à chaque perte ; `SHKothFinEvent` (zone, raison, gagnant ou null, points de chaque joueur) à la fin de chaque partie.

## Dépendances

- Optionnelle : `PlaceholderAPI`
- Une base MariaDB (les bibliothèques HikariCP et le pilote MariaDB sont chargées par Paper)

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/koth` | — | Prochaine partie, parties en cours (zone, capteur, temps restant, bouton pour rejoindre) et vos victoires. | `shkoth.use` |
| `/shkoth start <zone>` | — | Lance une zone à la main. | `shkoth.admin.start` |
| `/shkoth stop <zone>` | — | Arrête une zone sans vainqueur. | `shkoth.admin.stop` |
| `/shkoth stopall` | — | Arrête toutes les parties en cours. | `shkoth.admin.stopall` |
| `/shkoth list` | — | Zones, monde, minimum de joueurs et état. | `shkoth.admin.list` |
| `/shkoth tp <zone>` | — | Vous téléporte au centre de la zone. | `shkoth.admin.tp` |
| `/shkoth create <zone>` | — | Crée le fichier d'une zone, sans coins. | `shkoth.admin.create` |
| `/shkoth pos1 <zone>` | — | Pose le coin 1 sur le bloc où vous êtes. | `shkoth.admin.pos1` |
| `/shkoth pos2 <zone>` | — | Pose le coin 2 sur le bloc où vous êtes. | `shkoth.admin.pos2` |
| `/shkoth delete <zone>` | — | Supprime le fichier d'une zone (à confirmer en retapant la commande). | `shkoth.admin.delete` |
| `/shkoth reload` | — | Relit `config.yml`, `messages.yml`, `planning.yml` et `zones/`. Un fichier illisible ne change rien : le message donne le fichier et l'erreur. `base-de-donnees` et `classement.rafraichissement-secondes` demandent un redémarrage. | `shkoth.admin.reload` |
| `/shkoth resetwins <joueur>` | — | Efface les victoires d'un joueur. | `shkoth.admin.resetwins` |
| `/shkoth info` | — | État du plugin. | `shkoth.admin.info` |

`/shkoth` marche aussi depuis la console, sauf `tp`, `pos1` et `pos2`. Sans argument, il rappelle les sous-commandes que l'on a le droit d'utiliser.

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shkoth.use` | Voir les informations du KoTH avec `/koth`. | `true` |
| `shkoth.admin` | Toute l'administration (parent des permissions suivantes). | `op` |
| `shkoth.admin.start` | `/shkoth start`. | `op` |
| `shkoth.admin.stop` | `/shkoth stop`. | `op` |
| `shkoth.admin.stopall` | `/shkoth stopall`. | `op` |
| `shkoth.admin.list` | `/shkoth list`. | `op` |
| `shkoth.admin.tp` | `/shkoth tp`. | `op` |
| `shkoth.admin.create` | `/shkoth create`. | `op` |
| `shkoth.admin.pos1` | `/shkoth pos1`. | `op` |
| `shkoth.admin.pos2` | `/shkoth pos2`. | `op` |
| `shkoth.admin.delete` | `/shkoth delete`. | `op` |
| `shkoth.admin.reload` | `/shkoth reload`. | `op` |
| `shkoth.admin.resetwins` | `/shkoth resetwins`. | `op` |
| `shkoth.admin.info` | `/shkoth info`. | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHKoth/
├── <a href="src/main/resources/config.yml">config.yml</a>     réglages, commandes, permissions et placeholders en en-tête
├── <a href="src/main/resources/messages.yml">messages.yml</a>   tous les textes
├── <a href="src/main/resources/planning.yml">planning.yml</a>   paliers, horaires et annonces avant départ
└── zones/
    ├── <a href="src/main/resources/zones/Exemple_Nord.yml">Exemple_Nord.yml</a>
    └── <a href="src/main/resources/zones/Exemple_Sud.yml">Exemple_Sud.yml</a>
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
