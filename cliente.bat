@echo off
rem Uso: cliente.bat [<ip> <porta> <nome>]...
cd /d "%~dp0"
java -cp bin ClienteCalculadora %*
