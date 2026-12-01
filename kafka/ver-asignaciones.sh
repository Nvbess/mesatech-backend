#!/usr/bin/env bash
# Asignación real de particiones a miembros (consumer-id / host) para cada grupo de MesaTech.
for g in grp-atencion-solicitudes grp-seguimiento-estados grp-revision-catalogo; do
  echo "== $g"
  docker exec kafka kafka-consumer-groups --bootstrap-server localhost:29092 --describe --group "$g" --members --verbose
done
