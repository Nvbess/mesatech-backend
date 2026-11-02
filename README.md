# MesaTech Cloud - Backend

Backend del caso de negocio MesaTech Cloud (DSY1107 - EP1 y EP2). Arquitectura de microservicios: **BFF** + **MS-Catalogo** + **MS-Solicitudes**, con autenticación Microsoft Entra ID validada en AWS API Gateway y en el BFF.

En la **EP2**, cuando un administrador crea una categoría, ms-catalogo la guarda en **su propio RDS** y publica un evento en **RabbitMQ**. ms-solicitudes consume el evento y guarda una **copia local** en **su propio RDS**, que es la que se usa al registrar solicitudes. Ningún servicio lee la base de datos del otro.

## Cambios respecto de la EP1

| EP1 | EP2 |
|---|---|
| Postgres en contenedores dentro de una EC2 | **Dos instancias Amazon RDS PostgreSQL** independientes (una por microservicio) |
| Ambos microservicios en la misma EC2 | **EC2 distintas**: Catálogo (A), Solicitudes (B) y RabbitMQ (C) |
| Solicitudes usaba los `categoriaId` del catálogo sin validarlos | Solicitudes valida contra su **copia local** (`categorias_locales`) |
| Sin mensajería | **RabbitMQ 4.1** con Docker Compose: exchange `catalogo.exchange` → cola `solicitudes.catalogo.queue` |
| Aislamiento por red interna de Docker | Aislamiento por **security groups** entre EC2 |

Se mantiene lo siguiente: React + MSAL, Entra ID, API Gateway, la seguridad JWT del BFF, la regla de estados y las versiones v1/v2.

## Arquitectura de despliegue

```
React (MSAL) ──login──> Microsoft Entra ID
     │ JWT
     ▼
AWS API Gateway (JWT Authorizer + CORS)
     │
     ▼
┌─────────────── EC2 A ───────────────┐          ┌──────────── EC2 B ────────────┐
│ BFF :8080 ──localhost──> ms-catalogo│          │ ms-solicitudes :8081          │
│   │                        :8082    │          │   (consumidor @RabbitListener)│
│   └──────────── HTTP :8081 ─────────┼─────────>│                               │
└───────────────────────│─────────────┘          └───────▲──────────────│────────┘
                        │ JDBC :5432       AMQP :5672    │ (consume)    │ JDBC :5432
                        ▼                                │              ▼
               ┌─────────────────┐   PUBLICA   ┌─────────┴───────┐  ┌─────────────────┐
               │ RDS Catálogo    │  ms-catalogo│ EC2 C RabbitMQ  │  │ RDS Solicitudes │
               │ (propietario:   │  ──AMQP───> │ (Docker Compose)│  │ (propietario:   │
               │  ms-catalogo)   │   :5672     │ vhost mesatech  │  │  ms-solicitudes)│
               └─────────────────┘             └─────────────────┘  └─────────────────┘
```

| Componente | Ubicación | Responsabilidad |
|---|---|---|
| ms-catalogo (**publicador**) + BFF | EC2 A | Mantener categorías y prioridades; guardar y publicar `CATEGORIA_CREADA`. El BFF se encarga de la seguridad y la orquestación |
| ms-solicitudes (**consumidor**) | EC2 B | Mantener solicitudes y estados; consumir eventos y guardar la copia local |
| RabbitMQ | EC2 C (Ubuntu 24.04) | Broker, instalado desde cero con `rabbitmq/compose.yaml` |
| RDS Catálogo | Instancia RDS exclusiva | `categorias`, `prioridades` (solo accede ms-catalogo) |
| RDS Solicitudes | Otra instancia RDS exclusiva | `solicitudes`, `historial_estado`, `categorias_locales` (solo accede ms-solicitudes) |

## Estado actual

| Componente | Estado | Puerto |
|---|---|---|
| MS-Catalogo | ✅ CRUD Categoría/Prioridad + publicación de eventos con confirmaciones | 8082 |
| MS-Solicitudes | ✅ CRUD + regla de estados + historial + consumidor de categorías | 8081 |
| BFF | ✅ Seguridad, roles, v1, v2, categorías disponibles | 8080 |
| RabbitMQ (Docker Compose) | ✅ Probado en local (P2 a P7) | 5672 / 15672 |
| Autenticación Entra ID (BFF) | ✅ Completo | - |

## Versiones

| Componente | Versión |
|---|---|
| Java | 21 (Eclipse Temurin) |
| Spring Boot | 4.0.8 (incluye Spring AMQP) |
| PostgreSQL | 16 local · motor RDS PostgreSQL (driver `org.postgresql`, puerto 5432) |
| RabbitMQ | imagen oficial `rabbitmq:4.1.4-management` |
| Docker / Compose (local) | 29.9.2 / v5.6.1 · *completar con las versiones instaladas en la EC2 C* |
| Ubuntu (EC2 C) | 24.04 LTS |

## Requisitos

- Java 21 y Maven (o el wrapper `./mvnw` incluido)
- Docker + Docker Compose (RabbitMQ y Postgres locales)
- Cuenta en Microsoft Entra ID con la app `api-mesatech-cloud` registrada (App Roles: `CLIENTE`, `OPERADOR`, `ADMINISTRADOR`)

> Nota: si tienes una instalación nativa de Postgres en tu equipo, los contenedores de este proyecto usan puertos no estándar (`5433`, `5434`) para evitar conflicto.

## Estructura del repositorio

```
mesatech-backend/
├── docker-compose.yml       # SOLO desarrollo local: 2 Postgres + microservicios + BFF
├── .env.example             # Plantilla de variables (local)
├── rabbitmq/                # Broker (EC2 C)
│   ├── compose.yaml         # RabbitMQ oficial, puertos, volumen, hostname, restart
│   ├── setup.sh             # vhost, usuarios, permisos, exchange, cola y binding
│   └── .env.example         # Plantilla de credenciales del broker
├── ms-catalogo/             # Categorías y prioridades + publicador (EC2 A)
├── ms-solicitudes/          # Solicitudes + consumidor (EC2 B)
└── bff/                     # Backend for Frontend (EC2 A)
```

En AWS se clona el mismo repositorio en cada EC2 y en cada una se ejecuta solo su componente.

## Mensajería (RabbitMQ)

### Recursos

| Recurso | Nombre | Configuración |
|---|---|---|
| Virtual host | `mesatech` | Aísla los recursos del proyecto |
| Exchange | `catalogo.exchange` | `direct`, durable |
| Cola | `solicitudes.catalogo.queue` | durable, sin auto-delete |
| Binding | `catalogo.exchange` → `solicitudes.catalogo.queue` | routing key `categoria.creada` |
| Usuario publicador | `catalogo_pub` | Sin tags administrativos. configure `^$` · write `^catalogo\.exchange$` · read `^$` |
| Usuario consumidor | `solicitudes_cons` | Sin tags administrativos. configure `^$` · write `^$` · read `^solicitudes\.catalogo\.queue$` |

Cada usuario de aplicación tiene solo el permiso mínimo: el publicador solo puede escribir en el exchange y el consumidor solo puede leer su cola. Ninguno puede crear ni borrar recursos, por eso la topología la crea `setup.sh` con el usuario administrador del broker. No se usa `guest`.

### Contrato del evento `CATEGORIA_CREADA`

Se publica en `catalogo.exchange` con routing key `categoria.creada`. El mensaje es persistente (`delivery_mode=2`), va como JSON (`content_type=application/json`) y su `message_id` es igual a `eventId`.

| Campo | Tipo | Descripción |
|---|---|---|
| `eventId` | String (UUID v4) | Identificador único del evento, igual al `message_id` AMQP y al id de correlación del confirm |
| `tipoEvento` | String | Siempre `CATEGORIA_CREADA` |
| `fechaEvento` | String ISO-8601 UTC | Instante de publicación, ej. `2026-11-02T00:41:59.532100Z` |
| `categoriaId` | Long | `id` de la categoría en el RDS de Catálogo. En Solicitudes es la PK de `categorias_locales` (relaciona el original con la copia) |
| `nombre` | String (máx. 100) | Nombre de la categoría |

Ejemplo real (prueba P2 en local):

```json
{
  "eventId": "568c55c9-7cce-483d-96a4-71b278c8ef15",
  "tipoEvento": "CATEGORIA_CREADA",
  "fechaEvento": "2026-11-02T00:41:59.532100Z",
  "categoriaId": 3,
  "nombre": "EP2-P2-Redes"
}
```

### Publicador (ms-catalogo)

1. `POST /api/catalogo/categorias` guarda la categoría en el RDS de Catálogo.
2. `CategoriaPublisher` publica el evento con `CorrelationData(eventId)` y espera hasta **10 s** la confirmación del broker (`publisher-confirm-type: correlated`).
3. Si recibe un `nack`, un retorno por falta de ruta a una cola (`publisher-returns` + `mandatory`) o se agota el tiempo, responde **502** `ERR-203`: *"La categoría se guardó, pero no se pudo publicar el evento en RabbitMQ."*. El log registra el `categoriaId` que quedó guardado sin publicar.

### Consumidor (ms-solicitudes)

- `CategoriaListener` escucha `solicitudes.catalogo.queue` en modo `acknowledge-mode: auto`, con `prefetch: 1` y concurrencia 1.
- Guarda la copia en `categorias_locales` dentro de una transacción. El **ack se envía solo cuando el método termina sin errores**, es decir, después de escribir en el RDS. Si la escritura falla, la excepción se propaga y el mensaje se reencola (`default-requeue-rejected: true`).
- El log muestra `eventId` y `categoriaId` al recibir y al guardar.
- `POST /api/solicitudes` rechaza con **400** `ERR-111` cualquier `categoriaId` que aún no exista en la copia local.

### Garantías y límites

- **Confirmación del publicador ≠ escritura del consumidor**: el `ack` del broker solo indica que RabbitMQ aceptó y enrutó el mensaje. No garantiza que Solicitudes ya lo haya guardado (el procesamiento es asíncrono).
- **Guardar y publicar no son atómicos**: si la categoría se guarda pero la publicación falla (P7), queda en Catálogo sin copia en Solicitudes. La respuesta 502 lo informa y **no se revierte automáticamente**; habría que volver a publicar a mano. No se implementa outbox.
- **Reentregas**: si el consumidor guarda pero cae antes del ack, el mensaje se vuelve a entregar. Como `categoriaId` es la PK de la copia, la reentrega sobrescribe la misma fila en vez de duplicarla. Aun así **no se garantiza procesamiento exactamente una vez**. Si el usuario reintenta el POST tras un 502, se crea **otra** categoría con un id nuevo.
- **Persistencia del broker**: la cola durable conserva su definición. Recuperar mensajes tras reiniciar requiere además que el mensaje sea persistente y que se conserve el volumen `rabbitmq_data` (P5).

## Variables de entorno

Las credenciales no están en el código: se leen de variables de entorno. Los archivos con valores reales (`.env`) están en `.gitignore`; solo se versionan las plantillas `.env.example`.

| Variable | Usada por | Descripción |
|---|---|---|
| `DB_URL` | ms-catalogo, ms-solicitudes | `jdbc:postgresql://<endpoint-rds>:5432/<base>` |
| `DB_USER` / `DB_PASSWORD` | ms-catalogo, ms-solicitudes | Usuario de aplicación de **su** RDS |
| `RABBIT_HOST` | ms-catalogo, ms-solicitudes | IP privada de la EC2 C (`localhost` por defecto) |
| `RABBIT_PORT` / `RABBIT_VHOST` | ms-catalogo, ms-solicitudes | `5672` / `mesatech` por defecto |
| `RABBIT_USER` / `RABBIT_PASSWORD` | ms-catalogo, ms-solicitudes | `catalogo_pub` o `solicitudes_cons` |
| `MS_CATALOGO_URL` / `MS_SOLICITUDES_URL` | BFF | `http://localhost:8082` / `http://<ip-privada-B>:8081` |
| `ENTRA_ISSUER_URI` | BFF | `https://login.microsoftonline.com/<tenant-id>/v2.0` |
| `ENTRA_AUDIENCE` | BFF | Client ID de la API en Entra ID (debe coincidir con el `aud` del token y con el JWT Authorizer) |
| `RABBITMQ_ADMIN_USER` / `RABBITMQ_ADMIN_PASS` | RabbitMQ (`rabbitmq/.env`) | Administrador del broker (solo para la UI y `setup.sh`) |
| `CATALOGO_PUB_PASS` / `SOLICITUDES_CONS_PASS` | `setup.sh` y `docker-compose.yml` local | Contraseñas de los usuarios de aplicación |

## Desarrollo local

Simula las tres EC2: RabbitMQ corre en su propio proyecto Compose y los microservicios lo alcanzan por `host.docker.internal`.

```bash
# 1. Broker (equivalente a la EC2 C)
cd rabbitmq
cp .env.example .env            # completar contraseñas
docker compose config --quiet && docker compose up -d
set -a; . ./.env; set +a
docker compose exec -T -e CATALOGO_PUB_PASS -e SOLICITUDES_CONS_PASS rabbitmq sh -s < setup.sh
cd ..

# 2. Postgres + microservicios + BFF
cp .env.example .env            # completar DB_*, ENTRA_* y las contraseñas de RabbitMQ
docker compose up -d --build
```

En local, ms-catalogo (8082) y ms-solicitudes (8081) exponen sus puertos para poder probarlos sin JWT. En AWS esos puertos quedan cerrados por los security groups. Management UI: `http://localhost:15672`.

Para correr un servicio desde el IDE o con Maven (sin Docker), exporta las mismas variables y ejecuta:

```bash
cd ms-catalogo && ./mvnw spring-boot:run
```

```bash
cd bff && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

## Despliegue en AWS

Los microservicios se despliegan como **jar + servicio `systemd`** en EC2 A y B. La pauta no exige dockerizarlos. Solo RabbitMQ va en Docker Compose.

### 1. RDS (dos instancias)

| | RDS Catálogo | RDS Solicitudes |
|---|---|---|
| Motor / puerto | PostgreSQL / 5432 | PostgreSQL / 5432 |
| Base | `mesatech_catalogo` | `mesatech_solicitudes` |
| Acceso público | No | No |
| Security group | 5432 solo desde el SG de EC2 A | 5432 solo desde el SG de EC2 B |

Desde la EC2 dueña de cada base, crea el usuario de aplicación:

```sql
CREATE DATABASE mesatech_catalogo;              -- o mesatech_solicitudes
CREATE USER mesatech_app WITH PASSWORD '***';
GRANT ALL PRIVILEGES ON DATABASE mesatech_catalogo TO mesatech_app;
\c mesatech_catalogo
GRANT ALL ON SCHEMA public TO mesatech_app;
```

Las tablas las crea Hibernate al arrancar (`ddl-auto: update`).

### 2. EC2 C - RabbitMQ (Ubuntu 24.04)

1. Instala Docker Engine y el plugin Compose desde el repositorio oficial ([docs.docker.com/engine/install/ubuntu](https://docs.docker.com/engine/install/ubuntu/)) y verifica con `docker --version` y `docker compose version`.
2. Copia la carpeta `rabbitmq/` y crea el `.env`.
3. Ejecuta:

```bash
docker compose config --quiet   # valida el archivo
docker compose pull             # descarga la imagen
docker compose up -d            # arranca
docker compose ps               # estado (healthy)
docker logs rabbitmq
docker exec rabbitmq rabbitmq-diagnostics ping
docker exec rabbitmq rabbitmqctl status
set -a; . ./.env; set +a
docker compose exec -T -e CATALOGO_PUB_PASS -e SOLICITUDES_CONS_PASS rabbitmq sh -s < setup.sh
ss -lnt | grep -E '5672|15672'
```

### 3. EC2 B - ms-solicitudes y 4. EC2 A - ms-catalogo + BFF

Instala Java 21 y compila cada servicio con `./mvnw -DskipTests package`. Luego crea un servicio `systemd` por cada jar. Ejemplo para ms-solicitudes:

```ini
# /etc/systemd/system/ms-solicitudes.service
[Unit]
Description=MesaTech ms-solicitudes
After=network-online.target

[Service]
User=ubuntu
EnvironmentFile=/etc/mesatech/ms-solicitudes.env   # chmod 600, fuera del repo
ExecStart=/usr/bin/java -jar /opt/mesatech/ms-solicitudes.jar
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now ms-solicitudes   # arranque
sudo systemctl stop ms-solicitudes           # detención (pruebas P3/P5)
sudo systemctl restart ms-solicitudes        # reinicio (P6)
journalctl -u ms-solicitudes -f              # logs
```

En EC2 A se repite lo mismo para `ms-catalogo.service` y `bff.service`. El BFF usa `MS_CATALOGO_URL=http://localhost:8082`.

### Matriz de puertos

| Destino | Puerto | Origen autorizado | Uso |
|---|---|---|---|
| EC2 C | 5672 | SG de EC2 A y SG de EC2 B | AMQP por red privada |
| EC2 C | 15672 | IP administrativa /32 | Management UI |
| RDS Catálogo | 5432 | SG de EC2 A | JDBC de ms-catalogo |
| RDS Solicitudes | 5432 | SG de EC2 B | JDBC de ms-solicitudes |
| EC2 A | 8080 | API Gateway | BFF |
| EC2 B | 8081 | SG de EC2 A | BFF → ms-solicitudes |
| EC2 A, B, C | 22 | IP administrativa /32 | SSH |

El puerto 8082 de ms-catalogo no se abre: el BFF lo llama por `localhost`. En RabbitMQ deben coincidir el mapeo de puertos del contenedor (`compose.yaml`) y las reglas del SG; son controles distintos.

### Orden de arranque y recuperación

1. **RDS** (ambas instancias disponibles)
2. **RabbitMQ** (EC2 C): `docker compose up -d`
3. **ms-solicitudes** (EC2 B): el consumidor procesa los mensajes que hayan quedado pendientes
4. **ms-catalogo** (EC2 A)
5. **BFF** (EC2 A)

Para detener se sigue el orden inverso. RabbitMQ se detiene con `docker compose stop` o `down`, **nunca `down -v`**, porque eso borra el volumen con la cola y los mensajes.

## MS-Catalogo - API interna

Base: `http://localhost:8082/api/catalogo`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/categorias` | Listar categorías |
| POST | `/categorias` | Crear categoría y publicar `CATEGORIA_CREADA` (201, o 502 `ERR-203` si no se confirma la publicación) |
| PUT | `/categorias/{id}` | Actualizar categoría |
| DELETE | `/categorias/{id}` | Eliminar categoría |
| GET | `/prioridades` | Listar prioridades |
| POST | `/prioridades` | Crear prioridad |
| PUT | `/prioridades/{id}` | Actualizar prioridad |
| DELETE | `/prioridades/{id}` | Eliminar prioridad |

## MS-Solicitudes - API interna

Base: `http://localhost:8081/api/solicitudes`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/` | Listar todas las solicitudes |
| GET | `/mias?usuario=` | Solicitudes de un usuario |
| GET | `/{id}` | Obtener una solicitud por ID |
| POST | `/` | Crear solicitud (la categoría debe existir en la copia local; si no, 400 `ERR-111`) |
| PATCH | `/{id}/estado` | Cambiar estado |
| GET | `/{id}/historial` | Historial de cambios de estado |

Base: `http://localhost:8081/api/categorias-locales`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/` | Categorías recibidas por mensajería (`categoriaId`, `nombre`, `eventId`, `fechaEvento`, `recibidaEn`) |

### Regla de negocio - flujo de estados

```
CREADA → ASIGNADA → EN_PROCESO → RESUELTA → CERRADA
```

- Solo se permite avanzar un paso a la vez en el flujo normal.
- `CANCELADA` se permite desde cualquier estado no terminal.
- `CERRADA` y `CANCELADA` son estados terminales: no admiten más cambios.
- No se puede pasar a `RESUELTA` sin haber estado antes en `EN_PROCESO`.

Cada violación del flujo responde `400` con un código específico (se evalúan en este orden):

| Caso | Ejemplo | Código |
|---|---|---|
| Solicitud cerrada | `CERRADA → *` | `ERR-104` |
| Solicitud cancelada | `CANCELADA → *` | `ERR-107` |
| Mismo estado | `ASIGNADA → ASIGNADA` | `ERR-109` |
| Resolver sin estar en proceso | `ASIGNADA → RESUELTA` | `ERR-103` |
| Cerrar sin estar resuelta | `EN_PROCESO → CERRADA` | `ERR-110` |
| Retroceder en el flujo | `EN_PROCESO → ASIGNADA` | `ERR-108` |
| Saltar más de un paso | `CREADA → EN_PROCESO` | `ERR-105` |

> Los microservicios **no validan JWT**. Confían en que solo el BFF los llama: ms-catalogo solo escucha tráfico del BFF por `localhost` en EC2 A, y el puerto 8081 de ms-solicitudes solo admite tráfico desde el security group de EC2 A. Los campos `usuarioSolicitante*` que reciben vienen ya resueltos por el BFF a partir del JWT, nunca directamente del cliente final.

## BFF - API pública (la que consumirá el frontend vía API Gateway)

Base: `http://localhost:8080`

### v1 - Solicitudes (`/v1/solicitudes`)

| Método | Ruta | Roles permitidos |
|---|---|---|
| POST | `/` | CLIENTE, OPERADOR, ADMINISTRADOR |
| GET | `/mias` | CLIENTE, OPERADOR, ADMINISTRADOR |
| GET | `/categorias` | CLIENTE, OPERADOR, ADMINISTRADOR (categorías ya disponibles en Solicitudes, para el formulario de React) |
| GET | `/{id}/historial` | CLIENTE, OPERADOR, ADMINISTRADOR |
| GET | `/` | OPERADOR, ADMINISTRADOR |
| PATCH | `/{id}/estado` | OPERADOR, ADMINISTRADOR |

### v1 - Catálogo (`/v1/catalogo`)

| Método | Ruta | Roles permitidos |
|---|---|---|
| GET | `/categorias`, `/prioridades` | CLIENTE, OPERADOR, ADMINISTRADOR |
| POST / PUT / DELETE | `/categorias/**`, `/prioridades/**` | ADMINISTRADOR |

### v2 - Solicitudes (`/v2/solicitudes`)

| Método | Ruta | Roles permitidos | Descripción |
|---|---|---|---|
| GET | `/{id}` | CLIENTE, OPERADOR, ADMINISTRADOR | Detalle de la solicitud + historial completo de estados en una sola respuesta |

**Por qué existe v2 y por qué se mantiene v1**: v2 agrega el historial completo de cambios de estado en la misma respuesta, evitando que el frontend deba hacer dos llamadas separadas (detalle + historial) cuando necesita mostrar la trazabilidad completa de una solicitud. Se mantiene v1 disponible porque las vistas de listado no necesitan el historial y se benefician de la respuesta más liviana.

> **Control de acceso en v2**: un `CLIENTE` solo puede pedir el detalle de sus propias solicitudes (se compara `usuarioSolicitanteOid` de la solicitud contra el `oid` del JWT); si intenta ver una que no es suya, el BFF responde `403`. `OPERADOR`/`ADMINISTRADOR` pueden ver cualquiera, según la necesidad de negocio de vista global.

### Endpoints de prueba (no forman parte del alcance funcional)

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/public/hola` | Endpoint sin autenticación, para verificar que el BFF responde |
| GET | `/api/usuario` | Devuelve `oid`, `usuario`, `nombre` extraídos del JWT - útil para depurar claims |

## Configuración de Entra ID (BFF)

El BFF valida JWT reales emitidos por Microsoft Entra ID (app registrada: `api-mesatech-cloud`, con scope `access_mesatech` y App Roles `CLIENTE`/`OPERADOR`/`ADMINISTRADOR`).

Los datos de conexión (`issuer-uri`, `audiences`) **no se versionan** - van en un archivo `application-local.yml` dentro de `bff/src/main/resources/`, ignorado por Git:

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://login.microsoftonline.com/TU_TENANT_ID/v2.0
          audiences: TU_CLIENT_ID
```

Correr con `-Dspring.profiles.active=local` (o `-Dspring-boot.run.profiles=local` con Maven) para que se cargue este archivo.

### Cómo se autoriza por rol

El BFF lee el claim `roles` del JWT (App Roles de Entra ID) y lo mapea a `GrantedAuthority` sin prefijo (`ADMINISTRADOR`, no `ROLE_ADMINISTRADOR`), por eso las reglas de autorización usan `hasAuthority(...)` / `hasAnyAuthority(...)` en vez de `hasRole(...)`. Los roles se asignan al usuario desde **Azure → Enterprise Applications → api-mesatech-cloud → Usuarios y grupos**, no desde "Registros de aplicaciones".

### Validación de scope + rol

Cada regla de `SecurityConfig` exige **ambas** condiciones a la vez (vía `AuthorizationManagers.allOf`): que el token traiga el scope `SCOPE_access_mesatech` (generado por Spring a partir del claim `scp`, confirma que el token fue emitido para esta API) **y** que el usuario tenga el rol requerido para esa ruta (confirma qué puede hacer dentro de ella). Son dos preguntas distintas - scope y rol no son lo mismo.

### CORS

El CORS lo resuelve exclusivamente **AWS API Gateway** (orígenes, métodos y headers `authorization`/`content-type`). El Gateway responde el preflight `OPTIONS` sin llegar al BFF e ignora las cabeceras CORS que devuelva la integración, por lo que el BFF no configura CORS. El frontend debe consumir siempre la URL del Gateway, nunca `http://<ip-ec2>:8080` directo.

## Manejo de errores

Todos los servicios responden los errores con el mismo formato, sin exponer mensajes técnicos ni stack traces (el detalle queda solo en el log del servicio):

```json
{ "exito": false, "mensaje": "La solicitud solo puede resolverse si está EN_PROCESO.", "codigo": "ERR-103" }
```

Los códigos se definen en la clase `CodigosError` de cada servicio con el formato `"EXITO;MENSAJE;CODIGO"`. El BFF reenvía tal cual los errores de los microservicios que ya vienen en este formato.

| Rango | Servicio | Códigos |
|---|---|---|
| ERR-000 a ERR-099 | BFF | 000 token inválido · 001 sesión expirada · 002 sin autenticar · 003 sin permisos (rol/scope) · 004 solicitud de otro usuario · 005 datos inválidos · 006 microservicio no disponible · 099 error interno |
| ERR-100 a ERR-199 | ms-solicitudes | 100 solicitud no existe · 101 estado obligatorio · 102 estado no válido · 106 datos inválidos · 111 categoría aún no disponible localmente · 199 error interno · flujo de estados: 103, 104, 105, 107, 108, 109, 110 (ver *Regla de negocio - flujo de estados*) |
| ERR-200 a ERR-299 | ms-catalogo | 200 categoría no existe · 201 prioridad no existe · 202 datos inválidos · 203 categoría guardada pero evento no publicado (502) · 299 error interno |
| ERR-900 a ERR-999 | Frontend | Respuestas sin este formato (401/403/404/timeout del API Gateway, sin conexión). Ver `mesatech-frontend/src/services/errores.js` |

Nota: los 401 que emite el JWT Authorizer de API Gateway no llegan al BFF y no se pueden personalizar en una HTTP API; el frontend los traduce a `ERR-901`.

## Probar con Postman

El BFF requiere un JWT real de Entra ID. Configuración de OAuth 2.0 en Postman:

| Campo | Valor |
|---|---|
| Grant Type | Authorization Code (With PKCE) |
| Callback URL | `https://oauth.pstmn.io/v1/callback` (registrada en Azure bajo plataforma **Web**, junto a un Client Secret, ya que SPA no permite intercambiar el token fuera de un navegador real) |
| Auth URL | `https://login.microsoftonline.com/{tenant_id}/oauth2/v2.0/authorize` |
| Access Token URL | `https://login.microsoftonline.com/{tenant_id}/oauth2/v2.0/token` |
| Scope | `api://{client_id}/access_mesatech openid profile` |
| Client Authentication | Send as Basic Auth header (con Client Secret) |

## Notas de diseño

- **Sin validación JWT en los microservicios**: la autenticación/autorización se resuelve en API Gateway (JWT Authorizer) y en el BFF (Spring Security OAuth2 Resource Server).
- **Integración por eventos, no por base de datos**: Solicitudes nunca lee el RDS de Catálogo ni lo llama por HTTP; recibe las categorías por RabbitMQ y guarda su propia copia.
- **CORS**: vive solo en API Gateway, único punto que el navegador (React) toca directamente (ver sección anterior).
- **Sin FK entre microservicios**: `categoriaId` y `prioridadId` en `Solicitud` son referencias simples (Long), no relaciones JPA, porque cada entidad vive en una base de datos distinta. `categoriaId` se valida contra `categorias_locales`.
- **Historial de estados**: registrado en tabla separada (`historial_estado`), consumido por el endpoint v2 del BFF.
- **RestClient, no WebClient**: el BFF usa `RestClient` (sincrónico, sin WebFlux) para llamar a los microservicios - mantiene la app como un Spring MVC tradicional.
- **Configuración externalizada**: las credenciales (BD, Entra ID) se leen de variables de entorno cargadas desde `.env` en la EC2 (ver *Variables de entorno*); no hay contraseñas versionadas.
- **Validación de entrada**: los DTOs del BFF (`SolicitudRequest`, `CambioEstadoRequest`, `CategoriaRequest`, `PrioridadRequest`) usan Bean Validation (`@NotBlank`/`@NotNull`) y un `GlobalExceptionHandler` propio devuelve 400 con detalle por campo si falta algo, en vez de un 500 genérico. También reenvía tal cual el status/mensaje de error cuando el problema viene de un microservicio (ej. transición de estado inválida), para no perder el detalle real del error.
- **Errores estandarizados**: el usuario recibe `{exito, mensaje, codigo}`; el detalle técnico queda solo en el log (ver *Manejo de errores*).

## Pruebas EP2

| Prueba | Qué se verifica | Local |
|---|---|---|
| P1 Separación real | IDs de EC2 A/B/C, identificadores y endpoints de los 2 RDS | ⏳ AWS |
| P2 Flujo completo | Categoría en RDS Catálogo → evento confirmado → log del consumidor → fila en `categorias_locales` → solicitud creada con esa categoría | ✅ |
| P3 Consumidor detenido | Categoría en Catálogo, mensaje `Ready=1`, sin copia local | ✅ |
| P4 Consumo diferido | Al iniciar el consumidor, `Ready=0 Unacked=0` y la fila existe | ✅ |
| P5 Reinicio del broker | `docker compose down` + `up` sin `-v`: vhost, exchange, cola y mensaje se conservan y luego se consumen | ✅ |
| P6 Reinicio de apps | Los datos de ambas bases se mantienen | ✅ |
| P7 Fallo de publicación | Broker detenido → 502 `ERR-203`, categoría guardada en Catálogo sin copia | ✅ |
| P8 Continuidad EP1 | Login, 401 sin token, 403 por rol, `ERR-103` al resolver sin `EN_PROCESO`, v1 y v2 | ⏳ con React/Postman |

> En las pruebas P3 y P5 no uses *Get messages* con la opción *Ack*. Si inspeccionas el mensaje desde la UI, usa **Nack message requeue true**.

## Pendiente

1. Crear las 2 instancias RDS y las 3 EC2, y desplegar según *Despliegue en AWS*.
2. Ejecutar P1 a P8 en AWS y capturar evidencias (sin secretos).
3. Diagrama de despliegue real e informe técnico (entregables de la pauta).