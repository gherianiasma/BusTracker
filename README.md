# BusTracker FSS

Application répartie de suivi en temps réel des bus de la Faculté des Sciences de Sfax.
Mini-projet du module **Développement d'Applications Réparties** (LSI3, FSS, 2026-2027).

> README complet (architecture, installation, lancement) : en cours de rédaction.

## Structure du dépôt

```
BusTracker/
├── common/            classes partagées (Position, Passage, réseau, constantes)
├── bus-simulator/     bus simulés qui envoient leur position en UDP
├── position-server/   réception UDP -> publication JMS (Topics)
├── client-etudiant/   carte en direct, passages, alertes (Swing)
├── ecran-arret/       grand écran d'arrêt (prochains passages)
├── chat/              chat de support TCP multi-threads
├── central-server/    service RMI + JNDI
├── corba-planning/    IDL + serveur de planning CORBA
├── chauffeur-app/     tablette chauffeur (JMS Queue incidents)
├── admin-dashboard/   supervision et statistiques
└── docs/              rapport, diagrammes, captures
```

## Environnement

- JDK 1.8 (imposé pour CORBA)
- Maven (intégré à IntelliJ IDEA)
- Apache ActiveMQ 5.16
