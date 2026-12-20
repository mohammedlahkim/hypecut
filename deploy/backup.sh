#!/bin/sh
# Saves the database into deploy/backups, and keeps 14 days of copies.
# Every night at 3:30, with:   crontab -e   then the line:
#   30 3 * * * /home/<you>/hypecut/deploy/backup.sh >> /home/<you>/hypecut/deploy/backups/backup.log 2>&1
set -eu
cd "$(dirname "$0")"
mkdir -p backups
file="backups/hypeclutch-$(date +%Y-%m-%d-%H%M).sql.gz"
docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" "$POSTGRES_DB"' | gzip > "$file.part"
mv "$file.part" "$file"
find backups -name 'hypeclutch-*.sql.gz' -mtime +14 -delete
echo "$(date) saved $file"
