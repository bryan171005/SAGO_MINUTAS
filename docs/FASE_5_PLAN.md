# FASE 5 — Servicios de terceros, IA y colas

**Objetivo de la fase:** cerrar el criterio **Servicios 3rd Party (15 pts)** y ganar los extras
**IA documentada (+3)** y **Colas (+3)** de la rúbrica (`docs/PLAN_CUMPLIMIENTO_RUBRICA.md` §4.1 y
§4.2). En concreto: Google Sign-In con evidencia completa, un resumen de minuta generado con
**Gemini desde el backend** y un **productor/consumidor RabbitMQ** (CloudAMQP) con su endpoint
`/eventos`.

**Duración de la rúbrica:** 2 días · **Estimación real de este plan:** 2.5–3 días.

**Estado al escribir este plan (2026-12-04):** Fase 4 **cerrada** (tag `v0.4.0-fase4` sobre `c0e08`
y 22 minutas reales en producción). Este plan no reabre nada de Fase 4.

## 0. Estado real de la integración (2026-12-04, cerrado en vivo el 2026-12-04/05)

Los WP20–WP23a llegaron a `CopiaHugo` en 5 commits de Jonathan (`32421`…`9125f`) y se integraron con
`git pull --ff-only`. El deploy se completó el 2026-12-04 y la verificación en vivo (Gemini, RabbitMQ
y newman) el 2026-12-04/05. Esta tabla separa lo que **está en el código y probado en local** de lo
que **se verificó en vivo** o **sigue pendiente**.

| WP | Estado | Qué existe | Qué falta |
|---|---|---|---|
| WP20 | **Hecho y probado en vivo** | `config/gemini.ts`, campos `resumenIA*`, `guardarResumenIA`, tests con `fetch` simulado (6/6) | Nada de código; la clave se probó contra Google y vía el endpoint |
| WP21 | **Hecho y verificado en vivo** | `POST /minutas/{id}/resumen` con caché/`forzar`/`502`, OpenAPI `0.5.0-fase5`, tests (9/9); Render `200` con `gemini-3.5-flash-lite`, 39 palabras y caché en 0.36 s (`wp21-resumen.json`) | Nada de backend; el resumen desde la app se verificó en `wp23-resumen-real.txt` |
| WP22 | **Hecho y verificado en vivo** | `amqplib`, productor/consumidor, `/eventos`, índice, fallback Firestore, tests (14/14); CloudAMQP conectado, `EVENTOS_MODO=rabbitmq`, índice `READY`, eventos `origen: "rabbitmq"` y `403` de operador | La captura del panel de CloudAMQP (sin acceso); la prueba válida es `origen: "rabbitmq"` |
| WP23 | **Hecho y verificado en vivo** | DTO/dominio, Room v3 (`3.json`), `MinutaApi.generarResumen`, DAO `guardarResumen`, `MinutaRepository.generarResumen` (persiste en Room), `GenerarResumenUseCase`, ViewModel, tarjeta «Resumen IA», strings, tests unitarios e instrumentados, migración v2→v3 y **resumen real «Generar»/«Regenerar» en el emulador** (`wp23-resumen-real.txt`) | Nada de código; única desviación: la sesión del AVD se sembró con un ID token real porque Credential Manager no tenía credencial |
| WP24 | **Hecho** | `docs/evidencias/fase-5/google-signin.md` + `wp24-*.png` + `wp24-logcat.txt`: login real, `/auth/me` tras `force-stop`, `401` con token invalidado y logout, repetidos en `Pixel_10` el 2026-12-04 | Nada de código; el `403` de inactivo sigue cubierto por `backend/tests/auth.test.ts` (no se desactiva la única cuenta real) |
| WP25 | **Hecho** | `docs/AI_USAGE.md`: política, 8 casos con commit real, sección Gemini (prompt, límites, PII), errores detectados y checklist de revisión | Que Jonathan y Bryan añadan 2 prompts propios con su commit antes de la entrega |
| WP26 | **Hecho y verificado en vivo** | Postman con **29 requests** (resumen, `/eventos` y negativo `403` de operador), `docs/evidencias/fase-5/README.md`, `tests.txt` y `newman.txt` (29/29 requests, 58/58 assertions) | El tag `v0.5.0-fase5` espera confirmación del usuario |

Verificación local del 2026-12-04 tras integrar:

- Backend: `typecheck`, `typecheck:scripts`, `build` y `test` → **7 archivos, 138 tests, 0 fallos**.
- Android: `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` (**68 tests, 16 clases,
  0 fallos**) y `lintDebug` (**0 errores, 37 warnings**). El commit entrante no compilaba los fakes
  de test; se corrigieron y se exportó `app/schemas/…/3.json`.
- WP23, ya con el repositorio, el caso de uso, el ViewModel y la tarjeta «Resumen IA»: los mismos
  cuatro comandos en verde y `connectedDebugAndroidTest` en `Pixel_10` (**32 tests, 0 fallos**,
  incluido el nuevo caso v2→v3). La migración real también se probó sembrando una base v2 en el
  emulador (`docs/evidencias/fase-5/wp23.md`).

Verificación en vivo del 2026-12-04/05 (evidencia en `docs/evidencias/fase-5/`):

- Render sirve **`0.5.0-fase5`** con **14 paths**; `/health` y `/docs/` `200`; `/resumen` y
  `/eventos` sin token `401` (`deploy-verificacion.txt`).
- Índice compuesto `eventos` (`tipo` ASC, `createdAt` DESC) desplegado y `READY`.
- `POST /minutas/9ClV8vPOYYfv0aG8MSDP/resumen` → `200` con `gemini-3.5-flash-lite`; `forzar:false`
  devuelve el mismo `resumenIAAt` desde caché (`wp21-resumen.json`, `wp21-verificacion.txt`).
- `GET /eventos` devuelve eventos con `origen: "rabbitmq"` y el operador recibe `403`
  (`wp22-eventos.json`, `wp22-eventos-403.txt`).
- newman completo contra Render: **29/29 requests y 58/58 assertions**, 0 fallos (`newman.txt`).
- Resumen **desde la app** en `Pixel_10`: «Generar» y «Regenerar» contra Render, dos timestamps
  distintos y persistencia tras `force-stop` (`wp23-resumen-real.png`, `wp23-resumen-real.txt`).
- `gemini-2.5-flash` ya no está disponible para claves nuevas (`404`); el proyecto migró a
  `gemini-3.5-flash-lite` en código, `render.yaml`, OpenAPI y documentación.

---

## 1. Punto de partida real (verificado, no supuesto)

| Pieza | Estado real | Cómo se comprobó |
|---|---|---|
| Google Sign-In | **Implementado y verificado** el 2026-12-01: Credential Manager → Firebase Auth → `POST /auth/google` → sesión en DataStore; logout y `401` probados | `docs/evidencias/fase-3/login-real-google.txt`, `logout.txt`, `401.txt` |
| Gemini | **No existe**: ni SDK, ni `GEMINI_API_KEY`, ni campo `resumenIA` | `grep` de `gemini\|resumenIA` en `backend/` y `app/src` sin resultados; `backend/package.json` no lo incluye |
| RabbitMQ / colas | **No existe**: ni `amqplib`, ni `eventos/`, ni `/eventos` | `grep` de `rabbit\|amqp\|eventos` en `backend/src` sin resultados |
| Contrato OpenAPI | `0.3.0-fase2`, **7 paths** (`/health`, auth ×2, minutas, clientes, usuarios, métricas) | `backend/openapi.yaml` |
| Modelo de minuta | `Minuta` **sin** `resumenIA`; el adaptador lee solo los campos de Fase 2 | `backend/src/minutas/minuta.types.ts` y `minuta.adapter.ts` |
| Room en Android | **v2** (`1.json` y `2.json` exportados), sin columnas de resumen | `SagoDatabase.kt` (`version = 2`) y `app/schemas/…/` |
| DTO Android | `ignoreUnknownKeys = true` en el `Json` de red | `core/di/NetworkModule.kt` |
| Panel web | **Sigue leyendo Firestore directo**; su migración a la API es Fase 6 | `app/web/src/firebase.js` existe y se usa |
| CI/CD y traducciones | **No existen**: sin `.github/workflows/`, sin `values-en/`, sin `locales_config.xml` | listado de `.github/` y `app/src/main/res/`; quedan literales sueltos en Kotlin (`text/label/contentDescription = "…"` da 8 coincidencias) |
| Backend desplegado | `sago-api` en Render (Docker, plan free, `render.yaml`), `0d961` | `/health` y `/docs/` responden; `render.yaml` |
| Cuenta/roles de prueba | `bryan171005@gmail.com` (operador) y `qa@sagominutas.test` / perfil gerente | `docs/evidencias/fase-3/` |

**Consecuencia:** el login ya está implementado y verificado, así que no hay que rehacer
autenticación. Para **completar** el criterio de 15 pts falta la llamada a Gemini desde el backend
(la rúbrica pide «Google Sign-In **+** llamada a Gemini»), que además vale +3 como IA y deja lista la
mitad del extra de colas. En Fase 5 solo se consolida la evidencia de Google Sign-In.

---

## 2. Alcance

### Incluido

- **3rd party (15 pts):** consolidar la evidencia de Google Sign-In (login real, verificación en el
  backend, `403` de usuario inactivo) y añadir Gemini como segundo servicio de terceros real.
- **IA (+3):** `POST /api/v1/minutas/{id}/resumen` que llama a Gemini desde el backend, guarda
  `resumenIA` en Firestore y se muestra en el detalle de la app (con caché en Room).
- **IA documentada (+3):** `docs/AI_USAGE.md` con 6–8 prompts reales, decisiones, diffs/commits y
  capturas, más la sección del prompt de Gemini y su revisión humana.
- **Colas (+3):** `amqplib` + CloudAMQP. `POST /minutas` publica `minuta.creada` y `PATCH /estatus`
  publica `minuta.autorizada` / `minuta.rechazada`; un consumidor escribe la colección `eventos`;
  `GET /api/v1/eventos` (solo gerente) lo demuestra.
- Evidencias reales de Gemini y de la cola (capturas de CloudAMQP, log filtrado del consumidor,
  salida de `/eventos`), actualización de Swagger/Postman y cierre documental de la fase.

### Fuera de alcance (y a qué fase pertenece)

| Tema | Fase |
|---|---|
| Migrar el panel web de Firestore a la API REST | Fase 6 |
| GitHub Actions (Android, backend, web) | Fase 6 |
| Traducciones `values-en/`, `locales_config.xml` y selector de idioma | Fase 6 |
| Notificaciones push FCM al gerente | opcional; la rúbrica lo marca como «(opcional)» |
| Mapas, voz o visión por computadora | no requerido |
| Envío de la minuta completa a Gemini (solo se envían cliente, vendedor, fecha, actividades y notas) | privacidad; se documenta el límite |

---

## 3. Decisiones de diseño (cerradas antes de codificar)

### 3.1 Gemini solo desde el backend, nunca desde la app

La API key vive **solo** en Render (`GEMINI_API_KEY`) y en `.env` local (ignorado). La app y el panel
nunca hablan con Google AI directamente. Ventajas: la key no se puede extraer del APK, se puede
cambiar el prompt sin publicar la app y el coste/cuota queda en un solo punto.

- Llamada REST a `generateContent` con `fetch` nativo de Node 22 (sin SDK nuevo) o el SDK oficial
  `@google/genai`, lo que resulte más simple al implementar. **Sea cual sea, detrás de una interfaz
  inyectable `GeneradorResumen` para poder testear sin red.**
- Modelo configurable: `GEMINI_MODEL` (por defecto `gemini-3.5-flash-lite`; `gemini-2.5-flash`
  quedó retirado para claves nuevas, Google devuelve `404` y recomienda el 3.5 lite). `temperature`
  baja (~0.3) y `maxOutputTokens` ~256 para que el resumen sea corto y barato.
- **Prompt de sistema:** «Redacta un resumen profesional en español, en un solo párrafo de máximo 90
  palabras, usando únicamente los datos proporcionados. No inventes clientes, fechas ni
  actividades. No incluyas datos personales ni correos.»
- **Entrada:** `clienteNombre`, `vendedorNombre`, `fecha`, `hora`, actividades (etiquetas legibles) y
  `detalles`. **Nunca** `uid`, `email`, token ni la foto.
- **Salida:** texto plano recortado; si viene vacío o supera ~1200 caracteres → `502 AI_UNAVAILABLE`.

### 3.2 El resumen es idempotente y se cachea en Firestore

- `POST /minutas/{id}/resumen` con `forzar = false` (por defecto): si la minuta ya tiene `resumenIA`,
  devuelve `200` **sin** llamar a Gemini. Esto abarata la demo y evita cuotas.
- `forzar = true` regenera y reescribe `resumenIA`, `resumenIAAt` y `resumenIAModelo`.
- Si Gemini falla (timeout, cuota, 5xx), la API responde `502 AI_UNAVAILABLE` con un mensaje claro;
  **nunca** bloquea crear ni consultar minutas. La app muestra el error y permite reintentar.

### 3.3 La cola no puede tumbar el negocio

- `EVENTOS_MODO` decide el camino: `rabbitmq` (producción) o `firestore` (local/tests/fallback).
- Si RabbitMQ no está configurado o se cae, `publicarEvento` **no rompe** `POST /minutas`: registra
  el fallo y escribe el evento en Firestore con `origen: "fallback"`. La demo y la evidencia deben
  usar `origen: "rabbitmq"` para que el +3 sea real (se comprueba en `/eventos` y en CloudAMQP).
- El consumidor corre **en el mismo proceso** (`server.ts`) porque Render free no ofrece un worker
  separado (un solo servicio web); se documenta y se apaga con `SAGO_CONSUMER=off` en tests. Si más
  adelante se paga un worker, el mismo código sirve con otro `start command`.
- Topología: exchange `sago.eventos` (topic, durable) → cola `sago.minutas.eventos` (durable) con
  binding `minuta.*`; mensajes persistentes y `prefetch(1)`.
- **Idempotencia:** el id del evento es determinista, `minuta.creada__<minutaId>` o
  `minuta.autorizada__<minutaId>`. El consumidor hace `create` del documento `eventos/{id}`; si ya
  existe, hace `ack` igualmente. Así un reintento no duplica.
- `POST /minutas` **solo publica** cuando la minuta se creó de verdad (`201`); el camino idempotente
  `200` con `idLocal` repetido no publica otro `minuta.creada`.
- `ack` **después** de escribir en Firestore; JSON inválido → `nack(false, false)` (sin bucle) y, si
  se alcanza el tiempo, cola de descarte `sago.minutas.eventos.dlq` (opcional).

### 3.4 Android: el resumen es un dato más de la minuta

- `resumenIA` y `resumenIAAt` se añaden como campos **opcionales** al DTO y al dominio. El JSON ya usa
  `ignoreUnknownKeys = true`, así que un APK viejo no se rompe con la respuesta nueva.
- Room sube a **v3** con `ALTER TABLE` (`MIGRACION_2_3`) y se exporta `3.json`. Nunca se edita
  `app/schemas/` a mano.
- El detalle pinta el resumen guardado (sirve sin red) y ofrece «Generar resumen» con estados
  `loading`/`error`. Al volver de la API se actualiza Room para que el texto sobreviva al reinicio.
- El panel web **no** se toca en esta fase; mostrará el resumen cuando migre a la API en Fase 6.

### 3.5 Ramas y PRs

- Se trabaja desde `CopiaHugo` con ramas `feature/*` cortas y PR a `CopiaHugo` (nunca push directo a
  `master`). El tag de cierre se crea **solo con confirmación del usuario**.
- Commits con Conventional Commits (`feat(api)`, `test(api)`, `feat(android)`, `docs(ai)`, `ci`…).

### 3.6 Reparto entre los 3 integrantes

La rúbrica exige «aportes comprobables de los 3 integrantes» y participación en **2+ áreas**
(§6.4). Para cumplirlo, cada integrante es **autor de 2 PRs** y **revisor de otros 2**, y escribe su
sección en `docs/AI_USAGE.md` con referencias reales a sus commits.

| Integrante | Rol principal | Work packages | Ramas | PRs a `CopiaHugo` | Revisa |
|---|---|---|---|---|---|
| **A** | Backend, IA, colas, deploy | WP20, WP21, WP22 | `feature/api-gemini`, `feature/api-eventos` | 2 | PRs de B |
| **B** | Android, 3rd party | WP23, WP24 | `feature/android-resumen-ia`, `feature/google-signin-evidence` | 2 | PRs de A |
| **C** | Docs, QA, Postman/newman, evidencias | WP25, WP26 | `feature/docs-ai-usage`, `feature/qa-fase5` | 2 | PRs de B |

> `A/B/C` son los seudónimos de la rúbrica §6.4. Al abrir el tablero/PR se sustituyen por los nombres
> reales de GitHub; no se inventan correos ni autores. El objetivo es que `git shortlog -sne` y la
> lista de PRs muestren a los tres.

**Carga estimada:** A ≈ 1.5–2 días (IA + cola + deploy), B ≈ 1–1.5 días (Android + evidencia), C ≈
1–1.5 días (documentación + QA). A y C comparten la revisión del contrato OpenAPI; B y A comparten la
prueba end-to-end del resumen.

---

## 4. Work packages

### F5.0 — Arranque y baseline (30 min, los 3)

1. `git checkout CopiaHugo && git pull` y confirmar `git log -1` = `228ca` (o el HEAD del día).
2. Verificar que el baseline coincide con §1: `grep` de Gemini/queue sin resultados, `openapi.yaml`
   en `0.3.0-fase2`, Room en `version = 2`.
3. Crear las ramas de §3.6 y las issues del tablero (una por WP).
4. Acordar el modelo de Gemini y quién tiene la cuenta de CloudAMQP (plan free).
5. **No** pedir credenciales por el chat ni commitear `.env`; se cargan en Render y en el `.env`
   local de cada quien.

---

### WP20 — Contrato, configuración y esqueleto de IA (0.5 día) · **A** · revisor **C**

**Objetivo:** dejar el contrato y las piezas puras listas para que WP21/WP22 no mezclen negocio con
red.

**Tareas**

1. `backend/src/config/env.ts`: añadir `GEMINI_API_KEY` (default `""`), `GEMINI_MODEL` (default
   `gemini-3.5-flash-lite`), `GEMINI_TIMEOUT_MS` (default `15000`), `EVENTOS_MODO`
   (`firestore` | `rabbitmq`, default `firestore`), `RABBITMQ_URL` (default `""`),
   `RABBITMQ_EXCHANGE` (`sago.eventos`), `RABBITMQ_QUEUE` (`sago.minutas.eventos`) y
   `SAGO_CONSUMER` (default `on`).
2. `backend/src/config/gemini.ts`: interfaz `GeneradorResumen` (`generar(entrada): Promise<string>`)
   + implementación HTTP con `fetch`, timeout y normalización de la respuesta. Exportar un
   `generadorGemini` que falle claro si falta `GEMINI_API_KEY`.
3. `backend/src/minutas/minuta.types.ts`: añadir `resumenIA`, `resumenIAAt` y `resumenIAModelo`
   (`string | null`) a `Minuta`; añadir
   `guardarResumenIA(id, resumen, modelo, ahora): Promise<Minuta | null>` a `MinutasRepository`.
4. `backend/src/minutas/minuta.adapter.ts`: leer los tres campos con compatibilidad (documentos
   viejos → `null`) y escribirlos.
5. `backend/src/minutas/minutas.repository.ts`: implementar `guardarResumenIA` con `update`.
6. `backend/.env.example` y `render.yaml`: documentar las variables nuevas **sin valores secretos**
   (`GEMINI_API_KEY` y `RABBITMQ_URL` con `sync: false`).
7. Test puro del generador con `fetch` simulado: respuesta válida, respuesta vacía y timeout.

**Verificación**

```powershell
cd backend
npm.cmd run typecheck
npm.cmd test
```

**Criterio de salida:** `typecheck` y tests verdes; `Minuta` expone los tres campos y el adapter los
mapea sin romper los datos actuales de Firestore.

---

### WP21 — Endpoint de resumen con Gemini (1 día) · **A** · revisor **C**

**Objetivo:** una minuta real obtiene un resumen profesional guardado en Firestore y visible desde
la app.

**Tareas**

1. `minutas.schemas.ts`: esquema del body `{ forzar?: boolean }` (default `false`).
2. `minutas.service.ts`:
   - `resumir(id, { forzar })`: obtiene la minuta (404 si no existe); si `resumenIA` existe y
     `forzar = false`, devuelve la minuta sin llamar a Gemini; si no, construye la entrada, llama al
     `GeneradorResumen`, recorta el texto, guarda `resumenIA`/`resumenIAAt`/`resumenIAModelo` y
     devuelve la minuta.
   - Traducir fallo del generador a `502 AI_UNAVAILABLE` (sin filtrar la respuesta cruda de Google).
3. `minutas.controller.ts` + `minutas.routes.ts`:
   `POST /api/v1/minutas/:id/resumen` con `exigirRol("operador", "gerente")`.
4. Tests con generador fake: éxito, caché (la segunda llamada no invoca al generador), `forzar`
   regenera, `404`, `502` y persistencia de los tres campos.
5. `backend/openapi.yaml` → versión `0.4.0-fase5`: path `/api/v1/minutas/{id}/resumen`, esquemas
   `ResumenRequest`/`ResumenResponse`, campos nuevos en `Minuta`, `502 AI_UNAVAILABLE` y ejemplos.
   Regenerar `docs/evidencias/fase-2/api/openapi.json` desde `/openapi.json` como manda `AGENTS.md`.
6. Añadir la petición a `backend/postman/` (la ejecuta C en WP26).
7. Deploy a Render con `GEMINI_API_KEY` y `GEMINI_MODEL`; verificar en vivo con una minuta real.

**Verificación**

```powershell
cd backend
npm.cmd run typecheck
npm.cmd run typecheck:scripts
npm.cmd run build
npm.cmd test

# en vivo (sin pegar el token)
curl.exe -X POST "https://sago-api.onrender.com/api/v1/minutas/<id>/resumen" `
  -H "Authorization: Bearer <token>" -H "Content-Type: application/json" -d "{\"forzar\":false}"
```

**Criterio de salida:** `200` con `resumenIA` no vacío en la primera llamada, `200` sin llamada a
Gemini en la segunda y `502` controlado si se fuerza un fallo (key inválida en local).

**Evidencia:** `docs/evidencias/fase-5/gemini.md` + `wp21-resumen.json` (respuesta saneada) +
capturas de la app.

---

### WP22 — RabbitMQ: productor, consumidor y `/eventos` (1 día) · **A** · revisor **C**

**Objetivo:** cada minuta creada o autorizada deja un evento real que se puede ver en CloudAMQP y en
la API.

**Tareas**

1. `npm.cmd i amqplib` + `npm.cmd i -D @types/amqplib` (verificar versión vigente).
2. `backend/src/config/queue.ts`:
   - Conexión lazy, canal con `prefetch(1)`, exchange/cola durables y binding `minuta.*`.
   - `publicarEvento(tipo, minutaId, payload)`: mensaje persistente con `messageId` determinista;
     modo `rabbitmq` o `firestore`; nunca lanza hacia el controlador (loguea y cae al fallback).
   - Reconexión con backoff y cierre limpio en `SIGTERM`.
3. `backend/src/eventos/`: `evento.types.ts`, `eventos.repository.ts` (Firestore `eventos/{id}`),
   `eventos.consumer.ts` (parsea, escribe, `ack` tras escribir; `nack` sin requeue si es inválido),
   `eventos.service.ts`, `eventos.controller.ts`, `eventos.routes.ts`.
4. Enganchar el productor en `minutas.service.ts`: publicar `minuta.creada` **solo** si
   `creada = true`, y `minuta.autorizada`/`minuta.rechazada` **solo** en una transición real.
5. `app.ts`: registrar `/api/v1/eventos`; `server.ts`: arrancar el consumidor si `SAGO_CONSUMER=on`.
6. `GET /api/v1/eventos?limit=&tipo=` con `exigirRol("gerente")`: lista ordenada por `createdAt`
   descendente y `403` para operador.
7. Tests sin broker: productor con canal fake (1 mensaje al crear, 0 en el `200` idempotente),
   consumidor con repositorio fake (escribe y `ack`, inválido no escribe), `/eventos` con rol y
   `403`, y fallback `firestore` cuando `RABBITMQ_URL` está vacío.
8. `openapi.yaml` (path y esquema `Evento`, tag `Eventos`) + Postman.
9. Configurar CloudAMQP y `RABBITMQ_URL` en Render; verificar el flujo real.

**Verificación**

```powershell
cd backend
npm.cmd run typecheck && npm.cmd run build && npm.cmd test

# crear una minuta por la API y comprobar el evento
curl.exe "https://sago-api.onrender.com/api/v1/eventos?limit=5" -H "Authorization: Bearer <token-gerente>"
```

**Criterio de salida:** crear una minuta publica **un** `minuta.creada` (visible en CloudAMQP y en
`/eventos` con `origen: "rabbitmq"`); autorizarla publica **un** `minuta.autorizada`; un operador
recibe `403` en `/eventos`; el consumidor deja log de `ack`.

**Evidencia:** `docs/evidencias/fase-5/colas.md`, `wp22-cloudamqp.png`, `wp22-consumer.log`
(filtrado, sin URL con credenciales) y `wp22-eventos.json`.

---

### WP23 — Android: mostrar y generar el resumen (1 día) · **B** · revisor **A**

**Objetivo:** el resumen se ve en el detalle, se genera desde la app y sobrevive sin red.

**Tareas**

1. `MinutaDto` + `Minuta` (dominio) + mappers: `resumenIA`, `resumenIAAt` opcionales con default
   `null`.
2. `MinutaApi`: `@POST("minutas/{id}/resumen") suspend fun generarResumen(@Path("id") id: String,
   @Body body: ResumenRequestDto): ResumenResponseDto` (o reutilizar el wrapper `{ minuta: ... }`).
3. `MinutaRepository`/`MinutaRepositoryImpl`: `generarResumen(id): ApiResult<Minuta>`; al éxito,
   `upsert` en Room.
4. `GenerarResumenUseCase` + `MinutaDetailViewModel`: `generandoResumen`, `errorResumen`; botón
   «Generar resumen» habilitado solo si no está cargando.
5. Room **v3**: columnas `resumenIA` y `resumenIAAt` en `MinutaEntity`, `MIGRACION_2_3`
   (`ALTER TABLE minutas ADD COLUMN …`), `SagoDatabase(version = 3)`, `.addMigrations(...)`,
   `app/schemas/…/3.json` exportado.
6. UI del detalle: tarjeta «Resumen IA» con el texto guardado y botón para generarlo/regenerarlo;
   estados de carga y error con strings nuevos en `values/strings.xml` (nada hardcodeado).
7. Tests: `MinutaDetailViewModelTest` (éxito guarda y pinta; `502` pinta error; sin red conserva el
   texto), mapper, y `MinutaMigracionTest` v2→v3 (además del v1→v2 existente).
8. Verificar la migración real sobre una instalación con datos (no borrar la app): `adb install -r`
   y abrir el detalle.

**Verificación**

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebugAndroidTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest   # requiere emulador
```

**Criterio de salida:** generar el resumen en el detalle, verlo tras `force-stop` sin red, y la
migración v2→v3 aplicada sin perder minutas ni fotos.

**Evidencia:** `docs/evidencias/fase-5/wp23-*.png` y salida de tests.

**Estado 2026-12-04:** implementado y probado en el emulador. `generarResumen` persiste el texto con
`MinutaDao.guardarResumen` después de `guardarRespuestaServidor`, porque el `upsert` normal no debe
pisar `resumenIA` en cada refresco. El ViewModel bloquea la petición si `minuta.pendienteSync` y
expone `error_resumen_local`; `mensajeError` traduce además el código `AI_UNAVAILABLE` del `502`.
Cuando se probó, Render todavía servía `0.3.0-fase2`, así que la app solo ejercitó el `404`
(`wp23-error-backend-404.png`). Desde el deploy del 2026-12-04 el endpoint responde `200` en vivo,
pero la prueba **desde la app** quedó pendiente por no haber AVD activo al cierre. La migración v2→v3
se verificó en el dispositivo sembrando una base v2 real desde `2.json`, ya que el emulador se había
quedado sin la app instalada (`docs/evidencias/fase-5/wp23.md`).

---

### WP24 — Google Sign-In: cierre de la evidencia 3rd party (0.5 día) · **B** · revisor **A**

**Objetivo:** que la parte de Google Sign-In del criterio de 15 pts quede demostrada con evidencia
fechada y reproducible, sin repetir el desarrollo (ya está hecho desde Fase 3). El resto del criterio
lo aporta WP21 con Gemini.

**Tareas**

1. Registrar el SHA-1 **debug** de cada integrante en la app Android de Firebase y anotar el
   procedimiento en `docs/evidencias/fase-5/google-signin.md` (sin claves privadas).
2. Repetir en runtime, con capturas y log filtrado:
   - login real con una cuenta Google → `POST /auth/google` `200` con `rol`;
   - `GET /auth/me` `200` con `Authorization` (redactado en la evidencia);
   - logout → DataStore vacío y vuelta al login;
   - token inválido → `401` y sesión limpiada;
   - usuario `activo: false` → `403`.
3. Enlazar la evidencia previa de Fase 3 (`login-real-google.txt`, `logout.txt`, `401.txt`) y
   marcar en la rúbrica lo que ya estaba verificado.
4. Revisar que `app/google-services.json` no contenga secretos (es un identificador público) y que
   `googleWebClientId` siga siendo configurable por Gradle.

**Criterio de salida:** un tercero puede repetir el login con su propio SHA-1 y ver el `200` del
backend; las capturas existen y no hay tokens en el repo.

**Evidencia:** `docs/evidencias/fase-5/google-signin.md` + `wp24-*.png`.

**Resultado (2026-12-04):** hecho. `POST /auth/google` `200`, `GET /auth/me` `200` tras `force-stop`,
`401` con la firma del token invalidada (una sola petición, sin bucle) y logout con DataStore de 1328
a 0 bytes. Cinco capturas (`wp24-01…05`) y `wp24-logcat.txt` filtrado, sin `Authorization` ni `eyJ…`.
No se repitió el `403` de usuario inactivo: exige editar Firestore y no hay endpoint para reactivar la
cuenta; queda cubierto por los tests de backend y el `403` de rol de Fase 3
(`docs/evidencias/fase-3/a3-operador-runtime.txt`).

---

### WP25 — `docs/AI_USAGE.md` (0.5 día) · **C** · revisor **B**

**Objetivo:** ganar el extra **IA documentada (+3)** con uso real, no con un texto genérico.

**Tareas**

1. Crear `docs/AI_USAGE.md` con esta estructura:
   - herramienta(s) usada(s) y política del equipo (qué se revisa a mano, qué no se pega);
   - **6–8 prompts reales** usados en el proyecto, cada uno con: objetivo, prompt (resumido si
     contiene datos), resultado, decisión tomada, archivos/diffs y commit;
   - sección **Gemini**: prompt de sistema, entrada/salida, límites, manejo de errores, coste/cuota,
     privacidad y qué se revisó humanamente;
   - sección de errores/limitaciones de la IA y cómo se detectaron (enlazar el `bug-hunter` si se usó).
2. Cada integrante aporta al menos 2 prompts propios con su commit real; **no se inventan** prompts
   ni commits.
3. Enlazar `docs/AI_USAGE.md` desde `docs/EVIDENCIAS.md` y desde el README raíz (cuando exista en
   Fase 7).

**Criterio de salida:** el documento explica el uso de IA con evidencia verificable y cubre también
la funcionalidad de Gemini del WP21.

**Evidencia:** el propio `docs/AI_USAGE.md` + capturas de las herramientas.

**Resultado (2026-12-04):** `docs/AI_USAGE.md` escrito solo con peticiones y commits que ocurrieron
(los casos 1–8, con `db4f6ad`, `014f1`/`wp13-build-fix.txt`, `4f8c1`, `46013`, `0d961`, `aee76`,
`6f56d`, `14fe8` y `fb320`). Cada caso separa «resultado de la IA» de «decisión humana». La sección
de Gemini documenta el prompt de sistema textual, la entrada sin PII, la caché, los límites y el
`502 AI_UNAVAILABLE`, y repite que **no hubo llamada en vivo**. Queda un aviso explícito para que
Jonathan y Bryan añadan sus propios prompts con commit real; no se rellenan por ellos.

---

### WP26 — QA, evidencias y cierre de Fase 5 (0.5 día) · **C** · revisor **B**

1. Postman: requests de `POST /minutas/{id}/resumen` y `GET /eventos`, más el negativo `403` con
   token de operador; ejecutar **newman** contra Render y guardar la salida.
2. `docs/evidencias/fase-5/README.md` con índice: `gemini.md`, `colas.md`, `google-signin.md`,
   `wp2*.png`, `wp22-*.log`, `tests.txt`, `newman.txt` y el snapshot `openapi.json`.
3. Re-ejecutar la verificación completa:
   - Android: `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `connectedDebugAndroidTest`.
   - Backend: `typecheck`, `typecheck:scripts`, `build`, `test`.
   - Web: `lint`, `build` (no cambia, pero no debe romperse).
4. Actualizar documentos:
   - `docs/PLAN_CUMPLIMIENTO_RUBRICA.md`: 3rd party 15/15, IA +3, colas +3 y checklist;
   - `docs/MODELO_DATOS.md`: `resumenIA` y `eventos` ya implementados con su forma real;
   - `docs/FASE_0_PLAN.md`: `F5-01`…`F5-04` cerrados;
   - `AGENTS.md`: estado de Fase 5, variables nuevas, comandos y evidencias;
   - este `docs/FASE_5_PLAN.md`: estado real de cada WP (sin maquillar).
5. Tag `v0.5.0-fase5` **solo con confirmación del usuario**, sobre el commit de cierre.

**Criterio de salida:** Checkpoint 5 completo y reproducible; nada de secretos, `logcat` crudo,
`.idea/misc.xml` ni `.env` en el commit.

**Resultado (2026-12-04):** hecho todo lo que no depende del panel de Render.
Postman pasó de 24 a **29 requests**: `POST /minutas/{{minutaId}}/resumen` y `GET /eventos` (de
WP21/WP22) más `GET /eventos` con `tokenOperador` → `403`, con pre-request que exige el token.
Verificación completa en `docs/evidencias/fase-5/tests.txt`: backend 138/138, Android 68 unitarias +
32 instrumentadas (estas últimas ejecutadas antes de este commit, sin cambios de código desde
entonces), `lintDebug` 0 errores/37 warnings y web `lint`+`build` en verde. Índice en
`docs/evidencias/fase-5/README.md`. **No se ejecutó newman contra Render** porque los endpoints
nuevos devolverían `404` hasta el deploy; queda como paso posterior. El tag `v0.5.0-fase5` se creó
y publicó después en `a708b` (2026-12-04), con confirmación del usuario.

---

## 5. Orden, dependencias y calendario

```
F5.0 ──► WP20 ──► WP21 ──► WP23 ──► WP26
          │        │        ▲
          ├──────► WP22 ─────┘
          │
          └──► WP24 (independiente)      WP25 (se escribe en paralelo)
```

| WP | Autor | Depende de | Bloquea a | Día |
|---|---|---|---|---|
| F5.0 | A+B+C | — | todo | 0.5 h |
| WP20 | A | F5.0 | WP21, WP22 | 0.5 |
| WP21 | A | WP20 | WP23, WP25, WP26 | 1 |
| WP22 | A | WP20 | WP25, WP26 | 1 |
| WP23 | B | WP21 (contrato) | WP26 | 1 |
| WP24 | B | — | WP26 | 0.5 |
| WP25 | C | WP21/WP22 (diffs) | WP26 | 0.5 |
| WP26 | C | todo | tag | 0.5 |

**Calendario sugerido (3 integrantes en paralelo):**

| Día | A | B | C |
|---|---|---|---|
| 1 (mañana) | WP20 | DTO + Room v3 (WP23a) | Recopilar prompts (WP25) |
| 1 (tarde) | WP21 | UI + tests (WP23b) | Redactar `AI_USAGE.md` (WP25) |
| 2 (mañana) | WP22 | WP24 (login) | Postman + newman (WP26a) |
| 2 (tarde) | Deploy + verificación en vivo | Prueba end-to-end del resumen | Evidencias (WP26b) |
| 3 | Apoyo a QA | Apoyo a QA | Cierre, docs y tag |

**Regla de oro:** primero el criterio obligatorio (3rd party ya ganado + Gemini visible), después
los extras. Si el tiempo aprieta, la cola se puede demostrar con el consumidor en el mismo proceso y
el fallback documentado; no se recorta la evidencia de Gemini ni la de Google Sign-In.

---

## 6. Checkpoint 5 — fin de Fase 5

- [x] `POST /api/v1/minutas/{id}/resumen` devuelve `200` con un resumen real de Gemini y guarda
      `resumenIA`, `resumenIAAt` y `resumenIAModelo` en Firestore (2026-12-04,
      `gemini-3.5-flash-lite`, 39 palabras; `wp21-resumen.json`).
- [x] La segunda llamada sin `forzar` devuelve el resumen cacheado **sin** llamar a Gemini (0.36 s,
      mismo `resumenIAAt`); con `forzar=true` lo regenera (cambió el timestamp y el texto).
- [x] El resumen se ve en el detalle de Android, se guarda en Room v3 y sobrevive a un reinicio sin
      red; la migración v2→v3 está probada. **Hecho:** resumen real «Generar»/«Regenerar» contra
      Render y persistencia tras `force-stop` (`wp23-resumen-real.txt`); migración probada antes.
- [x] Crear una minuta publica **un** `minuta.creada`; autorizar/rechazar publica **un** evento; el
      consumidor escribe `eventos/{id}` y hace `ack`; `/eventos` lo devuelve con
      `origen: "rabbitmq"` y `403` para operador.
- [ ] Evidencia de CloudAMQP, log del consumidor y `/eventos` guardada en
      `docs/evidencias/fase-5/`. **Parcial:** `/eventos` y el `403` están guardados
      (`wp22-eventos*.json`); no hay captura del panel de CloudAMQP ni log del consumidor.
- [x] Google Sign-In con evidencia completa (login, `200`, logout, `401`). El `403` de inactivo está
      cubierto con tests y no se probó en runtime para no desactivar la única cuenta real.
- [x] `docs/AI_USAGE.md` con 6–8 prompts reales y la sección de Gemini (8 casos; pendiente que
      Jonathan y Bryan aporten 2 prompts propios).
- [x] Swagger `0.5.0-fase5` con los paths/esquemas nuevos; newman **29/29 requests y
      58/58 assertions** contra Render (`newman.txt`).
- [x] `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `connectedDebugAndroidTest`, `npm run
      typecheck`, `typecheck:scripts`, `build`, `test`, `web lint` y `web build` en verde.
- [x] Sin secretos, `.env`, `backend/backups/`, `logcat` crudo ni `.idea/misc.xml` en los commits.
- [x] Tag `v0.5.0-fase5` creado y publicado **con confirmación del usuario** (`a708b`, 2026-12-04).

---

## 7. Riesgos y mitigaciones

| Riesgo | Nivel | Mitigación |
|---|---|---|
| Render free duerme y Gemini tarda en responder | Alto | timeout de 15 s, `502` claro, botón de reintento, calentar el servicio antes de la demo y video de respaldo |
| Cuota o coste de Gemini | Medio | `gemini-3.5-flash-lite`, `maxOutputTokens` bajo, caché en Firestore y `forzar` solo cuando se necesite |
| CloudAMQP free limita conexiones/mensajes | Medio | una sola conexión con canal compartido, `prefetch(1)`, cola durable y `EVENTOS_MODO=firestore` como respaldo |
| El consumidor tumba la API | Alto | consumidor aislado en `eventos.consumer.ts`, errores capturados, reconexión con backoff, `SAGO_CONSUMER=off` en tests |
| Eventos duplicados por reintentos | Medio | `messageId`/id determinista + `create` idempotente en `eventos/{id}` + `ack` tras escribir |
| `POST /minutas` idempotente publica doble | Medio | publicar solo si `creada=true`; test explícito del doble `POST` con `idLocal` |
| Fuga de la API key de Gemini o de la URL de CloudAMQP | Alto | solo variables de entorno, `.env` ignorado, `sync: false` en Render, `grep` de secretos en el DoD |
| La migración Room v3 pierde datos | Alto | `ALTER TABLE`, `MigrationTestHelper` v2→v3 y prueba real con `adb install -r` |
| El APK viejo se rompe con los campos nuevos | Bajo | campos opcionales + `ignoreUnknownKeys = true` ya configurado |
| Un integrante concentra los commits (15 pts de Git) | Alto | reparto de §3.6, 2 PRs por integrante y revisión cruzada obligatoria |
| La demo depende de un broker externo | Medio | fallback a Firestore documentado + evidencia con `origen: "rabbitmq"` + capturas de CloudAMQP |

---

## 8. Comandos de verificación (raíz del repo)

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"

.\gradlew.bat assembleDebug
.\gradlew.bat assembleDebugAndroidTest
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest        # requiere emulador
```

Backend:

```powershell
cd backend
npm.cmd run typecheck
npm.cmd run typecheck:scripts
npm.cmd run build
npm.cmd test
npm.cmd test -- tests/minutas.test.ts          # solo el contrato de minutas
```

Web (no cambia, pero no debe romperse):

```powershell
cd app\web
npm.cmd run lint
npm.cmd run build
```

Comprobaciones de seguridad antes de commitear:

```powershell
# No debe haber secretos ni tokens en el diff
git diff --cached | Select-String -Pattern "AIza|GEMINI_API_KEY=|amqps://|eyJ|Bearer "
# La UI no toca Firestore (regla de la rúbrica)
Get-ChildItem app\src\main -Recurse -Filter *.kt | Select-String 'FirebaseFirestore'
```

---

## 9. Evidencias de la fase (`docs/evidencias/fase-5/`)

| Archivo | Qué demuestra |
|---|---|
| `README.md` | Índice de la fase y comandos de reproducción |
| `gemini.md` | Contrato, prompt, decisión de caché y verificación en vivo |
| `wp21-resumen.json` | Respuesta real de `POST /minutas/{id}/resumen` (sin tokens) |
| `wp21-verificacion.txt` | Modelo, timestamp, número de palabras y prueba de caché |
| `wp21-*.png` | No se capturó el endpoint por `curl`; el resumen se ve en `wp23-resumen-real.png` |
| `wp23-resumen-real.png` / `.txt` | Resumen real «Generar»/«Regenerar» desde la app y persistencia tras reiniciar |
| `colas.md` | Topología, productor, consumidor, fallback y prueba real |
| `wp22-cloudamqp.png` | **No disponible:** sin acceso al panel; sustituido por `origen: "rabbitmq"` |
| `wp22-eventos.json` | Salida real de `GET /eventos` con `origen: "rabbitmq"` |
| `wp22-eventos-tipo.json` | Filtro `tipo=minuta.creada` con el índice compuesto `READY` |
| `wp22-eventos-403.txt` | Negativos: operador recibe `403` en `/eventos` y `/usuarios` |
| `google-signin.md` y `wp24-*.png` | Login real, `200`, logout y `401` |
| `tests.txt` | Salida de Android, backend, web, IA/colas en vivo y newman |
| `newman.txt` | Colección Postman contra Render: 29/29 requests, 58/58 assertions |
| `deploy-verificacion.txt` | `0.5.0-fase5`, 14 paths, `401` sin token e índice `READY` |

---

## 10. Definición de terminado (DoD de la fase)

1. Checkpoint 5 completo, con evidencia real y fechada; nada inventado.
2. `docs/AI_USAGE.md` publicado y enlazado desde el índice de evidencias.
3. `AGENTS.md`, `PLAN_CUMPLIMIENTO_RUBRICA.md`, `MODELO_DATOS.md`, `FASE_0_PLAN.md` y este plan
   actualizados con el estado **verificado**.
4. Dos PRs por integrante revisados por otro integrante (autor + revisor reales en GitHub), sin push
   directo a `master`.
5. Sin secretos, `logcat` crudo, `.env`, `backend/backups/` ni `.idea/misc.xml` en los commits.
6. Tag `v0.5.0-fase5` creado y publicado solo con confirmación del usuario. **Hecho** en `a708b`
   (2026-12-04) tras verificar el resumen desde la app.
