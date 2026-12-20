@echo off
rem Uso: servidor.bat <nome> <ip> <porta> [metodos]
cd /d "%~dp0"
java -cp bin ServidorCalculadora %*
