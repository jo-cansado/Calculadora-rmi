#!/usr/bin/env bash
# Uso: ./servidor.sh <nome> <ip> <porta> [métodos]
cd "$(dirname "$0")" || exit 1
exec java -cp bin ServidorCalculadora "$@"
