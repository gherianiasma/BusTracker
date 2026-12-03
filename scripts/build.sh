#!/usr/bin/env bash
# Compile tous les modules, lance les tests et copie les dépendances dans target/dependency.
# Prérequis : JDK 17 à 21 (JAVA_HOME). Maven est téléchargé par mvnw au premier lancement.
set -e
cd "$(dirname "$0")/.."
./mvnw -B package dependency:copy-dependencies -DincludeScope=runtime "$@"
