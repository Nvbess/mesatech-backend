#!/bin/sh
# Crea los recursos de mensajería de MesaTech (idempotente).
# Uso (desde rabbitmq/, con .env cargado):
#   docker compose exec -T -e CATALOGO_PUB_PASS=... -e SOLICITUDES_CONS_PASS=... rabbitmq sh -s < setup.sh
# RABBITMQ_DEFAULT_USER/PASS ya existen dentro del contenedor y se usan para rabbitmqadmin.
set -e
VH=mesatech

rabbitmqctl list_vhosts -q | grep -qx $VH || rabbitmqctl add_vhost $VH
# El admin necesita permisos en el vhost para declarar la topología
rabbitmqctl set_permissions -p $VH "$RABBITMQ_DEFAULT_USER" ".*" ".*" ".*"

# Publicador (ms-catalogo): sin tags administrativos; solo write sobre el exchange.
rabbitmqctl add_user catalogo_pub "$CATALOGO_PUB_PASS" 2>/dev/null || rabbitmqctl change_password catalogo_pub "$CATALOGO_PUB_PASS"
rabbitmqctl set_user_tags catalogo_pub
rabbitmqctl set_permissions -p $VH catalogo_pub '^$' '^catalogo\.exchange$' '^$'

# Consumidor (ms-solicitudes): sin tags administrativos; solo read sobre su cola.
rabbitmqctl add_user solicitudes_cons "$SOLICITUDES_CONS_PASS" 2>/dev/null || rabbitmqctl change_password solicitudes_cons "$SOLICITUDES_CONS_PASS"
rabbitmqctl set_user_tags solicitudes_cons
rabbitmqctl set_permissions -p $VH solicitudes_cons '^$' '^$' '^solicitudes\.catalogo\.queue$'

# Topología: exchange direct durable, cola durable sin auto-delete, binding
ADM="rabbitmqadmin -q -u $RABBITMQ_DEFAULT_USER -p $RABBITMQ_DEFAULT_PASS -V $VH"
$ADM declare exchange name=catalogo.exchange type=direct durable=true
$ADM declare queue name=solicitudes.catalogo.queue durable=true auto_delete=false
$ADM declare binding source=catalogo.exchange destination=solicitudes.catalogo.queue routing_key=categoria.creada

echo "Recursos MesaTech creados en vhost $VH"
