@echo off
rem Lance un composant de BusTracker : scripts\lancer.bat composant [options]
rem (après scripts\build.bat). Autre machine : set JAVA_OPTS=-Djms.url=tcp://192.168.1.10:61616 -Drmi.host=192.168.1.10
chcp 65001 >nul
setlocal
cd /d "%~dp0.."
set "COMPOSANT=%~1"
if "%COMPOSANT%"=="" goto aide
shift
set ARGS=
:args
if "%~1"=="" goto suite
set ARGS=%ARGS% %1
shift
goto args

:suite
set MOD=
if /i "%COMPOSANT%"=="broker"       set "MOD=central-server"  & set "MAIN=tn.fss.bustracker.central.jms.BrokerActiveMQ"
if /i "%COMPOSANT%"=="positions"    set "MOD=position-server" & set "MAIN=tn.fss.bustracker.positions.ServeurPositionsApp"
if /i "%COMPOSANT%"=="noms"         set "MOD=corba-planning"  & set "MAIN=tn.fss.bustracker.planning.ServeurNoms"
if /i "%COMPOSANT%"=="planning"     set "MOD=corba-planning"  & set "MAIN=tn.fss.bustracker.planning.ServeurPlanning"
if /i "%COMPOSANT%"=="central"      set "MOD=central-server"  & set "MAIN=tn.fss.bustracker.central.ServeurCentral"
if /i "%COMPOSANT%"=="chat-serveur" set "MOD=chat"            & set "MAIN=tn.fss.bustracker.chat.ChatApp serveur"
if /i "%COMPOSANT%"=="simulateur"   set "MOD=bus-simulator"   & set "MAIN=tn.fss.bustracker.simulator.SimulateurApp"
if /i "%COMPOSANT%"=="etudiant"     set "MOD=client-etudiant" & set "MAIN=tn.fss.bustracker.client.ClientEtudiantApp"
if /i "%COMPOSANT%"=="ecran"        set "MOD=ecran-arret"     & set "MAIN=tn.fss.bustracker.ecran.EcranArretApp"
if /i "%COMPOSANT%"=="chauffeur"    set "MOD=chauffeur-app"   & set "MAIN=tn.fss.bustracker.chauffeur.ChauffeurApp"
if /i "%COMPOSANT%"=="chat"         set "MOD=chat"            & set "MAIN=tn.fss.bustracker.chat.ChatApp"
if /i "%COMPOSANT%"=="admin"        set "MOD=admin-dashboard" & set "MAIN=tn.fss.bustracker.admin.AdminDashboard"
if not defined MOD goto aide
if not exist "%MOD%\target\dependency" (
    echo Projet non compilé : lancez d'abord scripts\build.bat
    exit /b 1
)
title BusTracker - %COMPOSANT%
java -Dfile.encoding=UTF-8 %JAVA_OPTS% -cp "%MOD%\target\classes;%MOD%\target\dependency\*" %MAIN% %ARGS%
exit /b %ERRORLEVEL%

:aide
echo Usage : scripts\lancer.bat composant [options]
echo.
echo   broker         broker ActiveMQ seul (inutile si positions --embedded-broker)
echo   positions      serveur de positions UDP vers JMS  [--embedded-broker] [--console]
echo   noms           service de noms CORBA (port 1050)
echo   planning       serveur CORBA des horaires (après noms)
echo   central        serveur central RMI + JMS  [--demo]
echo   chat-serveur   serveur de chat TCP (port 6000)  [--sans-jms]
echo   simulateur     bus simulés  [hote] [--bus N] [--console]
echo   etudiant       client étudiant : carte en direct + alertes
echo   ecran          écran d'un arrêt  ["Nom de l'arrêt"] [--plein-ecran]
echo   chauffeur      application chauffeur (incidents)
echo   chat           client de chat  [hote]
echo   admin          tableau de bord de supervision
exit /b 1
