# MesaTech Cloud - Backend

Backend del caso de negocio MesaTech Cloud (DSY1107 - EP1). Arquitectura de microservicios: **BFF** + **MS-Catalogo** + **MS-Solicitudes**, con autenticación Microsoft Entra ID validada en el BFF (y, en producción, también en AWS API Gateway).

## Estado actual

| Componente | Estado | Puerto |
|---|---|---|
| MS-Catalogo | ✅ Completo (CRUD Categoría/Prioridad) | 8082 |
| MS-Solicitudes | ✅ Completo (CRUD + regla de estados + historial + obtener por ID) | 8081 |
| BFF | ✅ Completo (seguridad, roles, v1, v2) | 8080 |
| Autenticación Entra ID (BFF) | ✅ Completo, probado con roles reales | - |
| Autorización por rol (Cliente/Operador/Administrador) | ✅ Completo y probado | - |
| Versionamiento v1 / v2 | ✅ Completo | - |
| Validación de entrada (Bean Validation + manejo global de errores) | ✅ Completo en BFF, MS-Catalogo y MS-Solicitudes | - |
| Documentación interactiva (Swagger / OpenAPI) | ✅ Completo en el BFF (`/swagger-ui/index.html`) | - |
| AWS API Gateway | ⏳ Pendiente | - |
| Despliegue en EC2 | ⏳ Pendiente | - |
| Persistencia en RDS | ⏳ Pendiente (Postgres local por ahora) | - |

## Requisitos

- Java 21
- Maven
- Docker + Docker Compose (para Postgres local)
- Cuenta en Microsoft Entra ID con la app `api-mesatech-cloud` registrada (App Roles: `CLIENTE`, `OPERADOR`, `ADMINISTRADOR`)

> Nota: si tienes una instalación nativa de Postgres en tu equipo, los contenedores de este proyecto usan puertos no estándar (`5433`, `5434`) para evitar conflicto.

## Estructura del repositorio

```
mesatech-backend/
├── docker-compose.yml       # Postgres para ambos microservicios
├── ms-catalogo/             # Gestión de categorías y prioridades
├── ms-solicitudes/          # Gestión de solicitudes de soporte
└── bff/                     # Backend for Frontend (seguridad + orquestación)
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

En AWS RDS, ambas bases de datos vivirán en la **misma instancia**, solo cambia el nombre lógico de la base - no se requiere una instancia RDS por microservicio.

## Levantar los microservicios y el BFF

Cada uno es un proyecto Maven independiente. Desde el IDE, correr la clase `*Application.java` de cada uno, o por terminal:

```bash
cd ms-catalogo && mvn spring-boot:run
cd ms-solicitudes && mvn spring-boot:run
cd bff && mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Los tres pueden correr simultáneamente sin conflicto (puertos distintos). El BFF requiere el perfil `local` activo (ver sección "Configuración de Entra ID" más abajo).

## MS-Catalogo - API interna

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

## MS-Solicitudes - API interna

Base: `http://localhost:8081/api/solicitudes`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/` | Listar todas las solicitudes |
| GET | `/mias?usuario=` | Solicitudes de un usuario |
| GET | `/{id}` | Obtener una solicitud por ID |
| POST | `/` | Crear solicitud |
| PATCH | `/{id}/estado` | Cambiar estado |
| GET | `/{id}/historial` | Historial de cambios de estado |

### Regla de negocio - flujo de estados

```
CREADA → ASIGNADA → EN_PROCESO → RESUELTA → CERRADA
```

- Solo se permite avanzar un paso a la vez en el flujo normal.
- `CANCELADA` se permite desde cualquier estado no terminal.
- `CERRADA` y `CANCELADA` son estados terminales: no admiten más cambios.
- No se puede pasar a `RESUELTA` sin haber estado antes en `EN_PROCESO`.

> Los microservicios **no validan JWT**. Confían en que solo el BFF los llama (aislamiento de red al desplegarse en la misma instancia EC2). Los campos `usuarioSolicitante*` que reciben vienen ya resueltos por el BFF a partir del JWT, nunca directamente del cliente final.

## BFF - API pública (la que consumirá el frontend vía API Gateway)

Base: `http://localhost:8080`

### v1 - Solicitudes (`/v1/solicitudes`)

| Método | Ruta | Roles permitidos |
|---|---|---|
| POST | `/` | CLIENTE, OPERADOR, ADMINISTRADOR |
| GET | `/mias` | CLIENTE, OPERADOR, ADMINISTRADOR |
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

### Documentación interactiva (Swagger)

Con el BFF corriendo: `http://localhost:8080/swagger-ui/index.html`. Botón **Authorize** para pegar el access token (sin el prefijo `Bearer`, Swagger lo agrega) y probar los endpoints protegidos directamente desde el navegador.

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

El BFF expone su propio `CorsConfigurationSource` (mientras no exista API Gateway, que es donde debería vivir el CORS "real" en producción). El origen permitido es configurable sin tocar código vía `mesatech.cors.allowed-origins` / variable de entorno `CORS_ALLOWED_ORIGINS` (default: `http://localhost:5173`, el puerto fijo de Vite para el frontend).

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

- **Sin validación JWT en los microservicios**: la autenticación/autorización se resuelve en API Gateway (JWT Authorizer, pendiente) y en el BFF (Spring Security OAuth2 Resource Server, implementado).
- **CORS**: hoy vive en el BFF (ver sección anterior); en producción, con API Gateway desplegado, ese debería ser el único punto que el navegador (React) toque directamente.
- **Sin FK entre microservicios**: `categoriaId` y `prioridadId` en `Solicitud` son referencias simples (Long), no relaciones JPA, porque cada entidad vive en una base de datos distinta.
- **Historial de estados**: registrado en tabla separada (`historial_estado`), consumido por el endpoint v2 del BFF.
- **RestClient, no WebClient**: el BFF usa `RestClient` (sincrónico, sin WebFlux) para llamar a los microservicios - mantiene la app como un Spring MVC tradicional.
- **Configuración externalizada**: todos los datos de conexión (BD, Entra ID, CORS) usan `${VARIABLE:default}`, listos para sobrescribirse con variables de entorno reales al desplegar en EC2/RDS, sin tocar código.
- **Validación de entrada**: los DTOs del BFF (`SolicitudRequest`, `CambioEstadoRequest`, `CategoriaRequest`, `PrioridadRequest`) usan Bean Validation (`@NotBlank`/`@NotNull`) y un `GlobalExceptionHandler` propio devuelve 400 con detalle por campo si falta algo, en vez de un 500 genérico. También reenvía tal cual el status/mensaje de error cuando el problema viene de un microservicio (ej. transición de estado inválida), para no perder el detalle real del error.
- **Errores del microservicio se muestran "en crudo" al usuario final**: el mensaje de la excepción de negocio (ej. `"[SolicitudService.validarTransicion] No se puede pasar a RESUELTA."`) llega tal cual hasta la UI. Pendiente de limpiar (ver más abajo).

## Pendiente

1. AWS API Gateway: HTTP API, rutas, JWT Authorizer, CORS, versionamiento a nivel de Gateway, integración hacia el BFF.
2. Migrar persistencia de Postgres local a RDS.
3. Desplegar BFF + ambos microservicios en EC2.
4. Limpiar el prefijo `[Clase.metodo]` de los mensajes de excepción de negocio antes de que lleguen al frontend (hoy se ven mensajes técnicos en vez de texto amigable).
5. Documentar sistemáticamente las pruebas mínimas obligatorias (sección 11 de la pauta) con evidencia/capturas.
6. Diagrama breve de la arquitectura de la solución (entregable de la pauta, aún no creado).