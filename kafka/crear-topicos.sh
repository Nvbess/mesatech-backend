#!/usr/bin/env bash
# Crea los tópicos de MesaTech con exactamente 3 particiones (idempotente). Ejecutar en la EC2-Kafka.
set -euo pipefail
for t in mesatech.solicitud.creada mesatech.solicitud.estado mesatech.prioridad.renombrada mesatech.rechazos; do
  docker exec kafka kafka-topics --bootstrap-server localhost:29092 --create --if-not-exists \
    --topic "$t" --partitions 3 --replication-factor 1
done
docker exec kafka kafka-topics --bootstrap-server localhost:29092 --describe | grep -E "^Topic: mesatech"
