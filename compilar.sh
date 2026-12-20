#!/usr/bin/env bash
# Compila o projeto para a pasta bin/ (requer JDK 11 ou mais recente).
cd "$(dirname "$0")" || exit 1
rm -rf bin
javac --release 11 -encoding UTF-8 -d bin src/*.java && echo "Compilado em bin/"
