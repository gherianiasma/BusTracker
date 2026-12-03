@echo off
rem Démo complète sur une seule machine : chaque composant dans sa propre fenêtre.
rem Prérequis : scripts\build.bat déjà exécuté.
chcp 65001 >nul
cd /d "%~dp0"
if not exist "..\position-server\target\dependency" (
    echo Projet non compilé : lancez d'abord scripts\build.bat
    exit /b 1
)

echo 1/4 Broker ActiveMQ embarqué + serveur de positions UDP
start "positions" cmd /k lancer.bat positions --embedded-broker
timeout /t 8 /nobreak >nul

echo 2/4 CORBA (service de noms puis planning)
start "noms" cmd /k lancer.bat noms
timeout /t 4 /nobreak >nul
start "planning" cmd /k lancer.bat planning
timeout /t 3 /nobreak >nul

echo 3/4 Serveur central (RMI) et serveur de chat (TCP)
start "central" cmd /k lancer.bat central
start "chat-serveur" cmd /k lancer.bat chat-serveur
timeout /t 5 /nobreak >nul

echo 4/4 Bus simulés et clients
start "simulateur" cmd /k lancer.bat simulateur --bus 2
start "etudiant" cmd /k lancer.bat etudiant
start "ecran" cmd /k lancer.bat ecran "Faculté des Sciences"
start "chauffeur" cmd /k lancer.bat chauffeur
start "chat" cmd /k lancer.bat chat
start "admin" cmd /k lancer.bat admin

echo Tous les composants sont lancés. Fermez les fenêtres pour les arrêter.
