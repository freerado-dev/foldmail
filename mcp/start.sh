#!/bin/bash
# Spustí MCP server + ngrok tunel. Použitie: ./start.sh tvoja-domena.ngrok-free.app
cd "$(dirname "$0")"
[ -d .venv ] || { python3 -m venv .venv && .venv/bin/pip install -q -r requirements.txt; }
DOMAIN="$1"
PORT=$(python3 -c "import json;print(json.load(open('accounts.json')).get('port',8765))")
.venv/bin/python foldmail_mcp.py --port "$PORT" &
SERVER=$!
trap "kill $SERVER" EXIT
sleep 2
TOKEN=$(python3 -c "import json;print(json.load(open('accounts.json'))['token'])")
echo
echo "URL pre Claude a Grok:  https://$DOMAIN/$TOKEN/mcp"
echo
ngrok http --url="$DOMAIN" "$PORT"
