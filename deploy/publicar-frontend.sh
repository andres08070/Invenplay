#!/usr/bin/env bash
#
# Publica SOLO los recursos estáticos del frontend en /var/www/invenplay.
#
# Las páginas HTML ya no se copian al servidor web: viajan dentro del jar de
# Spring Boot (target/classes/paginas y BOOT-INF/classes/paginas) y solo se
# entregan por /, /inicio, /dashboard, /empresa y /administracion después de
# validar la sesión y el rol.
#
# Uso:
#   sudo ./deploy/publicar-frontend.sh
#   sudo ./deploy/publicar-frontend.sh /ruta/al/Frond /var/www/invenplay
#
set -euo pipefail

ORIGEN="${1:-$(cd "$(dirname "$0")/.." && pwd)/Frond}"
DESTINO="${2:-/var/www/invenplay}"

if [[ ! -d "$ORIGEN/css" || ! -d "$ORIGEN/js" ]]; then
    echo "No se encontró el frontend en: $ORIGEN" >&2
    exit 1
fi

install -d -m 755 "$DESTINO"

# Reemplaza css/ y js/ completos para no dejar archivos viejos.
rm -rf "$DESTINO/css" "$DESTINO/js"
cp -a "$ORIGEN/css" "$DESTINO/"
cp -a "$ORIGEN/js" "$DESTINO/"
cp -a "$ORIGEN/logo-invenplay.png" "$DESTINO/"

# Defensa en profundidad: ningún HTML debe quedar accesible desde el disco.
find "$DESTINO" -maxdepth 1 -type f -name '*.html' -delete

find "$DESTINO" -type d -exec chmod 755 {} +
find "$DESTINO" -type f -exec chmod 644 {} +

if getent group www-data >/dev/null 2>&1; then
    chgrp -R www-data "$DESTINO"
fi

echo "Frontend publicado en $DESTINO (css/, js/ y logo; sin HTML)."
