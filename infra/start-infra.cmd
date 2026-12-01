@echo off
REM Starts Kafka, Kafka UI and one PostgreSQL container per service.

docker network create kafka-net

docker run --rm -d --network kafka-net -p 2181:2181 -p 3030:3030 -p 9092:9092 -p 8081:8081 -p 8082:8082 -e ADV_HOST=kafka-cluster --name kafka-cluster lensesio/fast-data-dev
docker run --rm -d --network kafka-net -p 8080:8080 -e DYNAMIC_CONFIG_ENABLED=true -e KAFKA_CLUSTERS_0_NAME=local -e KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS=kafka-cluster:9092 --name kafka-ui kafbat/kafka-ui

docker run --rm -d --name user-db -p 5433:5432 -e POSTGRES_DB=user_db -e POSTGRES_USER=app -e POSTGRES_PASSWORD=12345678 postgres:17
docker run --rm -d --name content-db -p 5434:5432 -e POSTGRES_DB=content_db -e POSTGRES_USER=app -e POSTGRES_PASSWORD=12345678 postgres:17
docker run --rm -d --name vote-db -p 5435:5432 -e POSTGRES_DB=vote_db -e POSTGRES_USER=app -e POSTGRES_PASSWORD=12345678 postgres:17
docker run --rm -d --name notification-db -p 5436:5432 -e POSTGRES_DB=notification_db -e POSTGRES_USER=app -e POSTGRES_PASSWORD=12345678 postgres:17

echo.
echo Kafka UI:      http://localhost:8080
echo Lenses UI:     http://localhost:3030
