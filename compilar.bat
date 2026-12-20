@echo off
rem Compila o projeto para a pasta bin\ (requer JDK 11 ou mais recente).
cd /d "%~dp0"
if exist bin rmdir /s /q bin
javac --release 11 -encoding UTF-8 -d bin src\*.java && echo Compilado em bin\
