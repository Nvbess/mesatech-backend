#!/usr/bin/env bash
# Reconstruye un caso a partir de su eventId en operacion.jsonl (ejecutar en la EC2 del servicio).
# Uso: ./buscar-evento.sh <eventId> [/var/log/mesatech/operacion.jsonl]
set -euo pipefail
EID="$1"; LOG="${2:-/var/log/mesatech/operacion.jsonl}"
grep -F "\"eventId\":\"$EID\"" "$LOG" | jq -r '[."@timestamp", (."log.level" // .log.level), (."service.name" // .service.name), .rol, .grupo // "-", .topico, "p"+(.particion // "-"), "off="+(.offset // "-"), "key="+(.key // "-"), .resultado, (.campo // ""), (.motivo // "")] | @tsv'
