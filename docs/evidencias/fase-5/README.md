# Evidencias — Fase 5 (3rd party, IA y colas)

**Fecha:** 2026-12-04 (hora local, UTC-6); verificación en vivo contra Render el 2026-12-04/05.
**Dispositivo:** `Pixel_10(AVD) - 17` (`emulator-5554`, API 37).
**Cuenta de las pruebas:** `hugoponcegonzalez50@gmail.com` (`gerente`).
**Backend local/CI:** HEAD `63be3` (código y docs de Fase 5).
**Render:** sirve **`0.5.0-fase5`** (14 paths) desde el 2026-12-04, con Gemini y RabbitMQ activos.
**Rama:** `CopiaHugo`.

Esta carpeta contiene evidencia **real y reproducible**. No se incluyen tokens, cabeceras
`Authorization`, `logcat` crudo, credenciales ni capturas inventadas. Lo que no se pudo ejecutar se
marca como **pendiente**; no se rellena con suposiciones.

## 1. Índice

### WP24 — Google Sign-In (3rd party)

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Ficha WP24 | `google-signin.md` | Procedimiento del SHA-1, flujo completo en runtime y límites de la prueba |
| Login | `wp24-01-login.png` | Pantalla con «Continuar con Google» |
| Bandeja tras login | `wp24-02-bandeja-gerente.png` | `POST /auth/google` `200` y navegación por rol gerente |
| Sesión restaurada | `wp24-03-sesion-restaurada.png` | `GET /auth/me` `200` tras `force-stop`, sin elegir cuenta |
| Token inválido | `wp24-04-401-pantalla.png` | `401` → sesión limpiada y vuelta al login, sin crash |
| Logout | `wp24-05-logout.png` | «Cerrar sesión» deja DataStore en 0 bytes y vuelve al login |
| Log filtrado | `wp24-logcat.txt` | Solo verbo/URL/estado/tiempo del interceptor; sin tokens ni cuerpos |

### WP20/WP21 — Gemini

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Ficha WP20/WP21 | `gemini.md` | Prompt de sistema, entrada sin PII, caché, `502 AI_UNAVAILABLE` y archivos tocados |
| Tests del generador | `wp20-tests.txt` | 6/6: respuesta válida, vacía, timeout, key ausente y descarte de *thinking* |
| Tests del endpoint | `wp21-tests.txt` | 9/9: 401, 400, éxito, caché, `forzar`, 404, fallo, texto vacío y resumen previo |
| Llamada real | `wp21-resumen.json`, `wp21-verificacion.txt` | `POST /minutas/{id}/resumen` → `200` con `gemini-3.5-flash-lite`, 39 palabras; `forzar:false` → caché en 0.36 s |

### WP22 — RabbitMQ y `/eventos`

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Ficha WP22 | `colas.md` | Productor/consumidor, `amqplib`, fallback a Firestore, `/eventos` y contrato |
| Tests de colas | `wp22-tests.txt` | 14/14 con broker simulado |
| Flujo real | `wp22-eventos.json`, `wp22-eventos-tipo.json`, `wp22-eventos-403.txt` | Eventos `origen: "rabbitmq"` al crear/autorizar una minuta; `GET /eventos` `200` y `403` con token de operador |

### WP23 — Resumen IA en Android

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Ficha WP23 | `wp23.md` | Repositorio, caso de uso, ViewModel, tarjeta «Resumen IA», Room v3 y migración v2→v3 real |
| Tests | `wp23-tests.txt` | Unitarios nuevos e instrumentados (incluye el caso v2→v3) |
| Detalle con tarjeta | `wp23-detalle-resumen.png` | Botón «Generar resumen» en el detalle |
| Camino de error | `wp23-error-backend-404.png` | Render `0.3.0-fase2` → `404` traducido en la UI (histórico, previo al deploy) |
| Resumen real en la app | `wp23-resumen-real.png`, `wp23-resumen-real.txt` | «Generar» y «Regenerar» contra Render `0.5.0-fase5`; persiste tras `force-stop` |

### WP25 — Documentación del uso de IA

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Documento | `../../AI_USAGE.md` | Política, casos reales con commit, sección Gemini y errores detectados |

### WP26 — QA y contrato

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Verificación completa | `tests.txt` | Android, backend, web, newman e IA/colas en vivo (fecha y salidas resumidas) |
| Snapshot OpenAPI | `../fase-2/api/openapi.json` | `0.5.0-fase5`, 14 paths, regenerado desde `/openapi.json` local |
| Colección Postman | `../../../backend/postman/SAGO.postman_collection.json` | 29 requests, incluye `POST …/resumen`, `GET /eventos` y el negativo `403` de operador |
| newman contra Render | `newman.txt` | **29/29 requests y 58/58 assertions**, 0 fallos, 15.1 s |
| Deploy y smoke test | `deploy-verificacion.txt` | `0.5.0-fase5`, 14 paths, `/docs/` `200`, `/resumen` y `/eventos` sin token `401`, índice `eventos` `READY` |

## 2. Qué está verificado y qué no

| Pieza | Código + tests | Runtime en dispositivo | En vivo contra Render |
|---|---|---|---|
| Google Sign-In | ✅ (Fase 3) | ✅ login, `/auth/me`, `401`, logout | ✅ `0.5.0-fase5` (auth sin cambios) |
| Gemini | ✅ 138 tests de backend | ⚠️ solo el camino de error `404` (histórico) | ✅ `200` con `gemini-3.5-flash-lite` y caché |
| RabbitMQ / `/eventos` | ✅ 14 tests de colas | No aplica (backend) | ✅ eventos `origen: "rabbitmq"`, `403` de operador |
| Resumen IA en la app | ✅ 68 unitarias + 32 instrumentadas | ✅ resumen real generado y regenerado; persiste tras reiniciar | ✅ endpoint y app en vivo (`wp23-resumen-real.txt`) |
| Contrato OpenAPI | ✅ `0.5.0-fase5`, lint válido | — | ✅ Render sirve `0.5.0-fase5` |
| Postman/newman | ✅ 29 requests | — | ✅ 29/29 requests, 58/58 assertions |

## 3. Cómo reproducir

```powershell
# Backend
cd backend
npm install
npm run typecheck; npm run typecheck:scripts; npm run build; npm test

# Android (JAVA_HOME al JBR de Android Studio)
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest   # requiere emulador; desinstala la app al terminar

# Web
cd app\web
npm install; npm run lint; npm run build
```

Para reproducir las partes **en vivo** hacen falta, en Render: `GEMINI_API_KEY` (con acceso a
`gemini-3.5-flash-lite`), `GEMINI_MODEL=gemini-3.5-flash-lite`, `RABBITMQ_URL`,
`EVENTOS_MODO=rabbitmq`, el índice `eventos` desplegado y un redeploy de `CopiaHugo`. Eso quedó
configurado y verificado el 2026-12-04 (`deploy-verificacion.txt`). Después:

```powershell
newman run backend/postman/SAGO.postman_collection.json `
  --env-var baseUrl=https://sago-api.onrender.com `
  --env-var token=<Firebase ID token del gerente> `
  --env-var tokenOperador=<Firebase ID token del operador> `
  --reporters cli --reporter-cli-no-assertions
```

`baseUrl` es la **raíz** (la colección usa `{{baseUrl}}/health` y `{{baseUrl}}/api/v1/...`), no
`/api/v1`. `minutaId`, `clienteId` y `usuarioUid` los rellenan los propios requests; `fixturesDir`
ya apunta a `backend/postman/fixtures/` y se resuelve desde la raíz del repo. El guion completo está
en `docs/DEPLOY_FASE_5.md`.

## 4. Desviaciones anotadas

- `connectedDebugAndroidTest` **desinstala** `com.sago.minutas` al terminar y borra sus datos (incluida
  la fila sembrada de WP23). Por eso WP24 reinstaló el APK y el estado final del emulador es «app
  instalada, sin sesión».
- No se repitió el `403` de usuario inactivo en runtime: requiere editar Firestore y **no existe
  endpoint para reactivar**; se cubre con `backend/tests/auth.test.ts` (3 casos de `403`).
- La firma del token en DataStore se invalidó **a propósito** para provocar el `401`; el token completo
  nunca se imprimió ni se guardó en la evidencia.
- `wp22-cloudamqp.png` (captura del panel de CloudAMQP) **no existe**: no hay acceso a ese panel desde
  este entorno. La prueba válida de que el mensaje pasó por el broker es `origen: "rabbitmq"` en
  `GET /api/v1/eventos` (`wp22-eventos.json`), campo que solo escribe el consumidor de la cola.
- El resumen **desde la app** ya se probó en el emulador el 2026-12-04 (`wp23-resumen-real.png` y
  `wp23-resumen-real.txt`): «Generar» y «Regenerar» contra Render y persistencia tras `force-stop`.
  Desviación: Credential Manager respondió «No credentials available» en el AVD y la sesión se
  restauró sembrando un ID token real de Firebase en DataStore (sin exponerlo).
- `AI_USAGE.md` tiene 5 casos propios; falta que Jonathan y Bryan aporten 2 prompts con su commit real.
- `gemini-2.5-flash` dejó de estar disponible para claves nuevas (`404`); el proyecto usa
  `gemini-3.5-flash-lite` desde el 2026-12-04.
