#!/usr/bin/env bash
# Uso: ./cliente-gui.sh [<ip> <porta> <nome>]...
cd "$(dirname "$0")" || exit 1
exec java -cp bin ClienteGUI "$@"
