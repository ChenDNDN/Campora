#!/usr/bin/env bash
set -euo pipefail

REPO_RAW="https://raw.githubusercontent.com/ChenDNDN/Campora/main"
WEB_DIR="/srv/campora/web"
API_DIR="/srv/campora/api"

mkdir -p "$WEB_DIR/.well-known" "$WEB_DIR/campora/cas" "$API_DIR/data" "/srv/campora/backups"

echo "[1/3] Updating static website..."
for file in \
  "index.html" \
  "admin.html" \
  "privacy.html" \
  "terms.html" \
  "licenses.html" \
  ".well-known/assetlinks.json" \
  "campora/cas/index.html"
do
  curl -fsSL "$REPO_RAW/website/$file" -o "$WEB_DIR/$file"
done
chown -R caddy:caddy "$WEB_DIR"

echo "[2/3] Updating Caddyfile & FastAPI backend..."
curl -fsSL "$REPO_RAW/server/Caddyfile" -o /etc/caddy/Caddyfile
curl -fsSL "$REPO_RAW/server/main.py" -o "$API_DIR/main.py"
"$API_DIR/.venv/bin/python" -m py_compile "$API_DIR/main.py"

echo "[3/3] Reloading Caddy & campora-api..."
caddy validate --config /etc/caddy/Caddyfile
systemctl reload caddy
systemctl restart campora-api
sleep 2
curl -fsSL https://api.campora.cn/health && echo ""
curl -fsSL https://api.campora.cn/v1/app/version && echo ""
echo "DEPLOY_OK"
