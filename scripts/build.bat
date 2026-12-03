@echo off
rem Compile tous les modules, lance les tests et copie les dépendances dans target\dependency.
rem Prérequis : JDK 17 ou plus (JAVA_HOME). Maven est téléchargé par mvnw au premier lancement.
cd /d "%~dp0.."
call mvnw.cmd -B package dependency:copy-dependencies -DincludeScope=runtime %*
