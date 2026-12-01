#!/usr/bin/env bash
# Publica un archivo JSON de contrato con una key.  Uso: ./publicar-json.sh <topico> <key> <archivo.json>
# Ej.: ./publicar-json.sh mesatech.solicitud.creada 9001 contratos/solicitud-creada-invalido.json
set -euo pipefail
TOPICO="$1"; KEY="$2"; ARCHIVO="$3"
printf '%s|%s\n' "$KEY" "$(tr -d '\r\n' < "$ARCHIVO")" | docker exec -i kafka kafka-console-producer \
  --bootstrap-server localhost:29092 --topic "$TOPICO" \
  --property parse.key=true --property key.separator='|' --producer-property acks=all
echo "Publicado $ARCHIVO en $TOPICO con key=$KEY"
