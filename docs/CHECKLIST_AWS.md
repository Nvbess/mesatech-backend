# Checklist despliegue AWS · MesaTech EP3

Todo se hace **desde el navegador**: consola AWS + **Session Manager** (Systems Manager), con el botón *Connect → Session Manager* de cada instancia. No se usa nada local y **no se abre el puerto 22**.

**Arquitectura (continuidad con la EP2, más Kafka y el BFF separado):**

| EC2 | SO | Contenido |
|---|---|---|
| mesatech-bff | Amazon Linux 2023 | Contenedor BFF (8080) + Elastic IP |
| mesatech-catalogo | Amazon Linux 2023 | Contenedor ms-catalogo (8082) |
| mesatech-solicitudes | Amazon Linux 2023 | Contenedor ms-solicitudes (8081) |
| mesatech-rabbitmq | Ubuntu 24.04 | RabbitMQ en Docker Compose (documento del curso) |
| mesatech-kafka | Ubuntu 24.04 | ZooKeeper + Kafka + Kafka UI en Docker Compose (documento del curso) |
| mesatech-frontend | Amazon Linux 2023 | Nginx sirviendo React (80) + Elastic IP; CloudFront delante aporta HTTPS |

Las imágenes de los servicios Java se **construyen en cada EC2** con los Dockerfile del repo (`deploy/compose.*.yaml`); no se usa Docker Hub.
El detalle y la justificación de cada paso están en [IMPLEMENTACION_AWS_EP3.md](IMPLEMENTACION_AWS_EP3.md). Marque `[x]` al terminar cada ítem.

> Si los repos de GitHub son **privados**, `git clone` pedirá usuario y un *Personal Access Token* (GitHub → Settings → Developer settings → Tokens). Escríbalo usted en la terminal; no lo guarde en archivos.

## Hoja de valores (completar a medida que avanza)

| Dato | Valor |
|---|---|
| IP privada EC2-Catalogo | |
| IP privada EC2-Solicitudes | |
| IP privada EC2-RabbitMQ | |
| IP privada EC2-Kafka | |
| Elastic IP EC2-BFF | |
| Endpoint RDS-catalogo | |
| Endpoint RDS-solicitudes | |
| URL API Gateway | |
| Dominio CloudFront | |
| Elastic IP EC2-Frontend | |

---

## Fase 0 · Laboratorio
- [x] Learner Lab → **Start Lab**, esperar el círculo verde
- [x] Abrir la consola (**AWS**) y confirmar la región **us-east-1 (N. Virginia)**

## Fase 1 · Security Groups
EC2 → Security Groups → *Create security group*. Use la VPC por defecto y créelos **sin reglas** primero.
- [x] `sg-bff`
- [x] `sg-catalogo`
- [x] `sg-solicitudes`
- [x] `sg-rabbitmq`
- [x] `sg-kafka`
- [x] `sg-rds-catalogo`
- [x] `sg-rds-solicitudes`

Luego, en cada SG: *Edit inbound rules*. **No se agrega SSH 22**: Session Manager entra mediante el agente SSM, que sale por HTTPS (443) hacia AWS, y la regla de salida por defecto ya lo permite.

- [x] `sg-bff`:
  - TCP 8080 desde `0.0.0.0/0`
- [x] `sg-catalogo`:
  - TCP 8082 desde `sg-bff`
  - TCP 8082 desde `sg-solicitudes`
- [x] `sg-solicitudes`:
  - TCP 8081 desde `sg-bff`
- [x] `sg-rabbitmq`:
  - TCP 5672 desde `sg-catalogo`
  - TCP 5672 desde `sg-solicitudes`
  - TCP 15672 desde My IP
- [x] `sg-kafka`:
  - TCP 9092 desde `sg-catalogo`
  - TCP 9092 desde `sg-solicitudes`
  - TCP 8080 desde My IP
- [x] `sg_frontend`: HTTP 80 desde la lista de prefijos `com.amazonaws.global.cloudfront.origin-facing` (o 0.0.0.0/0 si da error de límite)
- [x] `sg-rds-catalogo`: PostgreSQL 5432 desde `sg-catalogo`
- [x] `sg-rds-solicitudes`: PostgreSQL 5432 desde `sg-solicitudes`
- [x] 📸 Evidencia: captura de las reglas de ambos `sg-rds-*`

## Fase 2 · RDS (dos bases; tardan ~10 min, siga con la Fase 3 mientras)
RDS → *Create database* → Standard create → **PostgreSQL 16** → Free tier.

- [ ] **RDS-catalogo:**
  - Identificador `mesatech-rds-catalogo`, usuario `mesatech`, contraseña anotada aparte
  - db.t3.micro, 20 GB, **Public access: No**, SG `sg-rds-catalogo` (quitar `default`)
  - *Initial database name* `mesatech_catalogo`
  - Sin Enhanced monitoring ni Performance Insights
- [ ] **RDS-solicitudes:** igual que la anterior, con `mesatech-rds-solicitudes`, `sg-rds-solicitudes` y BD `mesatech_solicitudes`
- [ ] Copiar ambos **Endpoints** a la hoja de valores cuando estén *Available*

## Fase 3 · Lanzar las 6 EC2
EC2 → *Lanzar instancias*. En **todas**:
- Par de claves **vockey** (no se usa, pero lo pide).
- *Configuración de red → Editar*: VPC default, subred sin preferencia, **Asignar IP pública automáticamente: Habilitar**, SG existente de la tabla.
- *Detalles avanzados → Perfil de instancia de IAM*: **LabInstanceProfile**.

Todas en arquitectura **64 bits (x86)**.

- [ ] `mesatech-bff` · Amazon Linux 2023 · t3.small · 20 GB · sg_bff
- [ ] `mesatech-catalogo` · Amazon Linux 2023 · t3.small · 20 GB · sg_catalogo
- [ ] `mesatech-solicitudes` · Amazon Linux 2023 · t3.small · 20 GB · sg_solicitudes
- [ ] `mesatech-rabbitmq` · Ubuntu 24.04 · t3.small · 20 GB · sg_rabbitmq
- [ ] `mesatech-kafka` · Ubuntu 24.04 · t3.medium · 30 GB · sg_kafka
- [ ] `mesatech-frontend` · Amazon Linux 2023 · t3.micro · 10 GB · sg_frontend
- [ ] Anotar la **IP privada** de cada una en la hoja de valores
- [ ] Elastic IPs → *Asignar* → *Asociar* a `mesatech-bff`, y anotar la EIP
- [ ] Elastic IPs → *Asignar* otra → *Asociar* a `mesatech-frontend`, y anotar la EIP
- [ ] Esperar ~2 min y probar *Conectar → Administrador de sesiones → Conectar*
- [ ] Al entrar, cambiar al usuario normal: **`sudo su - ec2-user`** en Amazon Linux y **`sudo su - ubuntu`** en Ubuntu (Session Manager abre como `ssm-user`)
- [ ] Si *Administrador de sesiones* aparece gris: revisar que el rol IAM sea **LabInstanceProfile** (*Acciones → Seguridad → Modificar el rol de IAM*) y reiniciar la instancia
- [ ] 📸 Evidencia: lista de instancias con nombre, ID, IP privada y SO

## Fase 4 · RabbitMQ (EC2 `mesatech-rabbitmq`, Ubuntu)
Instalar Docker (pasos del documento "instalación nuevo servidor RabbitMQ"):
```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y ca-certificates curl git jq
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null
sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo systemctl enable --now docker
sudo usermod -aG docker ubuntu
exit
```
Vuelva a entrar con `sudo su - ubuntu` y ejecute:
```bash
docker ps
git clone https://github.com/Nvbess/mesatech-backend.git ~/mesatech-backend
cd ~/mesatech-backend/rabbitmq
cp .env.example .env && nano .env      # RABBITMQ_ADMIN_USER/PASS, CATALOGO_PUB_PASS, SOLICITUDES_CONS_PASS
docker compose pull && docker compose up -d
docker exec rabbitmq rabbitmq-diagnostics ping
set -a; . ./.env; set +a
docker compose exec -T -e CATALOGO_PUB_PASS="$CATALOGO_PUB_PASS" -e SOLICITUDES_CONS_PASS="$SOLICITUDES_CONS_PASS" rabbitmq sh -s < setup.sh
```
- [ ] Docker instalado (`docker ps` sin sudo)
- [ ] Contenedor `rabbitmq` arriba y `ping` OK
- [ ] `setup.sh` termina con "Recursos MesaTech creados"
- [ ] Contraseñas `CATALOGO_PUB_PASS` y `SOLICITUDES_CONS_PASS` anotadas aparte
- [ ] 📸 `http://<IP pública>:15672`: exchange `catalogo.exchange` y cola `solicitudes.catalogo.queue`

## Fase 5 · Kafka (EC2 `mesatech-kafka`, Ubuntu)
Instale Docker con el mismo bloque de la Fase 4 (hasta `exit`) y vuelva a entrar con `sudo su - ubuntu`. Luego:
```bash
git clone https://github.com/Nvbess/mesatech-backend.git ~/mesatech-backend
cd ~/mesatech-backend/kafka
echo "KAFKA_PRIVATE_IP=$(hostname -I | awk '{print $1}')" > .env && cat .env
docker compose up -d
docker compose ps                    # esperar kafka (healthy)
./crear-topicos.sh
```
- [ ] `zookeeper`, `kafka` y `kafka-ui` arriba
- [ ] 4 tópicos con `PartitionCount: 3`
- [ ] 📸 Kafka UI `http://<IP pública>:8080` → Topics

## Fase 6 · Docker en las 4 EC2 Amazon Linux 2023
En `mesatech-bff`, `mesatech-catalogo`, `mesatech-solicitudes` y `mesatech-frontend`, después de `sudo su - ec2-user`:
```bash
sudo dnf install -y git
git clone https://github.com/Nvbess/mesatech-backend.git ~/mesatech-backend
bash ~/mesatech-backend/deploy/instalar-docker-al2023.sh
exit
```
Vuelva a entrar con `sudo su - ec2-user` y compruebe con `docker ps` (sin sudo).
- [ ] Docker, Compose, Buildx y psql en EC2-BFF
- [ ] Lo mismo en EC2-Catalogo
- [ ] Lo mismo en EC2-Solicitudes
- [ ] Lo mismo en EC2-Frontend
- [ ] 📸 Versiones: `docker --version; docker compose version; psql --version`

## Fase 7 · Usuario de aplicación en cada RDS (igual que en la EP2)
**Desde EC2-Catalogo**, con el usuario maestro (`mesatech`):
```bash
psql -h <ENDPOINT_RDS_CATALOGO> -U mesatech -d mesatech_catalogo
```
```sql
CREATE USER mesatech_app WITH PASSWORD '<password_app>';
GRANT ALL PRIVILEGES ON DATABASE mesatech_catalogo TO mesatech_app;
GRANT ALL ON SCHEMA public TO mesatech_app;
\du
\q
```
**Desde EC2-Solicitudes**: lo mismo con `<ENDPOINT_RDS_SOLICITUDES>` y `mesatech_solicitudes`.
- [ ] `mesatech_app` creado en RDS-catalogo (📸 `\du`)
- [ ] `mesatech_app` creado en RDS-solicitudes (📸 `\du`)
- [ ] Desde EC2-Catalogo **no** se llega a RDS-solicitudes (el `psql` queda esperando y falla por timeout) 📸: evidencia de RDS propio

## Fase 8 · Variables y arranque de los servicios (orden: catálogo → solicitudes → BFF)
En cada EC2 de servicio:
```bash
cd ~/mesatech-backend/deploy
cp env.<servicio>.example .env && nano .env     # <servicio> = catalogo | solicitudes | bff
chmod 600 .env
docker compose -f compose.<servicio>.yaml up -d --build    # la 1.ª vez compila (~5-8 min)
docker compose -f compose.<servicio>.yaml logs -f          # Ctrl+C para salir
```
- [ ] **EC2-Catalogo**:
  - `.env`: endpoint RDS-catalogo, `mesatech_app`, IP RabbitMQ, `catalogo_pub`, IP Kafka
  - Log `Started MsCatalogoApplication`
  - `curl -s localhost:8082/actuator/health` → UP
- [ ] **EC2-Solicitudes**:
  - `.env`: endpoint RDS-solicitudes, `mesatech_app`, IP RabbitMQ, `solicitudes_cons`, IP catálogo, IP Kafka
  - `curl -s localhost:8081/actuator/health` → UP
- [ ] **EC2-BFF**:
  - `.env`: `ENTRA_ISSUER_URI`, `ENTRA_AUDIENCE` (los mismos de la EP2), IPs privadas de catálogo y solicitudes
  - `curl -s localhost:8080/public/hola`
- [ ] Desde EC2-BFF: `curl -s http://<IP_CATALOGO>:8082/api/catalogo/categorias` y `curl -s http://<IP_SOLICITUDES>:8081/api/solicitudes` 📸
- [ ] Desde EC2-Kafka: `cd ~/mesatech-backend/kafka && ./ver-asignaciones.sh` muestra 3 miembros por grupo 📸

## Fase 9 · API Gateway
Si la API de la EP2 (`mesatech-api`) todavía existe, edite sus integraciones para que apunten a la **nueva Elastic IP del BFF**. Si no existe, créela:
- [ ] *Create API* → **HTTP API**, integración HTTP `ANY` `http://<EIP_BFF>:8080/{proxy}`
- [ ] Ruta `ANY /{proxy+}`
- [ ] Ruta `GET /public/{proxy+}` sin autorizador
- [ ] Autorizador **JWT**:
  - Issuer `https://login.microsoftonline.com/<tenant>/v2.0`
  - Audience = `ENTRA_AUDIENCE`
  - Solo en `ANY /{proxy+}`
- [ ] CORS:
  - Origins: `http://localhost:5173` y, después de la Fase 10, el dominio CloudFront
  - Headers: `authorization,content-type`
  - Methods: GET, POST, PUT, PATCH, DELETE, OPTIONS
- [ ] Anotar la Invoke URL
- [ ] `curl -i <URL>/v1/solicitudes` sin token → **401** 📸

## Fase 10 · Frontend en EC2 (Nginx) + CloudFront (HTTPS)
En EC2-Frontend (`sudo su - ec2-user`):
```bash
git clone https://github.com/Nvbess/mesatech-frontend.git ~/mesatech-frontend && cd ~/mesatech-frontend
cat > .env.production <<'EOF'
VITE_API_URL=https://<api-id>.execute-api.us-east-1.amazonaws.com
VITE_ENTRA_SPA_CLIENT_ID=<client-id-spa>
EOF
docker run --rm -v "$PWD":/app -w /app node:22 sh -c "npm ci && npm run build"
cd ~/mesatech-backend/deploy && docker compose -f compose.frontend.yaml up -d
curl -sI localhost | head -1          # HTTP/1.1 200 OK
```
- [ ] Build y contenedor `mesatech-frontend` arriba (📸 `docker ps`)
- [ ] Copiar el **DNS IPv4 público** de la EC2-Frontend (*Detalles*, `ec2-x-x-x-x.compute-1.amazonaws.com`; con Elastic IP no cambia)
- [ ] CloudFront → *Crear distribución*:
  - Origen: **ese DNS** (origen personalizado), protocolo **Solo HTTP**, puerto 80
  - Visualizador: **Redirect HTTP to HTTPS**
  - Política de caché **CachingDisabled** (para ver cada build nuevo al instante)
  - Sin WAF
- [ ] Anotar el dominio `https://dxxxx.cloudfront.net`
- [ ] Agregar ese dominio al **CORS** de API Gateway
- [ ] Entra ID → app SPA → *Authentication* → agregar la URI `https://dxxxx.cloudfront.net`
- [ ] Abrir el dominio CloudFront e iniciar sesión 📸

Para publicar un cambio del frontend: `git pull`, el mismo `docker run ... npm run build` y luego `docker compose -f compose.frontend.yaml restart`.

## Fase 11 · Pruebas de aceptación (sección 11 de la guía)
En los contenedores, `operacion.jsonl` queda en el host, en `/var/log/mesatech/operacion.jsonl`. Para cambiar la concurrencia o la demora:
```bash
nano .env
docker compose -f compose.solicitudes.yaml up -d
```
- [ ] C: categoría desde React → `categorias_locales` → solicitud con ella
- [ ] C: operación v1 y v2 OK; acceso sin token da 401
- [ ] F1/F2: solicitud PREFERENTE (Alta) y NORMAL (Media)
- [ ] F3/F4: cambios de estado EN_SEGUIMIENTO y SALIO_DE_ATENCION
- [ ] F5/F6: renombre CORRECCION_FORMATO y REQUIERE_REVISION
- [ ] Validación: 3 pares inválido → válido (`./publicar-json.sh` en EC2-Kafka)
- [ ] Asignaciones y orden por key
- [ ] Lag con concurrencia 1 (`KAFKA_DEMORA_MS=200`, **esperar 45 s**, `./medir-lag.sh` + `./publicar-lote.sh 300 20000`)
- [ ] Lag con concurrencia 3 (mismo lote)
- [ ] Volver a `KAFKA_DEMORA_MS=0`
- [ ] Exportar `operacion.jsonl` de catálogo y solicitudes
- [ ] Reconstruir un caso: `~/mesatech-backend/kafka/buscar-evento.sh <eventId>`

## Fase 12 · Cierre
- [ ] Completar la hoja de valores y las tablas de pruebas
- [ ] Cerrar el puerto 8080 de `sg_kafka`
- [ ] RDS → *Detener temporalmente* ambas bases
- [ ] **End Lab**
