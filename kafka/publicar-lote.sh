#!/usr/bin/env bash
# Lote para el incidente de consumer lag en mesatech.solicitud.creada.
# Uso: ./publicar-lote.sh <cantidad> [primer_solicitudId]
# Las keys rotan entre 30 solicitudes distintas (misma distribución en cada corrida), así las
# 3 particiones reciben trabajo. 1 de cada 3 eventos es prioridad Alta (PREFERENTE).
set -euo pipefail
N="${1:-300}"; BASE="${2:-20000}"
AHORA=$(date -u +%Y-%m-%dT%H:%M:%SZ)
PY=python3; "$PY" -c "" 2>/dev/null || PY=python
"$PY" - "$N" "$BASE" "$AHORA" <<'PYEOF' | docker exec -i kafka kafka-console-producer --bootstrap-server localhost:29092 \
  --topic mesatech.solicitud.creada --property parse.key=true --property key.separator='|' --producer-property acks=all
import sys, uuid, json
n, base, ahora = int(sys.argv[1]), int(sys.argv[2]), sys.argv[3]
for i in range(1, n + 1):
    sid = base + (i % 30)
    alta = i % 3 == 0
    ev = {"eventId": str(uuid.uuid4()), "tipo": "SOLICITUD_CREADA", "ocurridoEn": ahora,
          "solicitudId": sid, "categoriaId": 1, "prioridadId": 1,
          "prioridadNombre": "Alta" if alta else "Media", "prioridadNivel": 3 if alta else 2, "estado": "CREADA"}
    print(f"{sid}|{json.dumps(ev, separators=(',', ':'))}")
PYEOF
echo "$(date -u +%H:%M:%S) UTC - publicados $N eventos en mesatech.solicitud.creada"
