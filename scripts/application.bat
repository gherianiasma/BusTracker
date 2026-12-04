@echo off
rem Application unique BusTracker FSS : un clic démarre tous les serveurs,
rem toutes les interfaces sont réunies dans une seule fenêtre (après scripts\build.bat).
chcp 65001 >nul
cd /d "%~dp0.."
if not exist bustracker-app\target\BusTracker.jar (
    echo Lancez d'abord scripts\build.bat
    exit /b 1
)
start "BusTracker FSS" javaw -jar bustracker-app\target\BusTracker.jar %*
