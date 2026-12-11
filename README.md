# Gestión de Eventos — API REST con Seguridad JWT

API REST en Spring Boot 4.0.5 (Java 25 y Gradle) para gestionar eventos, organizadores y participantes, protegida con autenticación JWT, control de acceso por roles y CORS para consumirla desde un cliente Angular.

## 1. Arrancar la aplicación y tests

Desde la raíz del proyecto (`GestionEventos`), usando el wrapper incluido:

```bash
bash gradlew test
bash gradlew bootRun --args='--spring.profiles.active=dev'
```

- El perfil `dev` usa H2 en memoria y carga datos de ejemplo mediante `DataInitializer`, incluyendo dos usuarios de prueba (uno con rol `ORGANIZADOR` y otro con rol `PARTICIPANTE`).
- El perfil `prod` mantiene `spring.jpa.hibernate.ddl-auto=none` y `spring.sql.init.mode=never`.

## 2. Seguridad aplicada y CORS

- **Autenticación**: stateless con tokens JWT firmados (`HS256` con `jjwt 0.12.5`) que incluyen `sub`, `roles`, `jti`, `iat` y `exp`. Las contraseñas se almacenan cifradas con `BCrypt`.
- **Logout**: se mantiene una lista en memoria de `jti` revocados (`TokenBlacklistService`) hasta que expira el token; el filtro `JwtAuthenticationFilter` rechaza cualquier token revocado o caducado.
- **CORS**: configurado en `SecurityConfig` (`corsConfigurationSource`) usando la propiedad `app.cors.allowed-origins` de `application.properties` (por defecto `http://localhost:4200`). Permite los métodos `GET, POST, PUT, DELETE, PATCH, OPTIONS` y las cabeceras `Authorization` y `Content-Type`.

## 3. Roles y rutas

Roles disponibles: `PARTICIPANTE` (por defecto al registrarse) y `ORGANIZADOR`.

| Ruta / Método | Acceso |
|---------------|--------|
| `POST /auth/register`, `POST /auth/login` | Público |
| `OPTIONS /**`, `/api-docs/**`, `/h2-console/**` | Público |
| `GET /auth/me`, `POST /auth/logout` | Autenticado |
| `GET /api/v1/eventos/**`, `GET /api/v1/organizadores/**` | Autenticado (`PARTICIPANTE` u `ORGANIZADOR`) |
| `POST`, `PUT`, `DELETE` en `/api/v1/eventos/**` y `/api/v1/organizadores/**` | Solo `ORGANIZADOR` |
| `/api/v1/participantes/**` | Autenticado |

Para las rutas protegidas hay que enviar la cabecera:

```http
Authorization: Bearer <token>
```

## 4. Endpoints de autenticación

### `POST /auth/register`
Registra un usuario (si se omite `rol`, se asigna `PARTICIPANTE`).

```json
{
  "username": "usuario_demo",
  "email": "usuario@ejemplo.local",
  "password": "<password>",
  "rol": "PARTICIPANTE"
}
```

Respuesta (`201 Created`):

```json
{
  "token": "<jwt>",
  "tokenType": "Bearer",
  "username": "usuario_demo",
  "rol": "PARTICIPANTE"
}
```

### `POST /auth/login`
Inicia sesión y devuelve el token JWT.

```json
{
  "username": "usuario_demo",
  "password": "<password>"
}
```

Respuesta (`200 OK`): mismo formato `AuthResponseDTO`.

### `GET /auth/me`
Requiere `Authorization: Bearer <token>`. Devuelve el perfil sin contraseña (`200 OK`):

```json
{
  "id": 1,
  "username": "usuario_demo",
  "email": "usuario@ejemplo.local",
  "rol": "PARTICIPANTE"
}
```

### `POST /auth/logout`
Requiere `Authorization: Bearer <token>`. Revoca el `jti` del token en memoria y responde `204 No Content`.

## 5. Persistencia (Flyway) y contrato OpenAPI

- **Migraciones**: en `src/main/resources/db/migration/` (`V1__esquema_inicial.sql` y `V2__tabla_usuarios.sql`). En `dev` y `test` Hibernate usa `ddl-auto=validate` y en `prod` usa `ddl-auto=none`.
- **Contrato OpenAPI**: versionado en `src/main/resources/static/api-docs/gestioneventos-v1.yaml` y contrastado con pruebas MockMvc en `AuthSeguridadIntegrationTest`.

## 6. Evidencias

En la carpeta `evidencias/` se incluyen capturas de pruebas en local (`dev`):
- `evidencias/evidencia-01-login-me-crud.png`: login de `ORGANIZADOR`, `GET /auth/me` y `POST /api/v1/eventos` (`201 Created`).
- `evidencias/evidencia-02-participante-403.png`: login de `PARTICIPANTE` e intento de `POST /api/v1/eventos` (`403 Forbidden`).

## 7. Uso de IA

Se ha utilizado IA (Gemini) únicamente como guía de consulta y soporte para resolver dudas sobre Spring Security, configuración de JWT/CORS, Flyway y depuración de pruebas.
