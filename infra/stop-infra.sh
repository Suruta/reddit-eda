#!/usr/bin/env bash
docker stop kafka-ui kafka-cluster user-db content-db vote-db notification-db
docker network rm kafka-net
