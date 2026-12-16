## Set up db replication

### Step 1: Create Docker Network
```cmd
docker network create pg-network
```

### Step 2: Run PostgreSQL Containers
```cmd
docker run -d --name pg-primary --network=pg-network -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=postgres -v pg-primary-data:/var/lib/postgresql/data -p 5432:5432 postgres
docker run -d --name pg-replica --network=pg-network -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=postgres -v pg-replica-data:/var/lib/postgresql/data -p 5433:5432 postgres
```

### Step 3: Configure the Primary Instance

Access the Primary Container
```cmd
docker exec -it pg-primary bash
```

Update `postgresql.conf`
```cmd
echo "wal_level = replica" >> /var/lib/postgresql/data/postgresql.conf
echo "max_wal_senders = 3" >> /var/lib/postgresql/data/postgresql.conf
echo "wal_keep_size = 64MB" >> /var/lib/postgresql/data/postgresql.conf
```

Update `pg_hba.conf`
```cmd
echo "host replication all 0.0.0.0/0 md5" >> /var/lib/postgresql/data/pg_hba.conf
```

Restart the Primary Container
```cmd
docker restart pg-primary
```

### Step 4: Configure the Replica Instance

Access the Replica Container
```cmd
docker exec -it pg-replica bash
```

Stop PostgreSQL Service
```cmd
/usr/lib/postgresql/17/bin/pg_ctl stop -D /var/lib/postgresql/data
```

Remove Existing Data
```cmd
rm -rf /var/lib/postgresql/data/*
```

Perform Base Backup
```cmd
/usr/lib/postgresql/17/bin/pg_basebackup -h pg-primary -D /var/lib/postgresql/data -U postgres -v -P --wal-method=stream
```

Update `postgresql.conf`
```cmd
echo "primary_conninfo = 'host=pg-primary port=5432 user=postgres password=postgres'" >> /var/lib/postgresql/data/postgresql.conf
```

Create Standby Signal File
```cmd
touch /var/lib/postgresql/data/standby.signal
```

Start PostgreSQL Service
```cmd
/usr/lib/postgresql/17/bin/pg_ctl start -D /var/lib/postgresql/data
```