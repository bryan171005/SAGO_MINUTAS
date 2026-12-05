# Evidencias — Fase 2 (WP9)

**Fecha:** 2026-11-29 (actualizado 2026-12-01)
**Rama:** `CopiaHugo`
**Servidores:** local `http://127.0.0.1:3010` y producción `https://sago-api.onrender.com`
**Fuente de verdad del contrato:** `backend/openapi.yaml` (versión `0.3.0-fase2`)

Este índice cubre lo que se puede demostrar sin credenciales de Firebase y, desde el 2026-11-30, el
QA real contra Render (`newman-produccion.txt`). El 2026-12-01 se desplegaron las reglas de
`cloud.firestore` y los índices (`reglas-desplegadas.txt`), por lo que el acceso directo de
Android/web queda rechazado. Las capturas que exigen consolas autenticadas (dashboard de Render y
consola de Firebase) siguen pendientes y **no** se inventaron.

## 1. Índice

| Evidencia | Archivo | Qué demuestra | Estado |
|---|---|---|---|
| Contrato completo | `api/openapi.json` | 12 paths (3 de Fase 1 + 9 rutas con 14 operaciones de negocio) y 20 esquemas | ✅ |
| Health local | `api/health.json` | `200` con `{ "status": "ok" }` | ✅ |
| Minutas sin token | `api/minutas-sin-token-401.json` | `401 UNAUTHORIZED` | ✅ |
| Clientes sin token | `api/clientes-sin-token-401.json` | `401 UNAUTHORIZED` | ✅ |
| Usuarios sin token | `api/usuarios-sin-token-401.json` | `401 UNAUTHORIZED` | ✅ |
| Métricas sin token | `api/metricas-sin-token-401.json` | `401 UNAUTHORIZED` | ✅ |
| Swagger UI | `api/docs-headers.txt`, `api/docs-slash-headers.txt` | `/docs` → `301` a `/docs/`, que responde `200` | ✅ |
| CORS | `api/cors-headers.txt` | `Access-Control-Allow-Origin: http://localhost:5173` | ✅ |
| Tests | `tests.txt` | `npm test`: 5 archivos, **104/104** en verde | ✅ |
| QA newman en producción | `newman-produccion.txt` | 24/24 requests y 48/48 aserciones, 0 fallos contra Render | ✅ |
| `/docs` en producción | `newman-produccion.txt` | `/health`, `/docs/` y `/openapi.json` responden `200`; versión `0.3.0-fase2`, 12 paths | ✅ |
| `migrar:apply` | `docs/MODELO_DATOS.md` | 2026-11-30: 9 minutas, 2 clientes, 8 fotos, 5 usuarios; backup previo | ✅ |
| Subida real de foto | `newman-produccion.txt` | `POST …/foto` → `200` con `fotoUrl` y objeto escrito en el bucket | ✅ endpoint |
| `fotoUrl` público | `storage.rules` desplegadas el 2026-12-01 | `GET` a la URL de Storage → `200` (antes `403`) | ✅ |
| `storage.rules` | release `firebase.storage/sago-minutas.firebasestorage.app` → ruleset `0eafc3bf…` | Deploy verificado en Firebase | ✅ |
| `firestore.rules` / índices | `reglas-desplegadas.txt` | `cloud.firestore` → ruleset `39374cb3…` (2026-12-01); 3 índices de `minutas`; lectura/escritura anónima `403` | ✅ |

## 2. Respuestas capturadas

`GET http://127.0.0.1:3010/health` → `200`

```json
{"status":"ok","uptime":3.26,"timestamp":"2026-11-29T21:02:10.489Z"}
```

`GET /api/v1/minutas` (sin `Authorization`) → `401`

```json
{"error":{"code":"UNAUTHORIZED","message":"Token de autorizacion ausente"}}
```

Las rutas `/api/v1/clientes`, `/api/v1/usuarios` y `/api/v1/metricas/resumen` devuelven el mismo
cuerpo `401`.

`GET /openapi.json` → `200`

- `openapi: 3.0.3`, `info.version: 0.3.0-fase2`
- 12 paths y 20 esquemas, sin `$ref` roto
- Paths: `/health`, `/api/v1/auth/google`, `/api/v1/auth/me`, `/api/v1/minutas`,
  `/api/v1/minutas/{id}`, `/api/v1/minutas/{id}/estatus`, `/api/v1/minutas/{id}/foto`,
  `/api/v1/clientes`, `/api/v1/clientes/{id}`, `/api/v1/usuarios`, `/api/v1/usuarios/{uid}`,
  `/api/v1/metricas/resumen`

`GET /docs` → `301` con `Location: /docs/`; `GET /docs/` → `200 text/html` (Swagger UI).

`GET /health` con `Origin: http://localhost:5173` → `200` y
`Access-Control-Allow-Origin: http://localhost:5173`.

## 3. Cómo se generaron

```powershell
# 1. Compilar y arrancar sin credenciales (terminal 1)
Push-Location backend
npm.cmd run build
$env:PORT="3010"; $env:NODE_ENV="test"; node dist/server.js
Pop-Location

# 2. Capturar (terminal 2, desde la raíz del repo)
$dir  = "docs\evidencias\fase-2\api"
$base = "http://127.0.0.1:3010"

curl.exe -s --noproxy "*" -o "$dir\health.json" "$base/health"
curl.exe -s --noproxy "*" -o "$dir\openapi.json" "$base/openapi.json"
curl.exe -s --noproxy "*" -o "$dir\minutas-sin-token-401.json"  "$base/api/v1/minutas"
curl.exe -s --noproxy "*" -o "$dir\clientes-sin-token-401.json" "$base/api/v1/clientes"
curl.exe -s --noproxy "*" -o "$dir\usuarios-sin-token-401.json" "$base/api/v1/usuarios"
curl.exe -s --noproxy "*" -o "$dir\metricas-sin-token-401.json" "$base/api/v1/metricas/resumen"
curl.exe -s --noproxy "*" -D "$dir\docs-headers.txt" -o NUL "$base/docs"
curl.exe -s --noproxy "*" -D "$dir\docs-slash-headers.txt" -o NUL "$base/docs/"
curl.exe -s --noproxy "*" -D "$dir\cors-headers.txt" -o NUL -H "Origin: http://localhost:5173" "$base/health"

# 3. Tests (desde backend; la salida se guarda en la raíz)
Push-Location backend
npm.cmd test 2>&1 | Out-File -Encoding utf8 ..\docs\evidencias\fase-2\tests.txt
Pop-Location
```

## 4. Colección Postman

`backend/postman/SAGO.postman_collection.json` tiene 24 requests en 6 carpetas. Los dos requests
que adjuntan archivo usan la variable `fixturesDir` (valor por defecto
`backend/postman/fixtures/`, relativa al directorio de ejecución):

- `foto-valida.png`: PNG 1×1 para `POST /api/v1/minutas/{id}/foto` (espera `200`).
- `svg-rechazado.svg`: fixture no raster para la evidencia de `415`.

Ejecutar desde la raíz del repo. La colección **crea** sus propios `minutaId`, `clienteId` y
`usuarioUid`, así que solo hay que aportar los tokens y la URL:

```powershell
npx newman run backend/postman/SAGO.postman_collection.json `
  --env-var "baseUrl=https://sago-api.onrender.com" `
  --env-var "token=<ID token de gerente>" `
  --env-var "tokenOperador=<ID token de operador>"
```

Los pre-request scripts usan `pm.variables.get(...)`, así que funcionan tanto con `--env-var` como
con un archivo de entorno (`-e`). El `fixturesDir` por defecto (`backend/postman/fixtures/`) es
relativo al CWD; si se ejecuta desde `backend/postman`, sobrescribirlo con
`--env-var "fixturesDir=fixtures/"`.

### Corrida del 2026-11-30

- `baseUrl`: `https://sago-api.onrender.com`, versión `0.3.0-fase2`.
- Gerente: `qa@sagominutas.test`; operador: `bryan171005@gmail.com`.
- Resultado: 24/24 requests, 24/24 test-scripts, 21/21 pre-request, 48/48 aserciones, 0 fallos y
  `newman status=0`; salida completa en `newman-produccion.txt`.
- Cubre `401` sin token, `403` con operador, `404`, `400`, `409` en transición repetida, `415` con
  SVG, altas/bajas lógicas y la subida real de foto (`200` + `fotoUrl`).
- Los datos de prueba (minuta, cliente y usuario) se borraron al terminar; la base quedó en
  9 minutas, 2 clientes y 7 usuarios.

## 5. Seguridad

- No se capturó ningún Firebase ID token, llave de service account ni base64.
- La colección Postman mantiene `token` y `tokenOperador` vacíos.
- `.env`, `backend/.env`, `backend/backups/` y `*firebase-adminsdk*.json` siguen fuera de git.
- Las capturas de `openapi.json` no contienen credenciales: solo el contrato público.

## 6. Pendiente para cerrar la Fase 2

1. Capturas de consola (Render/Firebase) si la rúbrica las exige; no inventarlas.
2. Reviews formales de los PR en GitHub (los PR #1–#6 se fusionaron sin review registrada).

Hecho el 2026-12-01: `storage.rules` desplegadas (`fotoUrl` responde `200`, antes `403`) y
`firestore.rules` + índices desplegados (cliente anónimo `403`; ver `reglas-desplegadas.txt`).
`ADMIN_EMAILS=qa@sagominutas.test` configurado en Render (redeploy verificado y login gerente
`200`). Tag `v0.3.0-fase2` creado sobre el commit de cierre.
