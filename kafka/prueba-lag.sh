#!/usr/bin/env bash
# Incidente de consumer lag en mesatech.solicitud.creada, en UNA sola terminal (EC2-Kafka).
# Uso: ./prueba-lag.sh <etiqueta> [cantidad] [primer_solicitudId]
#   ej. ./prueba-lag.sh c1 300 20000   -> guarda ~/lag-c1.txt
# Mide por partición CURRENT-OFFSET, LOG-END-OFFSET y LAG antes, con pendientes y al recuperarse;
# calcula el tiempo de recuperación y la tasa de lectura (eventos / segundo).
set -uo pipefail
ETQ="${1:?etiqueta, ej. c1 o c3}"; N="${2:-300}"; BASE="${3:-20000}"
G=grp-atencion-solicitudes; OUT="$HOME/lag-$ETQ.txt"
cd "$(dirname "$0")"
snap() {
  local h; h=$(date -u +%H:%M:%S)
  docker exec kafka kafka-consumer-groups --bootstrap-server localhost:29092 --describe --group $G 2>/dev/null \
    | awk -v h="$h" -v m="$1" 'NR>1 && $2 ~ /mesatech/ {lag=($6=="-")?0:$6; printf "%s UTC  %-11s p%s  CURRENT-OFFSET=%-6s LOG-END-OFFSET=%-6s LAG=%s\n",h,m,$3,$4,$5,lag; t+=lag}
                               END {printf "%s UTC  %-11s TOTAL LAG=%d\n",h,m,t}'
}
echo "== Prueba de lag $ETQ - grupo $G - $(date -u +%Y-%m-%dT%H:%M:%SZ)" | tee "$OUT"
echo "== Asignación actual:" | tee -a "$OUT"
docker exec kafka kafka-consumer-groups --bootstrap-server localhost:29092 --describe --group $G --members --verbose 2>/dev/null \
  | awk 'NR>1{print "   " $2 "  host=" $3 "  particiones=" $NF}' | tee -a "$OUT"
snap antes | tee -a "$OUT"
./publicar-lote.sh "$N" "$BASE" | tee -a "$OUT"
T0=$(date +%s); snap pendientes | tee -a "$OUT"; MAX=0
while true; do
  S=$(snap midiendo); echo "$S" >> "$OUT"
  T=$(echo "$S" | grep -o "TOTAL LAG=[0-9]*" | cut -d= -f2)
  [ "${T:-0}" -gt "$MAX" ] && MAX=$T
  echo "$S" | tail -1
  [ "${T:-1}" = 0 ] && break
  sleep 3
done
T1=$(date +%s); snap recuperado | tee -a "$OUT"
D=$((T1-T0)); [ "$D" -lt 1 ] && D=1
echo "RESULTADO $ETQ: volumen=$N  lag_max=$MAX  recuperacion=${D}s  tasa=$(awk -v n="$N" -v d="$D" 'BEGIN{printf "%.1f", n/d}') ev/s" | tee -a "$OUT"
echo "Archivo: $OUT"
