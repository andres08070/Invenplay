#!/usr/bin/env bash
#
# Respaldo diario de la base de datos de InvenPlay.
# Instalar en /usr/local/bin/backup-invenplay.sh y programar con cron:
#   0 3 * * * /usr/local/bin/backup-invenplay.sh >> /var/log/invenplay-backup.log 2>&1
#
set -euo pipefail

DB_NAME="${DB_NAME:-invenplay}"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/invenplay}"
RETENTION_DAYS="${RETENTION_DAYS:-30}"

mkdir -p "$BACKUP_DIR"
chmod 700 "$BACKUP_DIR"

FECHA="$(date +%Y%m%d-%H%M%S)"
ARCHIVO="$BACKUP_DIR/invenplay-$FECHA.dump"

sudo -u postgres pg_dump -Fc "$DB_NAME" > "$ARCHIVO"
chmod 600 "$ARCHIVO"

# Borra respaldos antiguos
find "$BACKUP_DIR" -type f -name 'invenplay-*.dump' -mtime "+$RETENTION_DAYS" -delete

echo "Respaldo creado: $ARCHIVO"
