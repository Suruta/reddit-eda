#!/bin/bash
set -e

# Clone the primary only on first start
if [ ! -s "$PGDATA/PG_VERSION" ]; then
  pg_basebackup -h "$PRIMARY_HOST" -U replicator -D "$PGDATA" -R -X stream -S replica_slot
fi

exec docker-entrypoint.sh postgres