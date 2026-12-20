#!/usr/bin/env bash
# Uso: ./cliente.sh [<ip> <porta> <nome>]...
cd "$(dirname "$0")" || exit 1
exec java -cp bin ClienteCalculadora "$@"
