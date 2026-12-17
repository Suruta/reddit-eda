## Common docker commands

Build service without running
```bash
cd <service name>
docker build -t <give service name>:<version> .
```

Through docker compose
```bash
docker compose build <service name>
```

Build all of them
```bash
docker compose build
```

access db through docker
```bash
docker exec -it user-db psql -U app -d user_db -c "\dt;"
docker exec -it content-db psql -U app -d content_db -c "\dt;"
docker exec -it notification-db psql -U app -d notification_db -c "\dt;"
docker exec -it vote-db psql -U app -d vote_db -c "\dt;"
```

## Set up replicas for each service

1. Create the primary script in `replication/init-primary.sh`
```bash
#!/bin/bash
set -e

psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v pass="$REPLICATION_PASSWORD" <<'SQL'
SELECT format('CREATE ROLE replicator WITH REPLICATION LOGIN PASSWORD %L', :'pass')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'replicator') \gexec

SELECT pg_create_physical_replication_slot('replica_slot')
WHERE NOT EXISTS (SELECT FROM pg_replication_slots WHERE slot_name = 'replica_slot');
SQL

grep -q '^host replication replicator' "$PGDATA/pg_hba.conf" ||
  echo 'host replication replicator all scram-sha-256' >> "$PGDATA/pg_hba.conf"

psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c 'SELECT pg_reload_conf()'
```

2. Create the replica script `replication/start-replica.sh`
```bash
#!/bin/bash
set -e

# Clone the primary only on first start
if [ ! -s "$PGDATA/PG_VERSION" ]; then
  pg_basebackup -h "$PRIMARY_HOST" -U replicator -D "$PGDATA" -R -X stream -S replica_slot
fi

exec docker-entrypoint.sh postgres
```

3. Update the primaries
Add one variable to your existing &db-env block:
```bash
REPLICATION_PASSWORD: ${REPLICATION_PASSWORD:-replica_pass}
```

Add this to each of the four database services:
```bash
volumes:
	- ./replication/init-primary.sh:/docker-entrypoint-initdb.d/init-primary.sh:ro
```

4. Add the replicas
Put these at the top level of the compose file:
```bash
x-replica: &replica
  image: postgres:17
  user: postgres
  entrypoint: ["bash", "/start-replica.sh"]
  restart: on-failure
  volumes:
    - ./replication/start-replica.sh:/start-replica.sh:ro

x-replica-env: &replica-env
  PGPASSWORD: ${REPLICATION_PASSWORD:-replica_pass}
```

Put these under `services:`:
```bash
  user-db-replica:
    <<: *replica
    ports: ["5443:5432"]
    environment: { <<: *replica-env, PRIMARY_HOST: user-db }
    depends_on: { user-db: { condition: service_healthy } }

  content-db-replica:
    <<: *replica
    ports: ["5444:5432"]
    environment: { <<: *replica-env, PRIMARY_HOST: content-db }
    depends_on: { content-db: { condition: service_healthy } }

  vote-db-replica:
    <<: *replica
    ports: ["5445:5432"]
    environment: { <<: *replica-env, PRIMARY_HOST: vote-db }
    depends_on: { vote-db: { condition: service_healthy } }

  notification-db-replica:
    <<: *replica
    ports: ["5446:5432"]
    environment: { <<: *replica-env, PRIMARY_HOST: notification-db }
    depends_on: { notification-db: { condition: service_healthy } }
```

5. Start everything
```bash
docker compose up -d --wait user-db content-db vote-db notification-db

for db in user-db content-db vote-db notification-db; do
  docker compose exec $db bash /docker-entrypoint-initdb.d/init-primary.sh
done

docker compose up -d
```

6. Verify
```bash
# Should show one row with state = streaming
docker compose exec user-db psql -U app -d user_db -c "SELECT client_addr, state FROM pg_stat_replication;"

# Write on the primary, read on the replica
docker compose exec user-db psql -U app -d user_db -c "CREATE TABLE repl_test AS SELECT 1 AS id;"
docker compose exec user-db-replica psql -U app -d user_db -c "SELECT * FROM repl_test;"
```

## Verify the read and write

Turn on the logs
```bash
for db in content-db content-db-replica; do
  docker compose exec $db psql -U app -d content_db \
    -c "ALTER SYSTEM SET log_statement = 'all';" \
    -c "SELECT pg_reload_conf();"
done
```

Follow the logs
```bash
docker compose logs -f --tail=0 content-db content-db-replica
```

Turn off the logs
```bash
for db in content-db content-db-replica; do
  docker compose exec $db psql -U app -d content_db \
    -c "ALTER SYSTEM RESET log_statement;" \
    -c "SELECT pg_reload_conf();"
done
```


















