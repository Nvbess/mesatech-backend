# MesaTech Cloud · EP3 — Implementación completa en AWS

**Asignatura:** DSY1107 Desarrollo Cloud Native I · **Entorno:** AWS Academy Learner Lab (us-east-1)
**Alcance:** EC2 por microservicio, RDS por servicio, RabbitMQ (EP2), Apache Kafka (EP3), API Gateway y frontend React en S3 + CloudFront. Entra ID (Azure) ya está configurado y no se modifica salvo la URI de redirección.

> Convención: `<...>` es un valor que cada equipo reemplaza. Anote todos los valores en la tabla de la sección 0.3 a medida que avanza.

---

## 0. Arquitectura

### 0.1 Diagrama

```
                Navegador (React + MSAL / Entra ID)
                               │ HTTPS
              ┌────────────────┴─────────────────┐
              │ CloudFront ── S3 (dist/ React)   │
              └────────────────┬─────────────────┘
                               │ HTTPS + Bearer JWT
                 API Gateway HTTP API (JWT authorizer Entra + CORS)
                               │ HTTP :8080 (Elastic IP)
                        ┌──────┴──────┐
                        │  EC2-BFF    │  bff.jar
                        └──┬───────┬──┘
              IP privada:8082     IP privada:8081
          ┌──────────────┴─┐   ┌─┴───────────────┐
          │ EC2-Catalogo   │   │ EC2-Solicitudes │
          │ ms-catalogo    │◄──┤ ms-solicitudes  │ (consulta prioridad :8082)
          └─┬────┬────┬────┘   └──┬────┬────┬────┘
            │    │    │ 5432      │    │    │ 5432
            │    │  RDS-catalogo  │    │  RDS-solicitudes
            │    │ 5672           │    │ 5672
            │  ┌─┴────────────────┴─┐  │
            │  │ EC2-RabbitMQ       │  │   categoria.creada (EP2)
            │  └────────────────────┘  │
            │ 9092                9092 │
          ┌─┴──────────────────────────┴─┐
          │ EC2-Kafka (ZooKeeper+Kafka+UI)│  3 tópicos x 3 particiones + rechazos
          └───────────────────────────────┘
```

### 0.2 Recursos

| Recurso | Tipo / imagen | Contenido | Puertos entrantes (Security Group) |
|---|---|---|---|
| EC2-BFF | t3.small, Ubuntu 24.04, **Elastic IP** | `bff.jar` (8080) como servicio systemd | 8080 desde 0.0.0.0/0 · 22 desde Mi IP |
| EC2-Catalogo | t3.small, Ubuntu 24.04 | `ms-catalogo.jar` (8082) | 8082 desde sg-bff y sg-solicitudes · 22 Mi IP |
| EC2-Solicitudes | t3.small, Ubuntu 24.04 | `ms-solicitudes.jar` (8081) | 8081 desde sg-bff · 22 Mi IP |
| EC2-RabbitMQ | t3.medium, Ubuntu 24.04 | Docker + RabbitMQ 4.1 management | 5672 desde sg-catalogo y sg-solicitudes · 15672 y 22 Mi IP |
| EC2-Kafka | t3.medium, Ubuntu 24.04 | Docker + ZooKeeper, Kafka 7.9.0, Kafka UI | 9092 desde sg-catalogo y sg-solicitudes · 8080 y 22 Mi IP |
| RDS-catalogo | PostgreSQL 16, db.t3.micro | BD `mesatech_catalogo` — **propietario: ms-catalogo** | 5432 solo desde sg-catalogo |
| RDS-solicitudes | PostgreSQL 16, db.t3.micro | BD `mesatech_solicitudes` — **propietario: ms-solicitudes** | 5432 solo desde sg-solicitudes |
| API Gateway | HTTP API | Proxy al BFF, JWT authorizer, CORS | — |
| S3 + CloudFront | Bucket privado + OAC | Build de React (`dist/`) | HTTPS |

**Decisiones por estar en Learner Lab**
- Entre instancias se usa siempre la **IP privada**: no cambia cuando el laboratorio se detiene y reinicia. La IP pública sí cambia.
- Solo el BFF lleva **Elastic IP**, porque API Gateway lo llama desde Internet y la URL de integración no debe cambiar.
- Todas las EC2 usan el par de llaves **vockey** (`labsuser.pem`, se descarga en *AWS Details*) y el perfil de instancia **LabInstanceProfile**.
- Los microservicios corren como **jar + systemd** (igual que en la EP2). RabbitMQ y Kafka corren en **Docker**, siguiendo los documentos del curso.

### 0.3 Hoja de valores (completar)

| Variable | Valor |
|---|---|
| IP privada EC2-BFF / Elastic IP | `<10.0.x.x>` / `<EIP>` |
| IP privada EC2-Catalogo | `<IP_CATALOGO>` |
| IP privada EC2-Solicitudes | `<IP_SOLICITUDES>` |
| IP privada EC2-RabbitMQ | `<IP_RABBIT>` |
| IP privada EC2-Kafka | `<IP_KAFKA>` |
| Endpoint RDS-catalogo | `<rds-catalogo>.xxxx.us-east-1.rds.amazonaws.com` |
| Endpoint RDS-solicitudes | `<rds-solicitudes>.xxxx.us-east-1.rds.amazonaws.com` |
| URL API Gateway | `https://<api-id>.execute-api.us-east-1.amazonaws.com` |
| Dominio CloudFront | `https://<dxxxx>.cloudfront.net` |
| Commit evaluado | `git rev-parse HEAD` |

### 0.4 Versiones

| Componente | Versión |
|---|---|
| Java / Spring Boot / Spring Kafka | 21 / 4.0.8 / 4.0.x |
| PostgreSQL (RDS) | 16.x |
| RabbitMQ | 4.1.4-management |
| Kafka / ZooKeeper (Confluent) | cp-kafka 7.9.0 (Apache Kafka 3.9) / cp-zookeeper 7.9.0 |
| Kafka UI | provectuslabs/kafka-ui v0.7.2 |
| React / Vite / MSAL | 19 / 8 / @azure/msal-browser |

---

## 1. Diseño Kafka (qué se implementó y por qué)

### 1.1 Tópicos, keys, grupos y tablas

Todos los tópicos tienen **exactamente 3 particiones** y replicación 1 (un solo broker). Se crean con `kafka/crear-topicos.sh` y también con beans `NewTopic` (`KafkaConfig`) al iniciar cada servicio.

| Hecho de negocio | Tópico | Productor (operación real) | Key | Grupo consumidor | Tabla en RDS propietario |
|---|---|---|---|---|---|
| Se crea una solicitud | `mesatech.solicitud.creada` | ms-solicitudes `SolicitudService.crear` (`POST /v1/solicitudes`) | `solicitudId` | `grp-atencion-solicitudes` | `atencion_solicitud` (RDS-solicitudes) |
| Cambia el estado | `mesatech.solicitud.estado` | ms-solicitudes `SolicitudService.cambiarEstado` (`PATCH /v1/solicitudes/{id}/estado`) | `solicitudId` | `grp-seguimiento-estados` | `seguimiento_estado` (RDS-solicitudes) |
| Cambia el nombre de una prioridad | `mesatech.prioridad.renombrada` | ms-catalogo `PrioridadService.actualizar` (`PUT /v1/catalogo/prioridades/{id}`), solo si cambió el nombre | `prioridadId` | `grp-revision-catalogo` | `revision_prioridad` (RDS-catalogo) |
| Rechazo (auxiliar) | `mesatech.rechazos` | `DeadLetterPublishingRecoverer` | key original | — | — (registro en log) |

**Justificación**
- **Key = id de la entidad.** Kafka elige la partición con hash(key), así que todos los eventos de una solicitud (creación y cambios de estado) o de una prioridad caen en la **misma partición, en orden y con offsets crecientes**. Entidades distintas se reparten entre las 3 particiones.
- **Un grupo por tópico.** El lag se mide por grupo y tópico sin mezclar flujos, y el incidente de lag en un tópico no rebalancea a los otros dos.
- **Concurrencia 3** (`KAFKA_CONCURRENCY=3`): un hilo consumidor por partición, el máximo útil, porque un cuarto hilo quedaría sin partición. Con `KAFKA_CONCURRENCY=1` un solo hilo lee las 3 particiones (comparación de la sección 9.5).
- **El evento se envía después del commit** (`EventoProducer.publicarTrasCommit`). Nunca se anuncia una operación que terminó en rollback.
- **Productor confiable:** `acks=all`, `enable.idempotence=true`, reintento acotado (`retries=3`, `retry.backoff.ms=1000`, `delivery.timeout.ms=30000`). El callback registra `ENVIADO` (con partición y offset confirmados) o `FALLO_ENVIO`.

### 1.2 Reglas de negocio (aplicadas en un `@Service`)

| Regla | Clase | Resultado A | Resultado B |
|---|---|---|---|
| Solicitud creada | `ReglasAtencion.tipoAtencion` + `SeguimientoService.registrarAtencion` | `PREFERENTE`: el nombre de la prioridad, normalizado (sin tildes, espacios ni mayúsculas), es `alta`, `critica` o `urgente` (configurable con `PRIORIDADES_PREFERENTES`) | `NORMAL`: cualquier otra prioridad válida |
| Cambio de estado | `ReglasAtencion.resultadoCambio` + `SeguimientoService.registrarCambioEstado` | `SALIO_DE_ATENCION`: el estado nuevo es `RESUELTA` o `CERRADA` | `EN_SEGUIMIENTO`: cualquier otro cambio válido. Se guardan `estado_anterior` y `estado_nuevo` |
| Renombre de prioridad | `RevisionPrioridadService.clasificar` | `CORRECCION_FORMATO`: los nombres son iguales al quitar todos los espacios y pasar a minúsculas (`Alta` → `ALTA`, `Muy Alta` → `muy  alta`) | `REQUIERE_REVISION`: cualquier otra diferencia (letras, tildes, números) |

Para que el evento de creación lleve el nombre y el nivel de la prioridad, ms-solicitudes consulta a ms-catalogo, que es el dueño del dato (`CatalogoClient`, `GET /api/catalogo/prioridades`). Por eso el SG de catálogo acepta 8082 desde sg-solicitudes.

Los consumidores son **idempotentes**: `event_id` es `UNIQUE` y, si Kafka reentrega un evento ya guardado, el resultado es `DUPLICADO` y no se escribe otra fila.

### 1.3 Contratos (DTO) y validación

Cada DTO es un `record` en `dto/event/` y contiene **identificación del evento** (`eventId`, `tipo`), **entidad** (`solicitudId` / `prioridadId`), **momento** (`ocurridoEn`, ISO-8601 UTC) y **datos para decidir**.

| Campo | Anotaciones | Justificación |
|---|---|---|
| `eventId` | `@NotBlank @Pattern(UUID)` | Obligatorio para trazar y para la idempotencia; debe ser un UUID |
| `tipo` | `@NotBlank @Pattern("<TIPO>")` | Evita que un evento de otro tipo se procese en el tópico equivocado |
| `ocurridoEn` | `@NotNull @PastOrPresent` | Un hecho de negocio ya ocurrió; un timestamp futuro es un dato corrupto |
| `solicitudId`, `categoriaId`, `prioridadId` | `@NotNull @Positive` | Son ids de tablas con identidad: siempre mayores que 0 |
| `prioridadNombre`, `nombreAnterior`, `nombreNuevo` | `@NotBlank @Size(max=100)` | Igual que la columna `VARCHAR(100)` de `prioridades`; un nombre vacío o de solo espacios no es válido |
| `prioridadNivel`, `nivel` | `@NotNull @Min(1) @Max(10)` | Rango de negocio del nivel de prioridad |
| `estado` (creación) | `@Pattern("CREADA")` | Una solicitud recién creada solo puede estar en CREADA |
| `estadoAnterior`, `estadoNuevo` | `@NotBlank @Pattern(CREADA\|ASIGNADA\|EN_PROCESO\|RESUELTA\|CERRADA\|CANCELADA)` | Solo valores del enum `EstadoSolicitud` |
| `isCambioReal()` | `@AssertTrue` | El estado o el nombre nuevo debe ser distinto del anterior |

**Flujo de validación:** el valor llega como JSON (`String`), `StringJacksonJsonMessageConverter` lo convierte al **record del parámetro** y `@Payload @Valid` lo valida (validador registrado en `KafkaConfig.configureKafkaListeners`) **antes** de entrar al método. Si algo falla:
1. Los errores de validación y el JSON no convertible **no se reintentan** (`DefaultErrorHandler`).
2. `RechazoKafka` escribe en el log `resultado=RECHAZADO`, `campo`, `motivo` y `destino=mesatech.rechazos`.
3. El registro se publica en `mesatech.rechazos`, en la misma partición, con cabeceras de excepción.
4. El offset avanza, así que **el siguiente evento válido con la misma key se procesa normalmente**.

Los **fallos transitorios** (p. ej. RDS no disponible) se reintentan **3 veces cada 1 s** (`FixedBackOff`). Cada intento registra `resultado=REINTENTO intento=n`. Si se agotan, el evento va a `mesatech.rechazos` con `resultado=FALLO_TRAS_REINTENTOS`.

### 1.4 Archivos JSON de contrato (`kafka/contratos/`)

| Tópico | Válido | Inválido (JSON bien formado) | Valor que infringe | Key de prueba |
|---|---|---|---|---|
| solicitud.creada | `solicitud-creada-valido.json` | `solicitud-creada-invalido.json` | `prioridadNivel: 15` (máx 10) | `9001` |
| solicitud.estado | `solicitud-estado-valido.json` | `solicitud-estado-invalido.json` | `estadoNuevo: "TERMINADA"` | `9001` |
| prioridad.renombrada | `prioridad-renombrada-valido.json` | `prioridad-renombrada-invalido.json` | `nombreNuevo: "   "` (en blanco) | `1` |

> Antes de la presentación cambie el `eventId` de los archivos válidos (o vacíe las tablas) si ya los publicó una vez. Si no, el consumidor los marcará como `DUPLICADO`.

### 1.5 Log operativo (`operacion.jsonl`)

Cada servicio escribe un JSON por línea (formato ECS de Spring Boot) en `/var/log/mesatech/operacion.jsonl`. Los campos son:

| Campo | Contenido |
|---|---|
| `@timestamp` | Fecha y hora en UTC |
| `log.level` | INFO / WARN / ERROR |
| `service.name` | `ms-solicitudes` / `ms-catalogo` |
| `rol` | productor / consumidor |
| `grupo` | Grupo consumidor |
| `topico`, `particion`, `offset`, `key` | Ubicación del evento en Kafka |
| `eventId` | Identificador del evento |
| `resultado` | ENVIADO, FALLO_ENVIO, PREFERENTE, NORMAL, SALIO_DE_ATENCION, EN_SEGUIMIENTO, CORRECCION_FORMATO, REQUIERE_REVISION, DUPLICADO, REINTENTO, RECHAZADO o FALLO_TRAS_REINTENTOS |
| `campo`, `motivo`, `destino` | Solo en rechazos |

El éxito se registra **después** de que el service guardó y la transacción hizo commit. **No** se registran tokens, contraseñas, correos ni nombres de usuario. Tampoco se escribe el payload completo de los rechazos, solo el campo y el motivo.

---

## 2. Preparación

1. Inicie el Learner Lab (**Start Lab**) y abra la consola con **AWS**. Región **us-east-1 (N. Virginia)**.
2. En **AWS Details**, descargue `labsuser.pem`. En Windows:
   ```powershell
   icacls labsuser.pem /inheritance:r /grant:r "$($env:USERNAME):(R)"
   ```
3. En su PC, compile los jars:
   ```powershell
   cd mesatech-backend\ms-catalogo;    .\mvnw.cmd -DskipTests package
   cd ..\ms-solicitudes;               .\mvnw.cmd -DskipTests package
   cd ..\bff;                          .\mvnw.cmd -DskipTests package
   ```
   Los jars quedan en `*/target/*-0.0.1-SNAPSHOT.jar`.

---

## 3. Security Groups (crear primero)

**EC2 → Security Groups → Create security group**, VPC por defecto. Cree los siete grupos **vacíos** y después edite las reglas entrantes, porque las reglas se referencian entre sí.

| SG | Reglas entrantes |
|---|---|
| `sg-bff` | TCP 8080 desde `0.0.0.0/0` · SSH 22 desde Mi IP |
| `sg-catalogo` | TCP 8082 desde `sg-bff` · TCP 8082 desde `sg-solicitudes` · SSH 22 Mi IP |
| `sg-solicitudes` | TCP 8081 desde `sg-bff` · SSH 22 Mi IP |
| `sg-rabbitmq` | TCP 5672 desde `sg-catalogo` · TCP 5672 desde `sg-solicitudes` · TCP 15672 Mi IP · SSH 22 Mi IP |
| `sg-kafka` | TCP 9092 desde `sg-catalogo` · TCP 9092 desde `sg-solicitudes` · TCP 8080 Mi IP (Kafka UI) · SSH 22 Mi IP |
| `sg-rds-catalogo` | PostgreSQL 5432 desde `sg-catalogo` |
| `sg-rds-solicitudes` | PostgreSQL 5432 desde `sg-solicitudes` |

Las reglas de salida quedan por defecto (todo permitido).

> Evidencia de "RDS propio": cada RDS acepta conexiones **solo** desde el SG de su servicio. Desde EC2-Catalogo no se puede llegar a RDS-solicitudes, y viceversa.

---

## 4. Amazon RDS (dos instancias)

Repita estos pasos para `rds-catalogo` y para `rds-solicitudes`.

1. **RDS → Create database → Standard create → PostgreSQL 16.x**.
2. Template **Free tier / Dev-Test**, despliegue **Single-AZ**.
3. Identificador `mesatech-rds-catalogo` o `mesatech-rds-solicitudes`. Usuario maestro `mesatech`, contraseña segura (guárdela, no la suba a git).
4. Instancia `db.t3.micro`, 20 GB gp2/gp3, sin autoescalado de almacenamiento.
5. Connectivity: VPC por defecto, **Public access: No**, VPC security group **existente**: `sg-rds-catalogo` o `sg-rds-solicitudes` (quite `default`).
6. **Additional configuration → Initial database name:** `mesatech_catalogo` o `mesatech_solicitudes`.
7. Desactive *Enhanced monitoring* y *Performance Insights* (Learner Lab no los permite o consumen crédito).
8. Cuando el estado sea *Available*, copie el **Endpoint**.

Las tablas se crean solas al iniciar cada servicio (`ddl-auto: update`): `categorias`, `prioridades` y `revision_prioridad` en catálogo; `solicitudes`, `historial_estado`, `categorias_locales`, `atencion_solicitud` y `seguimiento_estado` en solicitudes.

---

## 5. Lanzar las cinco EC2

Para cada instancia: **EC2 → Launch instance**.

| Nombre | AMI | Tipo | SG | Disco |
|---|---|---|---|---|
| mesatech-bff | Ubuntu Server 24.04 LTS | t3.small | sg-bff | 16 GB |
| mesatech-catalogo | Ubuntu Server 24.04 LTS | t3.small | sg-catalogo | 16 GB |
| mesatech-solicitudes | Ubuntu Server 24.04 LTS | t3.small | sg-solicitudes | 16 GB |
| mesatech-rabbitmq | Ubuntu Server 24.04 LTS | t3.medium | sg-rabbitmq | 20 GB |
| mesatech-kafka | Ubuntu Server 24.04 LTS | t3.medium | sg-kafka | 30 GB |

- Key pair: **vockey**. Auto-assign public IP: **Enable**. Advanced details → IAM instance profile: **LabInstanceProfile**.
- Anote la **IP privada** de cada una en la tabla 0.3.
- **Elastic IP del BFF:** EC2 → Elastic IPs → *Allocate* → *Associate* a `mesatech-bff`.

Conexión SSH desde PowerShell:
```powershell
ssh -i labsuser.pem ubuntu@<IP_PUBLICA>
```

---

## 6. EC2-RabbitMQ (documento "instalación nuevo servidor RabbitMQ")

### 6.1 Docker Engine (pasos 1–18 del documento)
```bash
sudo apt update && sudo apt upgrade -y
cat /etc/os-release
sudo apt install -y ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null
sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo systemctl enable --now docker
sudo docker run --rm hello-world
docker --version && sudo docker compose version
sudo usermod -aG docker $USER
newgrp docker
docker ps
```

### 6.2 RabbitMQ (pasos 19–32), usando los archivos del repositorio
> **Saltos de línea:** los `.sh` deben tener formato Linux (LF). El repositorio incluye `.gitattributes` (`*.sh text eol=lf`) para que git no los convierta a CRLF en Windows. Si un script falla con `set: Illegal option -` o `$'': command not found`, ejecute `sed -i 's/$//' *.sh` en la EC2.

Desde su PC, copie la carpeta `rabbitmq/` del repositorio:
```powershell
scp -i labsuser.pem -r mesatech-backend\rabbitmq ubuntu@<IP_PUBLICA_RABBIT>:~/rabbitmq-lab
```
En la EC2:
```bash
cd ~/rabbitmq-lab
cp .env.example .env && nano .env     # RABBITMQ_ADMIN_USER/PASS, CATALOGO_PUB_PASS, SOLICITUDES_CONS_PASS
docker compose pull
docker compose up -d
docker compose ps
docker exec rabbitmq rabbitmq-diagnostics ping
# Topología EP2: vhost mesatech, usuarios con mínimo privilegio, exchange, cola y binding
set -a; . ./.env; set +a
docker compose exec -T -e CATALOGO_PUB_PASS="$CATALOGO_PUB_PASS" -e SOLICITUDES_CONS_PASS="$SOLICITUDES_CONS_PASS" rabbitmq sh -s < setup.sh
ss -lnt | grep -E '5672|15672'
hostname -I        # IP privada -> RABBIT_HOST
```
Management UI: `http://<IP_PUBLICA_RABBIT>:15672`. Revise que existan el exchange `catalogo.exchange` y la cola `solicitudes.catalogo.queue`.

---

## 7. EC2-Kafka (documento "Trabajando con Kafka")

### 7.1 Docker
Los mismos pasos de la sección 6.1.

### 7.2 Kafka
Desde su PC:
```powershell
scp -i labsuser.pem -r mesatech-backend\kafka ubuntu@<IP_PUBLICA_KAFKA>:~/kafka
```
En la EC2:
```bash
cd ~/kafka
# El documento indica reemplazar localhost:9092 por la IP de la EC2.
# Usamos la IP PRIVADA porque los microservicios están en la misma VPC y la privada no cambia al reiniciar el lab.
echo "KAFKA_PRIVATE_IP=$(hostname -I | awk '{print $1}')" > .env
cat .env
docker compose up -d
docker compose ps            # zookeeper, kafka (healthy), kafka-ui
./crear-topicos.sh           # 4 tópicos x 3 particiones
sudo apt install -y jq
```
Salida esperada de `crear-topicos.sh` (una línea por tópico):
```
Topic: mesatech.solicitud.creada   PartitionCount: 3   ReplicationFactor: 1 ...
```
**Kafka UI:** `http://<IP_PUBLICA_KAFKA>:8080` (solo desde Mi IP: no tiene usuario ni contraseña). Ahí se ven los tópicos, sus particiones y los *Consumers* con su lag. Al terminar el laboratorio, cierre el puerto 8080 o detenga la instancia.

---

## 8. Microservicios en sus EC2 (jar + systemd)

### 8.1 Preparación común (EC2-BFF, EC2-Catalogo, EC2-Solicitudes)
```bash
sudo apt update && sudo apt install -y openjdk-21-jre-headless jq
java -version
sudo useradd --system --no-create-home --shell /usr/sbin/nologin mesatech
sudo mkdir -p /opt/mesatech /etc/mesatech /var/log/mesatech
sudo chown mesatech:mesatech /var/log/mesatech
```
Copie el jar desde su PC (ejemplo con catálogo):
```powershell
scp -i labsuser.pem mesatech-backend\ms-catalogo\target\ms-catalogo-0.0.1-SNAPSHOT.jar ubuntu@<IP_PUBLICA_CATALOGO>:/tmp/app.jar
```
```bash
sudo mv /tmp/app.jar /opt/mesatech/app.jar && sudo chown mesatech:mesatech /opt/mesatech/app.jar
```

### 8.2 Variables de entorno (`/etc/mesatech/app.env`, permisos 600)

**EC2-Catalogo**
```bash
sudo tee /etc/mesatech/app.env > /dev/null <<'EOF'
DB_URL=jdbc:postgresql://<ENDPOINT_RDS_CATALOGO>:5432/mesatech_catalogo
DB_USER=mesatech
DB_PASSWORD=<password_rds_catalogo>
RABBIT_HOST=<IP_RABBIT>
RABBIT_USER=catalogo_pub
RABBIT_PASSWORD=<CATALOGO_PUB_PASS>
RABBIT_VHOST=mesatech
KAFKA_BOOTSTRAP=<IP_KAFKA>:9092
KAFKA_CONCURRENCY=3
LOG_FILE=/var/log/mesatech/operacion.jsonl
EOF
```

**EC2-Solicitudes**
```bash
sudo tee /etc/mesatech/app.env > /dev/null <<'EOF'
DB_URL=jdbc:postgresql://<ENDPOINT_RDS_SOLICITUDES>:5432/mesatech_solicitudes
DB_USER=mesatech
DB_PASSWORD=<password_rds_solicitudes>
RABBIT_HOST=<IP_RABBIT>
RABBIT_USER=solicitudes_cons
RABBIT_PASSWORD=<SOLICITUDES_CONS_PASS>
RABBIT_VHOST=mesatech
MS_CATALOGO_URL=http://<IP_CATALOGO>:8082
KAFKA_BOOTSTRAP=<IP_KAFKA>:9092
KAFKA_CONCURRENCY=3
KAFKA_DEMORA_MS=0
LOG_FILE=/var/log/mesatech/operacion.jsonl
EOF
```

**EC2-BFF**
```bash
sudo tee /etc/mesatech/app.env > /dev/null <<'EOF'
ENTRA_ISSUER_URI=https://login.microsoftonline.com/<tenant-id>/v2.0
ENTRA_AUDIENCE=<audience de la API, el mismo valor de la EP2>
MS_CATALOGO_URL=http://<IP_CATALOGO>:8082
MS_SOLICITUDES_URL=http://<IP_SOLICITUDES>:8081
EOF
```
En las tres:
```bash
sudo chmod 600 /etc/mesatech/app.env && sudo chown root:root /etc/mesatech/app.env
```

### 8.3 Servicio systemd (igual en las tres EC2; cambie `Description`)
```bash
sudo tee /etc/systemd/system/mesatech.service > /dev/null <<'EOF'
[Unit]
Description=MesaTech ms-catalogo
After=network-online.target
Wants=network-online.target

[Service]
User=mesatech
EnvironmentFile=/etc/mesatech/app.env
ExecStart=/usr/bin/java -Xms256m -Xmx768m -jar /opt/mesatech/app.jar
Restart=on-failure
RestartSec=10
SuccessExitStatus=143

[Install]
WantedBy=multi-user.target
EOF
sudo systemctl daemon-reload
sudo systemctl enable --now mesatech
sudo journalctl -u mesatech -f        # Ctrl+C para salir
```

**Orden de arranque:** RabbitMQ → Kafka → ms-catalogo → ms-solicitudes → BFF.

### 8.4 Comprobaciones internas
```bash
# En EC2-Catalogo
curl -s localhost:8082/actuator/health
# En EC2-Solicitudes
curl -s localhost:8081/actuator/health
curl -s http://<IP_CATALOGO>:8082/api/catalogo/prioridades     # prueba del SG catalogo <- solicitudes
# En EC2-BFF
curl -s localhost:8080/public/hola
curl -s http://<IP_CATALOGO>:8082/api/catalogo/categorias
curl -s http://<IP_SOLICITUDES>:8081/api/solicitudes
```
Al arrancar, en `journalctl` deben aparecer las líneas `partitions assigned: [mesatech.solicitud.creada-0, ...]` de cada listener.

### 8.5 Actualizar un servicio
```bash
sudo systemctl stop mesatech
sudo mv /tmp/app.jar /opt/mesatech/app.jar && sudo chown mesatech:mesatech /opt/mesatech/app.jar
sudo systemctl start mesatech
```

---

## 9. API Gateway (HTTP API)

1. **API Gateway → Create API → HTTP API → Build**.
2. Integration **HTTP**, método **ANY**, URL `http://<EIP_BFF>:8080/{proxy}`. Nombre `mesatech-api`.
3. Rutas:
   - `ANY /{proxy+}` → integración anterior.
   - `GET /public/{proxy+}` → integración `http://<EIP_BFF>:8080/public/{proxy}` (sin autorizador).
4. Stage `$default` con auto-deploy.
5. **Authorization → Create and attach authorizer → JWT**:
   - Identity source `$request.header.Authorization`.
   - Issuer `https://login.microsoftonline.com/<tenant-id>/v2.0`.
   - Audience: el mismo valor de `ENTRA_AUDIENCE`.
   - Adjúntelo **solo** a `ANY /{proxy+}`.
6. **CORS**:
   - Allow-Origin: `https://<dxxxx>.cloudfront.net` (y `http://localhost:5173` para desarrollo).
   - Allow-Headers: `authorization, content-type`.
   - Allow-Methods: `GET, POST, PUT, PATCH, DELETE, OPTIONS`.
   - Max-Age: `300`.
7. Copie la **Invoke URL**.

Pruebas:
```bash
curl -i https://<api-id>.execute-api.us-east-1.amazonaws.com/v1/solicitudes        # 401 sin token (rechazo de acceso)
curl -i https://<api-id>.execute-api.us-east-1.amazonaws.com/public/hola           # 200
```

> El JWT se valida dos veces: en API Gateway (authorizer) y en el BFF (resource server). Los puertos 8081 y 8082 **no** son accesibles desde Internet.

---

## 10. Frontend React en S3 + CloudFront

### 10.1 Build
`src/auth/authConfig.js` ya usa `redirectUri: window.location.origin`, así que el mismo build sirve en local y en CloudFront. Cree `mesatech-frontend/.env.production`:
```
VITE_API_URL=https://<api-id>.execute-api.us-east-1.amazonaws.com
VITE_ENTRA_SPA_CLIENT_ID=<client-id-spa>
```
```powershell
cd mesatech-frontend
npm ci
npm run build          # genera dist/
```

### 10.2 S3
1. **S3 → Create bucket** `mesatech-frontend-<equipo>` en us-east-1, con *Block all public access* **activado**.
2. **Upload** del **contenido** de `dist/` (`index.html`, `assets/`, íconos), no de la carpeta.

### 10.3 CloudFront
1. **CloudFront → Create distribution**. Origin: el bucket S3 (no el endpoint de website).
2. Origin access: **Origin access control (OAC)** → *Create control setting*. Al terminar, **copie la política** que sugiere CloudFront y péguela en *S3 → Bucket → Permissions → Bucket policy*.
3. Viewer protocol policy: **Redirect HTTP to HTTPS**. Default root object: `index.html`.
4. **WAF:** *Do not enable*.
5. Cuando se cree, en **Error pages** agregue respuestas personalizadas para **403 y 404** → `/index.html` con código **200**. Así funcionan las rutas de React Router y el retorno de MSAL.
6. Copie el dominio `https://dxxxx.cloudfront.net`.

### 10.4 Entra ID (único cambio en Azure)
**Microsoft Entra ID → App registrations → app SPA → Authentication → Single-page application → Add URI** con `https://dxxxx.cloudfront.net`. Mantenga `http://localhost:5173` si quiere probar en local.

### 10.5 Publicar cambios del frontend
Vuelva a compilar, suba `dist/` y luego **CloudFront → Invalidations → Create** con `/*`.

---

## 11. Pruebas de aceptación (guion y registro de evidencias)

Para cada prueba anote **entrada, resultado esperado, resultado obtenido y evidencia** (captura, línea de log o consulta SQL). Use datos identificables, por ejemplo títulos como `EP3-ALTA-01`.

Consultas SQL desde la EC2 dueña del RDS (`sudo apt install -y postgresql-client`):
```bash
psql "host=<ENDPOINT_RDS_SOLICITUDES> dbname=mesatech_solicitudes user=mesatech sslmode=require"
```

### 11.1 Continuidad EP2
| # | Entrada | Esperado | Evidencia |
|---|---|---|---|
| C1 | Desde React (CloudFront), login y creación de la categoría `EP3-Redes` | 201; log `Evento confirmado por RabbitMQ` en ms-catalogo | Captura y `journalctl` de catálogo |
| C2 | — | Fila en `categorias_locales` con el mismo eventId | `select * from categorias_locales order by recibida_en desc limit 1;` |
| C3 | Crear una solicitud con `EP3-Redes` | 201 | Captura |
| C4 | `GET /v2/solicitudes/{id}` (y una ruta v1) | 200 | Captura o Network |
| C5 | `curl` sin token a `/v1/solicitudes` | 401 en API Gateway | Salida de curl |
| C6 | Consola EC2 y RDS | 3 EC2 distintas y 2 RDS, cada RDS con su SG | Capturas de consola |

### 11.2 Tres flujos (dos resultados por regla)
| # | Operación (desde React o curl al API Gateway) | Resultado esperado |
|---|---|---|
| F1 | Crear solicitud con prioridad **Alta** | `atencion_solicitud.tipo_atencion = PREFERENTE` |
| F2 | Crear solicitud con prioridad **Media** | `NORMAL` |
| F3 | Avanzar la solicitud F1: `CREADA→ASIGNADA` | `seguimiento_estado.resultado = EN_SEGUIMIENTO`, con anterior y nuevo |
| F4 | Avanzar F1 hasta `EN_PROCESO→RESUELTA` | `SALIO_DE_ATENCION` |
| F5 | Renombrar una prioridad `Media` → `MEDIA ` | `revision_prioridad.resultado = CORRECCION_FORMATO` |
| F6 | Renombrar `MEDIA` → `Moderada` | `REQUIERE_REVISION` |

Para cada fila relacione **eventId → key → partición/offset → decisión → fila RDS → línea de log**:
```bash
# en la EC2 del servicio
tail -n 50 /var/log/mesatech/operacion.jsonl | jq -c '{t:."@timestamp",rol,topico,particion,offset,key,eventId,resultado}'
```
```sql
select id_solicitud, tipo_atencion, prioridad_nombre, event_id, kafka_particion, kafka_offset from atencion_solicitud order by id desc limit 5;
select id_solicitud, estado_anterior, estado_nuevo, resultado, event_id, kafka_particion, kafka_offset from seguimiento_estado order by id desc limit 5;
-- en RDS-catalogo
select id_prioridad, nombre_anterior, nombre_nuevo, resultado, event_id, kafka_particion, kafka_offset from revision_prioridad order by id desc limit 5;
```
También vía API (desde EC2-BFF): `curl http://<IP_SOLICITUDES>:8081/api/seguimiento/solicitudes/<id>` y `curl http://<IP_CATALOGO>:8082/api/catalogo/revisiones`.

### 11.3 Validación (inválido y luego válido con la misma key)
En EC2-Kafka:
```bash
cd ~/kafka
./publicar-json.sh mesatech.solicitud.creada 9001 contratos/solicitud-creada-invalido.json
./publicar-json.sh mesatech.solicitud.creada 9001 contratos/solicitud-creada-valido.json
./publicar-json.sh mesatech.solicitud.estado 9001 contratos/solicitud-estado-invalido.json
./publicar-json.sh mesatech.solicitud.estado 9001 contratos/solicitud-estado-valido.json
./publicar-json.sh mesatech.prioridad.renombrada 1 contratos/prioridad-renombrada-invalido.json
./publicar-json.sh mesatech.prioridad.renombrada 1 contratos/prioridad-renombrada-valido.json
```
Evidencias:
- **Log** (EC2 del servicio):
  ```bash
  grep RECHAZADO /var/log/mesatech/operacion.jsonl | jq -c '{eventId,topico,particion,offset,key,campo,motivo}'
  ```
  Muestra, por ejemplo, `campo=prioridadNivel motivo="prioridadNivel debe estar entre 1 y 10"`.
- **Sin efecto de negocio:**
  ```sql
  select count(*) from atencion_solicitud where event_id='6f1c2a10-4b7e-4d2a-9c11-0a1b2c3d4e02';
  ```
  Debe dar 0. Con el `eventId` del válido (`...e01`) debe dar 1.
- **Destino del rechazo:**
  ```bash
  docker exec kafka kafka-console-consumer --bootstrap-server localhost:29092 --topic mesatech.rechazos --from-beginning --property print.key=true --property print.partition=true --property print.headers=true --timeout-ms 5000
  ```
- El inválido y el válido tienen la **misma key**, así que caen en la **misma partición**, y el offset del válido es mayor.

### 11.4 Particiones, asignaciones y orden
```bash
cd ~/kafka
./ver-asignaciones.sh
```
Con `KAFKA_CONCURRENCY=3`, cada grupo muestra **3 miembros (consumer-id) con una partición cada uno**. Cree varias solicitudes (entidades distintas) para ver actividad en p0, p1 y p2.

**Orden por key:** filtre dos cambios sucesivos de la misma solicitud:
```bash
jq -c 'select(.topico=="mesatech.solicitud.estado" and .key=="<id>" and .rol=="consumidor") | {t:."@timestamp",particion,offset,resultado}' /var/log/mesatech/operacion.jsonl
```
Debe mostrar la misma partición y offsets crecientes. Lo mismo se ve en Kafka UI → Topics → Messages.

### 11.5 Incidente de consumer lag (en `mesatech.solicitud.creada`)
Los otros dos tópicos siguen operando mientras tanto (haga cambios de estado o renombres desde React durante la prueba).

1. **Simular un consumidor lento.** En EC2-Solicitudes, ponga `KAFKA_DEMORA_MS=200` en `/etc/mesatech/app.env` y `KAFKA_CONCURRENCY=1`, y luego ejecute `sudo systemctl restart mesatech`.
   **Espere ~45 s** y confirme con `./ver-asignaciones.sh` que el grupo tiene solo los miembros nuevos. Los consumidores del proceso anterior quedan en el grupo hasta que vence su sesión (`session.timeout.ms` = 45 s) y, si mide antes, el rebalanceo infla el tiempo de recuperación.
2. **Antes:** en EC2-Kafka, ejecute `./medir-lag.sh grp-atencion-solicitudes 5 | tee lag-c1.txt`. El lag debe ser 0 en p0, p1 y p2.
3. **Acumulación:** en otra terminal, ejecute `./publicar-lote.sh 300 20000`. El lag sube y se ve en qué partición se acumula.
4. **Recuperación:** espere hasta que `TOTAL LAG = 0`. Anote la hora.
5. Repita con **`KAFKA_CONCURRENCY=3`** (misma demora y mismo lote `./publicar-lote.sh 300 20000`, porque la distribución de keys es idéntica) y guarde la salida en `lag-c3.txt`.

Tabla a completar (por grupo y partición):

| Concurrencia | Momento | Hora UTC | Partición | CURRENT-OFFSET | LOG-END-OFFSET | LAG | Total grupo |
|---|---|---|---|---|---|---|---|
| 1 | antes | | 0/1/2 | | | | |
| 1 | pendientes | | 0/1/2 | | | | |
| 1 | recuperado | | 0/1/2 | | | | |
| 3 | antes / pendientes / recuperado | | | | | | |

| Concurrencia | Volumen | Asignación (miembros → particiones) | Tiempo de recuperación | Tasa de lectura (eventos/s = volumen / tiempo) |
|---|---|---|---|---|
| 1 | 300 | 1 miembro → p0, p1, p2 | | |
| 3 | 300 | 3 miembros → 1 partición c/u | | |

**Referencia (prueba local con Docker, mismo código, lote de 300, demora 200 ms):**

| Concurrencia | Asignación | Lag por partición al publicar (p0 / p1 / p2) | Lag total | Recuperación | Tasa |
|---|---|---|---|---|---|
| 1 | 1 miembro → p0, p1, p2 | 120 / 100 / 74 | 294 | 64 s | 4,7 ev/s |
| 3 | 3 miembros → 1 partición c/u | 113 / 93 / 73 | 279 | 27 s | 11,1 ev/s |

Filas en `atencion_solicitud` para las solicitudes 20000–20029: +300 por lote (1/3 PREFERENTE), y ningún `RECHAZADO` nuevo durante el lote. Sus números en AWS serán parecidos; deben registrar los propios.

**Interpretación esperada:**
- Con concurrencia 1, un solo hilo procesa las tres particiones en serie, así que la tasa queda limitada por la demora por evento (≈ 1000/200 = 5 ev/s).
- Con concurrencia 3, las particiones se procesan en paralelo y el tiempo de recuperación queda limitado por la **partición más cargada** (p0 recibe ~120 de 300 eventos por cómo caen las 30 keys: 120 × 200 ms ≈ 24 s). Por eso la mejora es ≈2,4x y no 3x exacto.
- El lag por partición refleja cuántas keys cayeron en cada una.

**Contraste con RDS y log:**
- `select count(*) from atencion_solicitud where id_solicitud between 20000 and 20029;` crece hasta el volumen publicado.
- `grep -c RECHAZADO operacion.jsonl` no cambia, porque el lote es válido.

**Si el lag de una partición sigue alto, el operador revisa:**
1. `ver-asignaciones.sh`: ¿la partición tiene un miembro asignado?
2. `journalctl -u mesatech`: errores, `REINTENTO` en bucle o rebalanceos.
3. ¿Hay una key "caliente" que concentra los eventos en una sola partición?
4. La latencia de RDS, porque los reintentos de 1 s × 3 frenan el consumo.
5. `max.poll.records` frente a `max.poll.interval.ms`.

Al terminar, vuelva a `KAFKA_DEMORA_MS=0`.

### 11.6 Operación y logs
- **Exportar el artefacto:**
  ```bash
  cat /var/log/mesatech/operacion.jsonl > ~/operacion-solicitudes.jsonl
  ```
  Haga lo mismo en catálogo, combine ambos archivos en `operacion.jsonl` y descárguelo con `scp`.
- **Reconstruir un caso por eventId:**
  ```bash
  ~/buscar-evento.sh <eventId>       # copie kafka/buscar-evento.sh a la EC2 del servicio
  ```
  Muestra el envío del productor (`ENVIADO`, partición y offset) y el consumo (`PREFERENTE` / `RECHAZADO` con campo y motivo). Complete con la fila en RDS usando `where event_id='<eventId>'`.

---

## 12. Reinicio del Learner Lab y costos

- Al reiniciar el laboratorio, las EC2 y RDS se detienen y vuelven a arrancar. Las **IPs privadas, el Elastic IP y los endpoints RDS no cambian**; las IPs públicas sí (actualícelas en SSH y Kafka UI).
- Los servicios systemd y los contenedores (`restart: unless-stopped`) arrancan solos. Si un microservicio partió antes que RabbitMQ o Kafka, ejecute `sudo systemctl restart mesatech`.
- Compruebe que todo está arriba:
  ```bash
  docker compose ps
  systemctl status mesatech
  ./ver-asignaciones.sh
  ```
- Al terminar, use **End Lab**. Libere el Elastic IP si no lo va a usar, porque se cobra mientras esté sin asociar.

---

## 13. Entregables (checklist)

- [ ] Commit evaluado (`git rev-parse HEAD`)
- [ ] 6 JSON en `kafka/contratos/`
- [ ] Configuración de tópicos y grupos: `kafka/docker-compose.yml`, `kafka/crear-topicos.sh`, `KafkaTopicos.java`, `application.yml`
- [ ] Este documento con las tablas 0.3 y 11.x completas y las capturas
- [ ] `operacion.jsonl` exportado de una ejecución real
- [ ] Salidas `lag-c1.txt` y `lag-c3.txt`, y salida de `ver-asignaciones.sh`
