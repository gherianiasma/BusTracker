# BusTracker FSS

Suivi en temps réel des bus desservant la Faculté des Sciences de Sfax : mini-projet du module
**Développement d'Applications Réparties** (DAR). L'application combine les technologies vues
en cours : **Sockets UDP et TCP, JMS (ActiveMQ), RMI, JNDI et CORBA**.

- Les bus (simulés) envoient leur position en UDP toutes les 2 secondes.
- Le serveur de positions les diffuse sur des topics JMS, une ligne par topic.
- Les étudiants suivent les bus sur une carte en direct et sont prévenus (callback RMI) quand leur bus approche.
- Un écran installé à l'arrêt affiche les prochains passages.
- Les chauffeurs signalent les incidents, et tout le monde peut discuter sur un chat TCP.

---

## Architecture

```
                    UDP 5000 (positions)              JMS topic.bus.L1 / L2 / L3
 ┌──────────────┐  "L1;BUS03;245;310;32;18;…"  ┌──────────────────┐  ───────────────────►  ┌──────────────────┐
 │ bus-simulator│ ───────────────────────────► │ position-server  │                        │ client-etudiant  │
 │  (1 thread   │ ◄─── broadcast UDP 5001 ───► │ UDP → JMS        │  topic.perturbations   │  carte en direct │
 │   par bus)   │     découverte du serveur    │ heartbeat 30 s   │  ───────────────────►  │  + alertes (RMI) │
 └──────────────┘                              │ broker embarqué  │                        └────────┬─────────┘
                                               └──────────────────┘                                 │ RMI 1099
 ┌──────────────┐  JMS queue.incidents         ┌──────────────────┐   JNDI rmi://…/BusService       │ (lookup JNDI,
 │ chauffeur-app│ ───────────────────────────► │ central-server   │ ◄───────────────────────────────┘  callbacks)
 └──────────────┘                              │ RMI + JMS        │ ── CORBA 1050 ──► ┌────────────────┐
                                               │ ETA, alertes     │                   │ corba-planning │
 ┌──────────────┐  RMI prochainsPassages()     │                  │                   │ horaires       │
 │ ecran-arret  │ ───────────────────────────► └──────────────────┘                   └────────────────┘
 │ (secours :   │  JMS (lignes de l'arrêt)
 │  positions)  │
 └──────────────┘
 ┌──────────────┐  TCP 6000 (1 thread / client) ┌──────────────────┐  ◄── topic.perturbations
 │ chat (client)│ ◄───────────────────────────► │ chat (serveur)   │      relayées dans le salon
 └──────────────┘                               └──────────────────┘      de la ligne
```

### Technologies et où elles sont utilisées

| Technologie | Utilisation |
|---|---|
| **Socket UDP** | Positions des bus (datagrammes texte, port 5000). Découverte automatique du serveur par **broadcast** (port 5001). |
| **Socket TCP** | Chat multi-thread (port 6000) : `ServerSocket`, pool de threads, une session par client, salons par ligne. |
| **JMS (ActiveMQ)** | Topics `topic.bus.Lx` (abonnement sélectif par ligne), `topic.perturbations` ; queue `queue.incidents` (persistante, prioritaire) ; `topic.admin`. Messages NON_PERSISTENT avec durée de vie pour les positions. |
| **JNDI** | `ActiveMQInitialContextFactory` pour la fabrique de connexions et les destinations ; annuaire RMI (`rmi://host:1099/BusService`). |
| **RMI** | `BusService` : passages, alertes « Préviens-moi » avec **callback** vers le client, trajets, statistiques. |
| **CORBA** | Service de planning (IDL, ORB GlassFish, service de noms sur le port 1050) : horaires théoriques. |

---

## Modules

| Module | Rôle |
|---|---|
| `common` | Modèle partagé (`Position`, `Ligne`, `Arret`, `Reseau`, `Perturbation`, `Passage`…), configuration (`Ports`, `JmsNames`, `TempsReel`), accès JMS (`JmsConnection`, `AbonnementTopicsBus`), interfaces RMI. |
| `bus-simulator` | Bus simulés : un thread par bus, envoi UDP, pannes simulables (immobiliser, couper l'émission), découverte du serveur par broadcast. |
| `position-server` | Réception UDP, publication JMS, broker ActiveMQ embarqué (KahaDB), réponse aux découvertes, **heartbeat** : bus hors ligne (30 s) ou immobile (20 s). |
| `central-server` | Serveur central : RMI publié par JNDI, calcul des temps d'arrivée, alertes par callback, traitement des incidents, statistiques. |
| `corba-planning` | Serveur CORBA des horaires théoriques et service de noms. |
| `client-etudiant` | Client Swing : **carte en direct** (JMS), **alertes** « Préviens-moi » (RMI), horaires du cours, itinéraire, signalements. |
| `admin-dashboard` | Tableau de bord de supervision (statistiques sur `topic.admin`, annonces). |
| `ecran-arret` | Écran d'affichage d'un arrêt : passages par RMI, estimation locale par JMS si le serveur central est injoignable, bandeau des perturbations. |
| `chauffeur-app` | Application chauffeur : signalement d'incidents sur `queue.incidents`. |
| `chat` | Messagerie instantanée TCP (serveur multi-thread + client Swing) avec relais des perturbations JMS. |
| `bustracker-app` | **Application unique** : démarre tous les serveurs en un clic et réunit toutes les interfaces dans une seule fenêtre. |

---

## Installation

Prérequis : **JDK 17 à 21** (variable `JAVA_HOME`) : l'ORB CORBA GlassFish ne fonctionne pas
avec les JDK 22 et suivants (méthode `sun.misc.Unsafe` retirée). Il n'est pas nécessaire d'installer
Maven (le *wrapper* `mvnw` le télécharge au premier lancement), ni ActiveMQ (un broker est embarqué).

```bash
git clone https://github.com/gherianiasma/BusTracker.git
cd BusTracker
```

Compilation, tests et copie des dépendances :

```bat
scripts\build.bat          :: Windows
```
```bash
scripts/build.sh           # Linux / macOS
```

Dans **IntelliJ IDEA** : *File → Open* sur le dossier, puis importer le projet Maven. Chaque
application se lance depuis sa classe `main` (voir le tableau ci-dessous).

---

## Lancement

### Application unique (recommandé)

```bat
scriptspplication.bat
```

Une seule fenêtre, organisée comme un site web avec un menu latéral :

- **Tableau de bord** : bouton « ▶ Tout démarrer » (broker + positions, noms CORBA, planning, central RMI, chat, puis les bus simulés), voyant d'état de chaque serveur, démarrage/arrêt individuel ;
- **Espace étudiant**, **Écran d'arrêt**, **Chauffeur**, **Supervision**, **Chat**, **Bus simulés** : les interfaces de chaque composant, intégrées ;
- **Journaux** : la sortie console de chaque serveur, en direct.

Chaque serveur tourne dans son propre processus Java (comme en déploiement réel) ; fermer la fenêtre les arrête tous.
`scriptspplication.bat --demarrer` démarre le système dès l'ouverture.

### Démo complète sur une machine (Windows)

```bat
scripts\lancer-tout.bat
```

Chaque composant s'ouvre dans sa propre fenêtre, dans cet ordre :

1. le broker et le serveur de positions ;
2. le service de noms CORBA, puis le planning ;
3. le serveur central et le serveur de chat ;
4. le simulateur et les clients.

### Composant par composant

```bat
scripts\lancer.bat <composant> [options]       :: Windows
scripts/lancer.sh  <composant> [options]       # Linux / macOS
```

| Ordre | Composant | Classe principale | Options |
|---|---|---|---|
| 1 | `positions` | `tn.fss.bustracker.positions.ServeurPositionsApp` | `--embedded-broker` (broker ActiveMQ intégré), `--console` |
| 1 bis | `broker` | `tn.fss.bustracker.central.jms.BrokerActiveMQ` | broker seul, si `positions` est lancé sans `--embedded-broker` |
| 2 | `noms` | `tn.fss.bustracker.planning.ServeurNoms` | |
| 3 | `planning` | `tn.fss.bustracker.planning.ServeurPlanning` | |
| 4 | `central` | `tn.fss.bustracker.central.ServeurCentral` | `--demo` (fausses positions, sans simulateur) |
| 5 | `chat-serveur` | `tn.fss.bustracker.chat.ChatApp serveur` | `--port 6000`, `--sans-jms` |
| 6 | `simulateur` | `tn.fss.bustracker.simulator.SimulateurApp` | `[hote]` (sinon découverte par broadcast), `--bus N` (bus par ligne), `--console` |
| — | `etudiant` | `tn.fss.bustracker.client.ClientEtudiantApp` | |
| — | `ecran` | `tn.fss.bustracker.ecran.EcranArretApp` | `"Nom de l'arrêt"` (défaut : Faculté des Sciences), `--plein-ecran` |
| — | `chauffeur` | `tn.fss.bustracker.chauffeur.ChauffeurApp` | |
| — | `chat` | `tn.fss.bustracker.chat.ChatApp` | `[hote]` |
| — | `admin` | `tn.fss.bustracker.admin.AdminDashboard` | |

### Sur plusieurs machines

Le simulateur trouve seul le serveur de positions (broadcast UDP sur le réseau local). Pour les
autres composants, on indique les machines par des propriétés système :

```bat
set JAVA_OPTS=-Djms.url=tcp://192.168.1.10:61616 -Drmi.host=192.168.1.10 -Dorb.host=192.168.1.10
scripts\lancer.bat etudiant
```

### Scénario de démonstration

1. Lancer `scripts\lancer-tout.bat` : les bus apparaissent sur la carte du client étudiant et sur l'écran de l'arrêt.
2. Dans la carte, décocher **L2** : le client se désabonne du topic `topic.bus.L2` et les bus L2 disparaissent.
3. Dans le simulateur, sélectionner un bus puis **Immobiliser** : au bout de 20 s, la perturbation « bus immobile » s'affiche sur la carte, sur le bandeau de l'écran et dans le salon de chat de la ligne. **Repartir** publie « service rétabli ».
4. **Couper l'émission** d'un bus : il est grisé sur la carte après 10 s, puis signalé hors ligne après 30 s.
5. Dans l'onglet **Mes alertes**, demander à être prévenu 3 min avant l'arrivée du L1 : le serveur central rappelle le client (callback RMI).
6. Fermer le serveur central : l'écran de l'arrêt bascule sur son estimation locale (positions JMS).

---

## Protocoles

### Datagramme UDP de position (port 5000)

```
ligne;idBus;x;y;vitesse;passagers;timestamp
L1;BUS03;245;310;32;18;1733241600
```

Coordonnées sur une carte 800 × 600 (1 unité = 10 m), vitesse en km/h, horodatage en secondes.

Découverte : le simulateur diffuse `BUSTRACKER_DISCOVER` en broadcast sur le port 5001, et le serveur
répond `BUSTRACKER_SERVER;5000`.

### Destinations JMS

| Destination | Contenu |
|---|---|
| `topic.bus.L1`, `topic.bus.L2`, `topic.bus.L3` | `ObjectMessage(Position)`, propriétés `idBus` et `ligne`, NON_PERSISTENT, durée de vie 10 s |
| `topic.perturbations` | `TextMessage` lisible, propriétés `ligne`, `type` (HORS_LIGNE, IMMOBILE, RETABLI) et `idBus` |
| `queue.incidents` | incidents envoyés par les chauffeurs (persistants, prioritaires) |
| `topic.admin` | statistiques publiées par le serveur central |

### Chat TCP (port 6000)

Une commande par ligne, en UTF-8 :

| Client → serveur | Serveur → client |
|---|---|
| `PSEUDO nom` | `BIENVENUE nom` |
| `REJOINDRE salon` (général, L1, L2, L3) | `SALON salon`, puis l'historique (20 messages) |
| `MSG texte` | `MSG salon\|HH:mm\|pseudo\|texte` |
| `QUITTER` | `SYSTEME salon\|HH:mm\|texte`, `MEMBRES salon\|a,b,c`, `ERREUR texte` |

---

## Ports

| Port | Usage |
|---|---|
| 5000/udp | positions des bus |
| 5001/udp | découverte du serveur (broadcast) |
| 6000/tcp | chat |
| 61616/tcp | broker ActiveMQ |
| 1099/tcp | annuaire RMI |
| 1050/tcp | service de noms CORBA |

---

## Organisation du binôme

- **Étudiant A** :
  - simulateur de bus (UDP) et serveur de positions (UDP → JMS, découverte broadcast, heartbeat) ;
  - carte en direct du client étudiant, écran d'arrêt et chat TCP ;
  - scripts de lancement et documentation.
- **Étudiant B** :
  - serveur central (RMI, JNDI, calcul des temps d'arrivée, alertes par callback, incidents) ;
  - service CORBA de planning ;
  - application chauffeur ;
  - onglets alertes, cours, itinéraire et signalements du client étudiant ;
  - tableau de bord d'administration.

Chaque fonctionnalité est développée sur une branche `feature/...`, puis intégrée dans `develop`.
