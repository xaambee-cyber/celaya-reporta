#!/usr/bin/env bash
# Sube la versión guardada en git (HEAD) al VPS de demostración y la levanta.
# Uso (Git Bash, desde la carpeta del proyecto):  bash scripts/desplegar.sh
# Requiere la llave SSH autorizada en el servidor y /srv/celaya-reporta/{db,puente}.env ya creados.
set -euo pipefail

SERVIDOR="${SERVIDOR:-root@72.60.117.132}"
LLAVE="${LLAVE:-$HOME/.ssh/cuartel_vps}"
SSH="ssh -i $LLAVE -o BatchMode=yes"
DOMINIO="celaya-reporta.72-60-117-132.sslip.io"

cd "$(dirname "$0")/.."
if [ -n "$(git status --porcelain --untracked-files=no)" ]; then
  echo "Hay cambios sin guardar en git; se sube solo lo guardado (HEAD)."
fi

TMP=$(mktemp -d)
git archive --format=tar.gz -o "$TMP/codigo.tar.gz" HEAD despliegue puente
echo "Subiendo $(git rev-parse --short HEAD)…"
scp -i "$LLAVE" -o BatchMode=yes -q "$TMP/codigo.tar.gz" "$SERVIDOR:/srv/celaya-reporta/codigo.tar.gz"
rm -rf "$TMP"

$SSH "$SERVIDOR" 'set -e
cd /srv/celaya-reporta
rm -rf codigo.nuevo && mkdir codigo.nuevo && tar -xzf codigo.tar.gz -C codigo.nuevo
rm -rf codigo.anterior && { [ -d codigo ] && mv codigo codigo.anterior || true; } && mv codigo.nuevo codigo
cp codigo/despliegue/traefik.yml /etc/dokploy/traefik/dynamic/celaya-reporta.yml
cd codigo/despliegue
docker compose up -d --build
docker image prune -f >/dev/null
docker compose ps --format "table {{.Name}}\t{{.Status}}"'
echo "Listo: https://$DOMINIO/salud"
