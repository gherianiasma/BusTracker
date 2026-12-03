#!/usr/bin/env bash
# Lance un composant de BusTracker : scripts/lancer.sh <composant> [options]
# (après scripts/build.sh). Autre machine : JAVA_OPTS="-Djms.url=tcp://192.168.1.10:61616 -Drmi.host=192.168.1.10"
set -e
cd "$(dirname "$0")/.."
composant="${1:-}"
[ $# -gt 0 ] && shift

case "$composant" in
  broker)       mod=central-server;  main="tn.fss.bustracker.central.jms.BrokerActiveMQ" ;;
  positions)    mod=position-server; main="tn.fss.bustracker.positions.ServeurPositionsApp" ;;
  noms)         mod=corba-planning;  main="tn.fss.bustracker.planning.ServeurNoms" ;;
  planning)     mod=corba-planning;  main="tn.fss.bustracker.planning.ServeurPlanning" ;;
  central)      mod=central-server;  main="tn.fss.bustracker.central.ServeurCentral" ;;
  chat-serveur) mod=chat;            main="tn.fss.bustracker.chat.ChatApp serveur" ;;
  simulateur)   mod=bus-simulator;   main="tn.fss.bustracker.simulator.SimulateurApp" ;;
  etudiant)     mod=client-etudiant; main="tn.fss.bustracker.client.ClientEtudiantApp" ;;
  ecran)        mod=ecran-arret;     main="tn.fss.bustracker.ecran.EcranArretApp" ;;
  chauffeur)    mod=chauffeur-app;   main="tn.fss.bustracker.chauffeur.ChauffeurApp" ;;
  chat)         mod=chat;            main="tn.fss.bustracker.chat.ChatApp" ;;
  admin)        mod=admin-dashboard; main="tn.fss.bustracker.admin.AdminDashboard" ;;
  *)
    cat <<'AIDE'
Usage : scripts/lancer.sh <composant> [options]

  broker         broker ActiveMQ seul (inutile si positions --embedded-broker)
  positions      serveur de positions UDP vers JMS  [--embedded-broker] [--console]
  noms           service de noms CORBA (port 1050)
  planning       serveur CORBA des horaires (après noms)
  central        serveur central RMI + JMS  [--demo]
  chat-serveur   serveur de chat TCP (port 6000)  [--sans-jms]
  simulateur     bus simulés  [hote] [--bus N] [--console]
  etudiant       client étudiant : carte en direct + alertes
  ecran          écran d'un arrêt  ["Nom de l'arrêt"] [--plein-ecran]
  chauffeur      application chauffeur (incidents)
  chat           client de chat  [hote]
  admin          tableau de bord de supervision
AIDE
    exit 1 ;;
esac

if [ ! -d "$mod/target/dependency" ]; then
  echo "Projet non compilé : lancez d'abord scripts/build.sh"
  exit 1
fi
# séparateur de classpath : « ; » sous Windows (Git Bash), « : » ailleurs
sep=":"
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) sep=";" ;; esac
# shellcheck disable=SC2086
exec java -Dfile.encoding=UTF-8 $JAVA_OPTS -cp "$mod/target/classes${sep}$mod/target/dependency/*" $main "$@"
