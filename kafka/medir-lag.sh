#!/usr/bin/env bash
# Muestra por partición CURRENT-OFFSET, LOG-END-OFFSET y LAG de un grupo, con hora UTC y total.
# Uso: ./medir-lag.sh [grupo] [intervalo_s]   (Ctrl+C para detener)
GRUPO="${1:-grp-atencion-solicitudes}"; INTERVALO="${2:-5}"
while true; do
  HORA=$(date -u +%H:%M:%S)
  docker exec kafka kafka-consumer-groups --bootstrap-server localhost:29092 --describe --group "$GRUPO" 2>/dev/null \
    | awk -v h="$HORA" 'NR>1 && $2 ~ /mesatech/ {printf "%s UTC  %-28s %-32s p%s  current=%-6s end=%-6s lag=%-6s %s\n", h, $1, $2, $3, $4, $5, $6, $7; total+=$6}
                         END {printf "%s UTC  TOTAL LAG = %d\n\n", h, total}'
  sleep "$INTERVALO"
done
