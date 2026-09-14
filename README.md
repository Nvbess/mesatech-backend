# MesaTech Cloud — Backend

Backend del caso de negocio MesaTech Cloud (DSY1107 - EP1). Arquitectura de microservicios: **BFF** + **MS-Catalogo** + **MS-Solicitudes**, con autenticación Microsoft Entra ID validada en AWS API Gateway y en el BFF.

## Estado actual

| Componente | Estado | Puerto |
|---|---|---|
| MS-Catalogo | ✅ Completo (CRUD Categoría/Prioridad) | 8082 |
| MS-Solicitudes | ✅ Completo (CRUD + regla de estados + historial) | 8081 |
| BFF | ⏳ Pendiente | 8080 |
| Integración Entra ID / API Gateway | ⏳ Pendiente | — |

## Requisitos

- Java 21
- Maven
- Docker + Docker Compose (para Postgres local)

> Nota: si tienes una instalación nativa de Postgres en tu equipo, los contenedores de este proyecto usan puertos no estándar (`5433`, `5434`) para evitar conflicto.

## Estructura del repositorio

```
mesatech-cloud/
├── docker-compose.yml       # Postgres para ambos microservicios
├── ms-catalogo/             # Gestión de categorías y prioridades
└── ms-solicitudes/          # Gestión de solicitudes de soporte
```

## Levantar las bases de datos

```bash
docker compose up -d
```

Esto levanta dos contenedores Postgres independientes:

| Contenedor | Base de datos | Puerto host | Usuario / Password |
|---|---|---|---|
| mesatech-postgres-catalogo | mesatech_catalogo | 5433 | mesatech / mesatech |
| mesatech-postgres-solicitudes | mesatech_solicitudes | 5434 | mesatech / mesatech |

En AWS RDS, ambas bases de datos vivirán en la **misma instancia**, solo cambia el nombre lógico de la base — no se requiere una instancia RDS por microservicio.

## Levantar los microservicios

Cada uno es un proyecto Maven independiente. Desde el IDE, correr la clase `*Application.java` de cada uno, o por terminal:

```bash
cd ms-catalogo
mvn spring-boot:run
```

```bash
cd ms-solicitudes
mvn spring-boot:run
```

Ambos pueden correr simultáneamente sin conflicto (puertos distintos).

## MS-Catalogo — API

Base: `http://localhost:8082/api/catalogo`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/categorias` | Listar categorías |
| POST | `/categorias` | Crear categoría |
| PUT | `/categorias/{id}` | Actualizar categoría |
| DELETE | `/categorias/{id}` | Eliminar categoría |
| GET | `/prioridades` | Listar prioridades |
| POST | `/prioridades` | Crear prioridad |
| PUT | `/prioridades/{id}` | Actualizar prioridad |
| DELETE | `/prioridades/{id}` | Eliminar prioridad |

Ejemplo body `POST /categorias`:
```json
{ "nombre": "Hardware", "activo": true }
```

Ejemplo body `POST /prioridades`:
```json
{ "nombre": "Alta", "nivel": 3, "activo": true }
```

## MS-Solicitudes — API

Base: `http://localhost:8081/api/solicitudes`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/` | Listar todas las solicitudes |
| GET | `/mias?usuario=` | Solicitudes de un usuario |
| POST | `/` | Crear solicitud |
| PATCH | `/{id}/estado` | Cambiar estado |
| GET | `/{id}/historial` | Historial de cambios de estado |

Ejemplo body `POST /`:
```json
{
  "titulo": "Impresora no conecta",
  "descripcion": "No imprime desde ayer",
  "categoriaId": 1,
  "prioridadId": 2,
  "usuarioSolicitante": "julio@mesatech.cl",
  "usuarioSolicitanteOid": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "usuarioSolicitanteNombre": "Julio Orellana"
}
```

Ejemplo body `PATCH /{id}/estado`:
```json
{ "estado": "ASIGNADA" }
```

### Regla de negocio — flujo de estados

```
CREADA → ASIGNADA → EN_PROCESO → RESUELTA → CERRADA
```

- Solo se permite avanzar un paso a la vez en el flujo normal.
- `CANCELADA` se permite desde cualquier estado no terminal.
- `CERRADA` y `CANCELADA` son estados terminales: no admiten más cambios.
- No se puede pasar a `RESUELTA` sin haber estado antes en `EN_PROCESO`.

> Nota sobre `usuarioSolicitante*`: estos campos serán completados por el BFF a partir de los claims del JWT validado (Entra ID), no por el cliente final. El microservicio no valida JWT — confía en que solo el BFF puede llamarlo (aislamiento de red en EC2).

## Notas de diseño

- **Sin validación JWT en los microservicios**: la autenticación/autorización se resuelve en API Gateway (JWT Authorizer) y en el BFF (Spring Security OAuth2 Resource Server). Los microservicios dependen del aislamiento de red al desplegarse junto al BFF en la misma instancia EC2.
- **CORS**: se configura únicamente en AWS API Gateway, ya que es el único punto que el navegador (React) toca directamente.
- **Sin FK entre microservicios**: `categoriaId` y `prioridadId` en `Solicitud` son referencias simples (Long), no relaciones JPA, porque cada entidad vive en una base de datos distinta.
- **Historial de estados**: registrado en tabla separada (`historial_estado`), pensado para sustentar el endpoint `v2` del BFF (detalle de solicitud con historial incluido).

## Pendiente (próximas fases)

1. BFF — esqueleto + Security Config (Resource Server, mapeo de roles desde claim `roles`).
2. BFF — endpoints v1 (proxy hacia ambos microservicios vía WebClient).
3. BFF — endpoint v2 (detalle de solicitud con historial).
4. Manejo global de excepciones (`@RestControllerAdvice`) en ambos microservicios.
5. Despliegue en EC2 + configuración RDS.
