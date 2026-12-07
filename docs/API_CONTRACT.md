
# Contrato de API — SAGO Minutas (Fase 2)

Documento legible para los clientes (Android en Fase 3, panel web en Fase 6).
La **fuente de verdad** es `backend/openapi.yaml`; este archivo es su resumen en prosa.
Si hay diferencia, prevalece `openapi.yaml`.

Estado: **Fase 2 cerrada** — identidad, minutas, clientes, usuarios y métricas.
Reglas de Firestore/Storage e índices desplegados, migración aplicada, QA newman en producción
(2026-11-30/12-01) y `ADMIN_EMAILS=qa@sagominutas.test` configurado en Render.

## 1. URL base

| Entorno              | Base                              |
| -------------------- | --------------------------------- |
| Local                | `http://localhost:3000`         |
| Producción (Render) | `https://sago-api.onrender.com` |

Prefijo de la API: `/api/v1`. El health check **no** lleva prefijo.

> El plan gratuito de Render duerme tras ~15 min sin tráfico; la primera petición puede tardar ~50 s.

## 2. Autenticación

El backend solo acepta un **Firebase ID token**, obtenido en el cliente con
`FirebaseAuth.currentUser.getIdToken()`. **No** es el `idToken` crudo de Google ni la Web API key
(`AIza...`).

En las rutas protegidas:

```http
Authorization: Bearer <Firebase ID token>
```

`POST /auth/google` no necesita ese header: recibe el token en el body.

## 3. Endpoints

| Método | Ruta | Auth | Rol | Descripción |
| --- | --- | --- | --- | --- |
| GET | `/health` | no | — | Estado del proceso (no consulta Firebase) |
| POST | `/api/v1/auth/google` | no | - | Verifica el token y vincula el perfil; no crea cuentas nuevas |
| GET | `/api/v1/auth/me` | Bearer | cualquiera | Perfil del `uid` del token |
| GET | `/api/v1/minutas` | Bearer | cualquiera | Lista con filtros, orden y paginación |
| POST | `/api/v1/minutas` | Bearer | operador/gerente | Crea una minuta |
| GET | `/api/v1/minutas/{id}` | Bearer | cualquiera | Obtiene una minuta |
| PATCH | `/api/v1/minutas/{id}/estatus` | Bearer | gerente | Cambia `Pendiente → Autorizado/Rechazado` |
| POST | `/api/v1/minutas/{id}/foto` | Bearer | operador/gerente | Sube la foto a Storage |
| POST | `/api/v1/minutas/{id}/resumen` | Bearer | operador/gerente | Resumen con Gemini (cache, `502 AI_UNAVAILABLE`) |
| DELETE | `/api/v1/minutas/{id}` | Bearer | gerente | Borra la minuta y su foto de Storage |
| GET | `/api/v1/clientes` | Bearer | cualquiera | Lista clientes activos |
| POST | `/api/v1/clientes` | Bearer | gerente | Crea un cliente |
| GET | `/api/v1/clientes/{id}` | Bearer | cualquiera | Obtiene un cliente |
| PATCH | `/api/v1/clientes/{id}` | Bearer | gerente | Actualiza un cliente |
| DELETE | `/api/v1/clientes/{id}` | Bearer | gerente | Baja lógica (`activo: false`) |
| GET | `/api/v1/usuarios` | Bearer | gerente | Lista usuarios activos |
| POST | `/api/v1/usuarios` | Bearer | gerente | Crea un usuario de catálogo |
| DELETE | `/api/v1/usuarios/{uid}` | Bearer | gerente | Baja lógica (`activo: false`) |
| GET | `/api/v1/metricas/resumen` | Bearer | gerente | Totales por estatus, cliente y día |
| GET | `/api/v1/eventos` | Bearer | gerente | Eventos de minutas publicados por RabbitMQ |

Hay **17 endpoints de negocio** además de `health` y los dos de autenticación: 14 de la Fase 2 más
`POST /minutas/{id}/resumen`, `DELETE /minutas/{id}` y `GET /eventos` de las fases 5 y 6. El detalle
de cada uno (schemas, códigos y ejemplos) está en `backend/openapi.yaml`.

Cualquier otra ruta responde `404 NOT_FOUND`.

### 3.1 GET /health

Respuesta `200`:

```json
{ "status": "ok", "uptime": 123.45, "timestamp": "2026-11-29T18:00:00.000Z" }
```

### 3.2 POST /api/v1/auth/google

Request:

```http
POST /api/v1/auth/google
Content-Type: application/json

{ "idToken": "eyJhbGciOiJSUzI1NiIs..." }
```

Respuesta `200`:

```json
{
  "usuario": {
    "uid": "e2MGLgZn4ONOqjM6PP25rBz6Fjm1",
    "nombre": "Hugo Ponce",
    "email": "qa@sagominutas.test",
    "rol": "gerente",
    "activo": true,
    "proveedor": "google",
    "fechaAlta": "2026-11-19T02:45:55.896Z",
    "ultimoAcceso": "2026-11-19T02:45:55.896Z"
  }
}
```

Errores propios: `400` (body inválido), `401` (token inválido/expirado/sin email),
`403 USUARIO_NO_REGISTRADO` (el correo no está dado de alta), `403 FORBIDDEN`
(usuario inactivo), `413` (body grande), `500`.

**Seguridad (Fase 6):** ya no hay auto-registro. Solo entran los correos que un gerente creó
con `POST /api/v1/usuarios` (el perfil provisional se vincula al uid real de Google en el
primer login) y los de `ADMIN_EMAILS`. Cualquier otra cuenta de Google recibe
`403 USUARIO_NO_REGISTRADO` sin escribir nada. `PERMITIR_AUTO_REGISTRO=true` (solo demos)
restaura el comportamiento antiguo de crear un `operador` al vuelo.

### 3.3 GET /api/v1/auth/me

Request:

```http
GET /api/v1/auth/me
Authorization: Bearer <Firebase ID token>
```

Respuesta `200`: el mismo objeto `{ "usuario": { ... } }`. **No escribe** en Firestore.

Errores propios: `401` (token ausente/inválido), `403` (inactivo),
`404` (no existe `usuarios/{uid}`), `500`.

## 4. Minutas

**Autorización por autor (Fase 6):** un `operador` solo lista, consulta, fotografía y resume
sus propias minutas (se comparan `creadoPor`, `vendedorId` y, para documentos legacy, el
nombre del vendedor sin acentos ni mayúsculas). Si pide una minuta de otro recibe
`404 NOT_FOUND` para no revelar que existe. El `gerente` ve y administra todas. Al crear, el
operador no puede suplantar a otro vendedor: la API usa el nombre y uid de su perfil.

### 4.1 GET /api/v1/minutas

Parámetros de consulta:

| Parámetro | Tipo | Default | Notas |
| --- | --- | --- | --- |
| `page` | entero 1..100000 | `1` | Página solicitada |
| `limit` | entero 1..100 | `20` | Tamaño de página |
| `estatus` | `Pendiente`/`Autorizado`/`Rechazado` | — | Filtro exacto |
| `cliente` | string | — | Búsqueda case-insensitive |
| `vendedor` | string | — | Búsqueda case-insensitive. **Ignorado para un operador:** la API siempre lo limita a sus minutas |
| `fechaDesde` | `yyyy-mm-dd` o `dd/mm/yyyy` | — | Incluyente |
| `fechaHasta` | `yyyy-mm-dd` o `dd/mm/yyyy` | — | Incluyente |
| `orderBy` | `fecha`/`hora`/`estatus` | `fecha` | Campo de orden |
| `order` | `asc`/`desc` | `desc` | Dirección |

Respuesta `200`:

```json
{
  "items": [
    {
      "id": "min-001",
      "cliente": "Acme",
      "vendedor": "Juan Perez",
      "clienteId": "cli-1",
      "clienteNombre": "Acme",
      "vendedorId": "usr-1",
      "vendedorNombre": "Juan Perez",
      "fecha": "24/11/2026",
      "fechaISO": "2026-11-24",
      "hora": "09:30:00",
      "detalles": "Revision de llantas",
      "actividades": {
        "talachear": true,
        "semaforear": false,
        "recolectarDesecho": false,
        "recolectarRenovado": false
      },
      "estatus": "Pendiente",
      "fotoUrl": null,
      "ubicacion": { "latitud": 19.43, "longitud": -99.13, "texto": "CDMX" },
      "createdAt": "2026-11-24T15:30:00.000Z",
      "updatedAt": "2026-11-24T15:30:00.000Z"
    }
  ],
  "meta": { "page": 1, "limit": 20, "total": 1, "totalPages": 1 }
}
```

### 4.2 POST /api/v1/minutas

Roles: operador o gerente.

Request mínimo:

```json
{
  "cliente": "Acme",
  "vendedor": "Juan Perez",
  "fecha": "2026-11-24",
  "hora": "09:30"
}
```

Campos opcionales: `clienteId`, `vendedorId`, `detalles` (máx. 2000), `actividades`,
`latitud` (-90..90), `longitud` (-180..180), `ubicacionTexto` (máx. 300).

La entrada acepta `fecha` en `yyyy-mm-dd` o `dd/mm/yyyy` y `hora` en `HH:mm` o `HH:mm:ss`.
La respuesta normaliza `fecha` a `dd/mm/yyyy` (campo legacy), expone la versión ISO en `fechaISO`
y normaliza `hora` a `HH:mm:ss`.

Respuesta `201`: `{ "minuta": { ... } }` con `estatus: "Pendiente"`.

### 4.3 GET /api/v1/minutas/{id}

Respuesta `200`: `{ "minuta": { ... } }`. Si no existe: `404 NOT_FOUND`.

### 4.4 PATCH /api/v1/minutas/{id}/estatus

Solo gerente.

```json
{ "estatus": "Autorizado" }
```

- `200`: `{ "minuta": { ... } }` con el nuevo estatus.
- `400 VALIDATION_ERROR`: el body no trae `Autorizado`/`Rechazado`.
- `409 CONFLICT`: la minuta no está en `Pendiente` o la transición no es válida.
- `404 NOT_FOUND`: la minuta no existe.

### 4.5 POST /api/v1/minutas/{id}/foto

Roles: operador o gerente. `multipart/form-data` con el campo **`foto`**.

- Formatos: `jpg`, `jpeg`, `png`, `webp`, `gif`, `bmp`, `heic`, `heif`.
- Tamaño máximo: **5 MB**.
- SVG y tipos no raster: `415 UNSUPPORTED_MEDIA_TYPE`.
- Sin archivo: `400 VALIDATION_ERROR`.
- Archivo demasiado grande: `413 PAYLOAD_TOO_LARGE`.

Respuesta `200`: `{ "minuta": { ..., "fotoUrl": "https://..." } }`.

## 5. Clientes

### 5.1 GET /api/v1/clientes

Cualquier usuario autenticado. Devuelve solo clientes con `activo: true`.

```json
{
  "clientes": [
    {
      "id": "cli-1",
      "nombre": "Acme",
      "direccion": "CDMX",
      "contacto": "Juan Perez",
      "telefono": "5555555555",
      "activo": true,
      "nombreEmpresa": "Acme",
      "ciudad": "CDMX",
      "contactoPrincipal": "Juan Perez",
      "unidadesTotales": 12,
      "fechaRegistro": "2026-11-24T15:30:00.000Z",
      "createdAt": "2026-11-24T15:30:00.000Z",
      "updatedAt": "2026-11-24T15:30:00.000Z"
    }
  ]
}
```

### 5.2 POST /api/v1/clientes

Solo gerente.

```json
{
  "nombre": "Acme",
  "direccion": "CDMX",
  "contacto": "Juan Perez",
  "telefono": "5555555555",
  "unidadesTotales": 12
}
```

`nombre`, `direccion` y `contacto` son obligatorios. `telefono` y `unidadesTotales` son opcionales.
Respuesta `201`: `{ "cliente": { ... } }`.

### 5.3 GET /api/v1/clientes/{id}

Respuesta `200`: `{ "cliente": { ... } }`. Si no existe: `404 NOT_FOUND`.

### 5.4 PATCH /api/v1/clientes/{id}

Solo gerente. Requiere al menos un campo de `nombre`, `direccion`, `contacto`, `telefono` o
`unidadesTotales`. `telefono: null` borra el teléfono.

Respuesta `200`: `{ "cliente": { ... } }`.

### 5.5 DELETE /api/v1/clientes/{id}

Solo gerente. **Baja lógica**: no borra el documento, marca `activo: false`.
Respuesta `200`: `{ "cliente": { ..., "activo": false } }`.

## 6. Usuarios

### 6.1 GET /api/v1/usuarios

Solo gerente. Devuelve solo usuarios con `activo: true`.

```json
{
  "usuarios": [
    {
      "uid": "usr-1",
      "nombre": "Maria Lopez",
      "email": "maria@example.com",
      "rol": "operador",
      "activo": true,
      "proveedor": "legacy",
      "fechaAlta": "2026-11-29T15:30:00.000Z"
    }
  ]
}
```

### 6.2 POST /api/v1/usuarios

Solo gerente.

```json
{
  "nombre": "Maria Lopez",
  "email": "maria@example.com",
  "rol": "operador"
}
```

`uid` es opcional. Si se envía, el proveedor es `google`; si se omite, la API genera un uid y el
proveedor es `legacy`. Respuesta `201`: `{ "usuario": { ... } }`.
Si el email o el uid ya existen: `409 CONFLICT`.

Este endpoint es el **alta por invitación**: el perfil queda guardado con el email y el rol, y
en el primer `POST /api/v1/auth/google` con ese correo la API lo vincula al uid real de Google
(borra el documento provisional). Sin este alta, el login responde `403 USUARIO_NO_REGISTRADO`.

### 6.3 DELETE /api/v1/usuarios/{uid}

Solo gerente. **Baja lógica**: marca `activo: false`.
Respuesta `200`: `{ "usuario": { ..., "activo": false } }`.

## 7. Métricas

### GET /api/v1/metricas/resumen

Solo gerente. Calcula los totales desde las minutas.

```json
{
  "total": 7,
  "porEstatus": [
    { "estatus": "Pendiente", "total": 4 },
    { "estatus": "Autorizado", "total": 2 },
    { "estatus": "Rechazado", "total": 1 }
  ],
  "porCliente": [
    { "cliente": "Acme", "total": 5 },
    { "cliente": "Otra empresa", "total": 2 }
  ],
  "porDia": [
    { "fecha": "2026-11-24", "total": 7 }
  ]
}
```

## 8. Formato de error

Todas las respuestas fallidas tienen la misma forma:

```json
{ "error": { "code": "UNAUTHORIZED", "message": "Token invalido o expirado" } }
```

| HTTP | `code` | Cuándo |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Body/query inválido, falta un campo o no hay ningún campo en un PATCH |
| 401 | `UNAUTHORIZED` | Falta el token, es inválido o está expirado |
| 403 | `FORBIDDEN` | Usuario inactivo o rol insuficiente |
| 404 | `NOT_FOUND` | La minuta, cliente, usuario o ruta no existe |
| 409 | `CONFLICT` | Transición de estatus inválida o email/uid duplicado |
| 413 | `PAYLOAD_TOO_LARGE` | Body o foto demasiado grandes |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | La foto no es una imagen raster permitida |
| 500 | `INTERNAL_ERROR` | Error no controlado |

## 9. Modelos

### Minuta

| Campo | Tipo | Notas |
| --- | --- | --- |
| `id` | string | ID del documento |
| `cliente` / `vendedor` | string \| null | Campos heredados |
| `clienteId` / `vendedorId` | string \| null | Referencias normalizadas |
| `clienteNombre` / `vendedorNombre` | string \| null | Nombres legibles |
| `fecha` | string | `dd/mm/yyyy` en respuestas (formato legacy); la entrada acepta `yyyy-mm-dd` o `dd/mm/yyyy` |
| `fechaISO` | string \| null | `yyyy-mm-dd` normalizado |
| `hora` | string | `HH:mm:ss` en respuestas; la entrada acepta `HH:mm` o `HH:mm:ss` |
| `detalles` | string | Texto libre |
| `actividades` | objeto | `talachear`, `semaforear`, `recolectarDesecho`, `recolectarRenovado` |
| `estatus` | enum | `Pendiente`, `Autorizado`, `Rechazado` |
| `fotoUrl` | string \| null | URL pública de Storage |
| `ubicacion` | objeto \| null | `latitud`, `longitud`, `texto` |
| `createdAt` / `updatedAt` | ISO 8601 | Auditoría |

### Cliente

Campos objetivo: `id`, `nombre`, `direccion`, `contacto`, `telefono`, `activo`,
`unidadesTotales`, `fechaRegistro`, `createdAt`, `updatedAt`.
Se conservan `nombreEmpresa`, `ciudad` y `contactoPrincipal` por compatibilidad con Android/web.

### Usuario de catálogo

`uid`, `nombre`, `email`, `rol` (`operador`/`gerente`), `activo`, `proveedor`
(`google`/`legacy`), `fechaAlta`.

## 10. CORS

Orígenes permitidos según `CORS_ORIGINS` (local por defecto): `http://localhost:5173`,
`http://localhost:3000`. En Render se ajusta al origen real del panel web.

## 11. Cliente Android (implementado desde Fase 3)

Base URL de Retrofit: `https://sago-api.onrender.com/api/v1/`.

```kotlin
interface SagoApi {
    @POST("auth/google")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @GET("auth/me")
    suspend fun me(@Header("Authorization") bearer: String): LoginResponse

    @GET("minutas")
    suspend fun minutas(
        @Header("Authorization") bearer: String,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("estatus") estatus: String? = null,
    ): ListaMinutas
}

data class LoginRequest(val idToken: String)
data class LoginResponse(val usuario: Usuario)
data class ListaMinutas(val items: List<Minuta>, val meta: MetaPaginacion)
```

> La app Android **sí** consume esta API desde la Fase 3: `auth/data/AuthApi.kt` y
> `minutas/data/remote/MinutaApi.kt` son el cliente real (Retrofit + kotlinx.serialization), y la
> sesión se guarda en DataStore. El bloque anterior es solo una versión resumida del contrato.

## 12. Verificación rápida

```powershell
curl.exe -s -w "`n-> %{http_code}`n" --noproxy "*" http://127.0.0.1:3000/health
curl.exe -s -w "`n-> %{http_code}`n" --noproxy "*" http://127.0.0.1:3000/api/v1/auth/me
curl.exe -s -w "`n-> %{http_code}`n" --noproxy "*" http://127.0.0.1:3000/api/v1/minutas
```

Esperado: `200`, `401` y `401` respectivamente.

## 13. Adiciones de las fases 5 y 6

| Endpoint | Rol | Notas |
| --- | --- | --- |
| `POST /api/v1/minutas/{id}/resumen` | operador/gerente | Cuerpo opcional `{ "forzar": false }`. Reutiliza el resumen guardado salvo `forzar`; si Gemini falla responde `502 AI_UNAVAILABLE`. |
| `DELETE /api/v1/minutas/{id}` | gerente | Borra el documento y la foto de Storage. La foto se elimina primero: si Storage falla responde `502 STORAGE_UNAVAILABLE` y la minuta se conserva. |
| `GET /api/v1/eventos?limit=20&tipo=minuta.creada` | gerente | Eventos de minutas; `origen` indica `rabbitmq` o `firestore` (respaldo). |

Para altas y bajas de usuarios y clientes se mantiene la **baja lógica** (`activo: false`). El
borrado de minutas es físico porque su evidencia (la foto) debe desaparecer con el registro.

