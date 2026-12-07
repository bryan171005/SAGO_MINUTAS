# Evidencias — Fase 1

**Fecha:** 2026-11-20
**API:** `https://sago-api.onrender.com` (servicio `sago-api` reutilizado en Render)
**Código desplegado:** rama `CopiaHugo`, commit `f8077` (WP1 + WP2)
**Documentación de WP3:** commit `1e054` en `feature/swagger-tests`

La fuente de verdad del contrato es `backend/openapi.yaml`. Este índice apunta a las pruebas
reales de la Fase 1: identidad (health + Google) y Swagger. Las minutas llegan en la Fase 2.

## 1. Índice

| Evidencia | Archivo | Qué demuestra | Estado |
|---|---|---|---|
| Health en producción | `fase-1/api/health.json`, `fase-1/health-produccion.png` | URL pública viva, `200`, `{ "status": "ok" }` | ✅ |
| Contrato publicado | `fase-1/api/openapi.json`, `fase-1/swagger-produccion.png` | `/openapi.json` válido y `/docs/` con los 3 endpoints | ✅ |
| Sin token | `fase-1/api/me-sin-token-401.json` | `401 UNAUTHORIZED` en `GET /api/v1/auth/me` | ✅ |
| Body inválido | `fase-1/api/google-body-invalido-400.json` | `400 VALIDATION_ERROR` en `POST /api/v1/auth/google` | ✅ |
| Tests y typecheck | salida de `npm test` / `npm run typecheck` | 2 archivos, **32/32 tests**, typecheck y build en verde | ✅ |
| Dashboard de Render | `fase-1/render-servicio.png` | Servicio `sago-api` en **Live**, rama `CopiaHugo` | ⏳ pendiente (requiere sesión en Render) |
| Perfil en Firestore | `fase-1/firebase/firestore-usuario.png` | `usuarios/{uid}` con `rol: gerente` | ⏳ pendiente (requiere sesión en Firebase) |

> Las dos capturas pendientes son de consolas que exigen login. El navegador integrado no está
> autenticado, así que no se tomaron capturas falsas: deben sacarse desde la sesión del dueño del
> proyecto y guardarse con esos mismos nombres. La de Firestore va en la carpeta
> `fase-1/firebase/` que ya existe para las evidencias de Firebase (plan §3.2.6).

## 2. Respuestas HTTP capturadas

`GET https://sago-api.onrender.com/health` → `200`

```json
{ "status": "ok", "uptime": 11.41, "timestamp": "2026-11-20T20:20:41.571Z" }
```

`GET https://sago-api.onrender.com/api/v1/auth/me` (sin header) → `401`

```json
{ "error": { "code": "UNAUTHORIZED", "message": "Token de autorizacion ausente" } }
```

`POST https://sago-api.onrender.com/api/v1/auth/google` con body `{}` → `400`

```json
{ "error": { "code": "VALIDATION_ERROR", "message": "idToken debe ser un texto" } }
```

`GET https://sago-api.onrender.com/openapi.json` → `200`

- `openapi: 3.0.3`
- `info.title: SAGO Minutas API`
- paths: `/health`, `/api/v1/auth/google`, `/api/v1/auth/me`
- 6 componentes de respuesta (`ValidationError`, `PayloadTooLarge`, `Unauthorized`, `Forbidden`,
  `NotFound`, `InternalError`)

`GET /docs` → `301` a `/docs/`, que sirve Swagger UI con título `SAGO API`.

CORS verificado con `Origin: http://localhost:5173` → `access-control-allow-origin: http://localhost:5173`.

## 3. Cómo se generaron

```powershell
$base = "https://sago-api.onrender.com"
$dir  = "docs\evidencias\fase-1\api"

curl.exe -s --max-time 120 -o "$dir\health.json" "$base/health"
curl.exe -s --max-time 120 -o "$dir\openapi.json" "$base/openapi.json"
curl.exe -s --max-time 120 -o "$dir\me-sin-token-401.json" "$base/api/v1/auth/me"
curl.exe -s --max-time 120 -o "$dir\google-body-invalido-400.json" `
  -X POST -H "Content-Type: application/json" --data-binary "{}" "$base/api/v1/auth/google"
```

## 4. Seguridad

- No se capturó ningún **Firebase ID token**, llave de service account ni base64.
- La colección Postman tiene la variable `token` vacía.
- `.env`, `backend/.env` y `*firebase-adminsdk*.json` siguen fuera del control de versiones.
- Ninguna captura muestra credenciales.

## 5. Pendiente para dar la Fase 1 por cerrada

1. Capturas `render-servicio.png` y `firestore-usuario.png`.
2. Merge de `feature/swagger-tests` → `CopiaHugo` y push.
3. Tag `v0.2.0-fase1`.

## 6. Fase 2

Las evidencias de la Fase 2 (WP9: contrato, Postman y QA) viven en
[`evidencias/fase-2/README.md`](evidencias/fase-2/README.md). Cubren el contrato de 12 paths,
las respuestas `401` de las rutas nuevas, Swagger y CORS locales, y la salida de `npm test`
(104/104). Lo que exige credenciales (Render, reglas de Firestore/Storage, subida real de foto,
`migrar:apply`) queda marcado como pendiente y sin capturas inventadas.

## 7. Fase 3 — WP10, WP11 y WP12

Las evidencias locales de la base arquitectónica Android, el login con Google/API y WP11 viven en
[`evidencias/fase-3/README.md`](evidencias/fase-3/README.md). Incluyen compilación, **28 tests
unitarios + 6 instrumentados**, lint, `git diff --check`, la pantalla de login confirmada con
`uiautomator` y el **login real con Google** verificado el 2026-12-01: `POST /auth/google` → `200`
con `rol: "gerente"`, sesión persistida y `GET /auth/me` → `200` con `Authorization` redactado tras
reiniciar el proceso (`login-real-google.txt`, `sesion-restaurada.png`). El mismo día se verificaron
en runtime el **logout explícito** (`logout.txt`: DataStore 1328 → 0 bytes,
vuelta a login y sin auto-entrada al reabrir) y el **camino `401`** (`401.txt` + `401-pantalla.png`:
`GET /auth/me` → `401`, sesión borrada y vuelta a login en una sola petición, sin crash). No se
capturaron tokens ni contenido de DataStore.

## 8. Fase 4

Las evidencias de la Fase 4 (Room, UI local-first, `idLocal`, foto offline y demo en modo avión) viven
en [`evidencias/fase-4/README.md`](evidencias/fase-4/README.md). Incluyen los logs filtrados de
sincronización, la verificación en API/Firestore de las minutas creadas sin red y la ejecución de
tests instrumentados en `Pixel_10`.

## 9. Fase 5

Las evidencias de la Fase 5 viven en
[`evidencias/fase-5/README.md`](evidencias/fase-5/README.md): Google Sign-In repetido en runtime
(`google-signin.md` + `wp24-*.png`), Gemini y colas con sus tests (`gemini.md`, `colas.md`), el
resumen IA en la app (`wp23.md`), la verificación completa de cierre (`tests.txt`) y el snapshot
`0.5.0-fase5` del contrato (14 paths). El deploy quedó verificado el 2026-12-04:
`deploy-verificacion.txt`, el resumen real (`wp21-resumen.json`, `wp21-verificacion.txt`), los eventos
con `origen: "rabbitmq"` (`wp22-eventos*.json`) y newman **29/29 requests con 58/58 assertions**
(`newman.txt`). El resumen también se generó y regeneró **desde la app** en `Pixel_10`
(`wp23-resumen-real.png`, `wp23-resumen-real.txt`); no quedan pendientes funcionales de la fase.

El uso de IA en el proyecto y dentro del producto se documenta en
[`AI_USAGE.md`](AI_USAGE.md), con la política del equipo, los casos reales con su commit y la sección
de Gemini (prompt, límites, privacidad y errores detectados).

## 10. Fase 6

Las evidencias de la Fase 6 viven en
[`evidencias/fase-6/README.md`](evidencias/fase-6/README.md):

- **Panel web contra la API** (sin Firestore directo ni claves de IA en el navegador): login real de
  gerente, 31 minutas y 2 clientes cargados desde Render `0.5.0-fase5`, validación y rechazo con
  `PATCH /estatus`, detalle con GPS, resumen IA pedido al servidor, PDF (236 400 bytes) y CSV
  (3 891 bytes). Ver `wp27-login.md`, `wp28-panel.md`, `wp28-aprobar.md`, `wp27-grep.txt`,
  `reporte-pdf.pdf` y `reporte.csv`.
- **GPS en Android**: permisos en runtime, coordenadas enviadas en la creación de la minuta y mapa en
  el detalle. `ProveedorUbicacionTest` se ejecutó con un punto simulado del sistema.
- **Idioma español/inglés** con AppCompat: selector en el login, cambio en vivo y persistencia tras
  `force-stop`. Ver `wp30-i18n.md`, `wp30-persistencia.txt`, `wp30-es.png` y `wp30-en.png`.
- **Login con Google en teléfono físico**: corrección del error `Failed to launch the selector UI`
  (Credential Manager necesita una `Activity`). Ver `login-credential-manager.md` y
  `login-telefono-selector.png`.
- **Suites**: Android 73 unitarias (0 fallos, verificadas el 2026-12-06) y 34 instrumentadas con 1 GPS
  omitido en la suite completa, backend 145, lint 0 errores y web lint/build en verde (`tests.txt`).

Los tres workflows de GitHub Actions (`android-ci`, `backend-ci`, `web-ci`) están escritos y
validados como YAML, pero **aún no se han ejecutado**: se disparan al abrir el PR de la fase. Quedan
pendientes la protección de ramas, el dominio público del panel y su origen en `CORS_ORIGINS`.

