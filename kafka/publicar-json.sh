#!/usr/bin/env bash
# Publica un archivo JSON de contrato con una key.
# Uso:            ./publicar-json.sh <topico> <key> <archivo.json>
# Repetir prueba: NUEVO_ID=1 ./publicar-json.sh <topico> <key> <archivo.json>
#   (NUEVO_ID=1 reemplaza eventId por un UUID nuevo, para que el consumidor no lo marque DUPLICADO)
# Ej.: ./publicar-json.sh mesatech.solicitud.creada 9001 contratos/solicitud-creada-invalido.json
set -euo pipefail
TOPICO="$1"; KEY="$2"; ARCHIVO="$3"
JSON="$(tr -d '\r\n' < "$ARCHIVO")"
if [ "${NUEVO_ID:-0}" = "1" ]; then
  EID=$(cat /proc/sys/kernel/random/uuid)
  JSON=$(echo "$JSON" | sed -E "s/\"eventId\": *\"[^\"]*\"/\"eventId\": \"$EID\"/")
fi
EID_FINAL=$(echo "$JSON" | grep -oE '"eventId": *"[^"]*"' | sed -E 's/.*"([^"]*)"$/\1/')
printf '%s|%s\n' "$KEY" "$JSON" | docker exec -i kafka kafka-console-producer \
  --bootstrap-server localhost:29092 --topic "$TOPICO" \
  --property parse.key=true --property key.separator='|' --producer-property acks=all
echo "$(date -u +%H:%M:%S) UTC - publicado $ARCHIVO en $TOPICO con key=$KEY eventId=$EID_FINAL"
