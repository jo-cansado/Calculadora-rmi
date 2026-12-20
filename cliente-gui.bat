@echo off
rem Uso: cliente-gui.bat [<ip> <porta> <nome>]...
cd /d "%~dp0"
start "" javaw -cp bin ClienteGUI %*
