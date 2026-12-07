# Uso de IA en SAGO Minutas

**Última actualización:** 2026-12-04
**Rama:** `CopiaHugo`
**Alcance:** cómo se usó IA para construir el proyecto y cómo se usa IA **dentro** del producto
(Gemini en el backend). No incluye claves, tokens ni datos personales.

> Regla de este documento: solo se registran peticiones y resultados que ocurrieron. Cuando la
> petición original no está disponible palabra por palabra se marca como **paráfrasis**; no se
> inventan prompts, respuestas ni commits.

---

## 1. Herramientas y política del equipo

| Herramienta | Uso | Dónde |
|---|---|---|
| **OpenCode** (agente de código) | Implementar, refactorizar, ejecutar suites, redactar documentación y preparar evidencias | Repositorio local, sesiones de desarrollo |
| **Gemini 2.5 Flash** | Generar el resumen de una minuta **en tiempo de ejecución** | `POST /api/v1/minutas/{id}/resumen` |
| **Skill `bug-hunter`** | Auditoría de código con reproducción y diagnóstico | WP9 (Fase 2) |

**Política acordada:**

1. La IA **propone**, la persona **revisa el diff y decide**. Todo commit lo firma una persona del
   equipo; ninguno se acepta sin leerlo.
2. Nada de secretos en los prompts: ni `FIREBASE_SERVICE_ACCOUNT_BASE64`, ni `GEMINI_API_KEY`, ni
   `RABBITMQ_URL`, ni tokens de sesión. Los logs que se comparten se filtran (`Authorization`,
   `eyJ…` y cuerpos con credenciales fuera).
3. No se acepta código sin compilar ni evidencia sin ejecutar. Si algo no se pudo probar, se dice
   explícitamente («pendiente», «no verificado en vivo»).
4. La IA no decide el alcance ni la arquitectura: eso sale de `docs/FASE_*_PLAN.md` y de la rúbrica.
5. El único punto donde la IA es parte del producto es Gemini, y está acotado (ver §3): entrada sin
   PII, salida validada, error controlado y caché en Firestore.

---

## 2. Casos reales (peticiones registradas)

### Caso 1 — Auditoría de WP9 con `bug-hunter`

- **Fecha:** 2026-11-29.
- **Petición (paráfrasis):** «Audita el contrato OpenAPI y el código de la Fase 2 con `bug-hunter`
  y documenta los bugs reproducibles antes de cerrar WP9».
- **Resultado:** 10 bugs confirmados. El más grave: el contrato documentaba `fecha` como ISO cuando
  la API real devuelve `dd/mm/yyyy`; también faltaban `413` en endpoints con body, la subida de foto
  escribía en Storage antes de validar la minuta y el fixture de Postman no era un PNG real.
- **Decisión humana:** se corrigieron todos en `db4f6ad` (contrato, `Minuta.ubicacion` nullable,
  validación previa de la minuta, `fixturesDir`, evidencias regeneradas) y se añadió un test de
  regresión para la subida.
- **Evidencia:** `docs/API_CONTRACT.md`, `docs/evidencias/fase-2/` y el propio commit `db4f6ad`.

### Caso 2 — Reparar el tip de WP13 que no compilaba

- **Fecha:** 2026-12-02.
- **Petición (paráfrasis):** «El tip `014f1` de WP13 no compila; encuéntralo y déjalo en verde sin
  reescribir el trabajo».
- **Resultado:** faltaban imports (`LaunchedEffect`, `height`), `LocalActivity` y `toRequestBody`;
  el fake del test Compose seguía con la firma vieja de `subirFoto(id)`. La IA localizó los errores
  ejecutando `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` y `lintDebug`.
- **Decisión humana:** se aplicaron las correcciones mínimas, se borró el `minutascreen.kt` legacy
  (ya sin uso) y se creó `navigation/PantallaCargando.kt`.
- **Evidencia:** `docs/evidencias/fase-3/wp13-build-fix.txt`.

### Caso 3 — Fase 4: Room y UI local-first (WP15/WP16)

- **Fecha:** 2026-12-03/04.
- **Petición (paráfrasis):** «Implementa Room como fuente local (una tabla con `pendienteSync`), con
  esquema exportado y migraciones, y pinta la lista desde Room mientras se refresca contra la API».
- **Resultado:** `MinutaEntity`, `MinutaDao`, `SagoDatabase`, `DatabaseModule`, mappers y el esquema
  `1.json`; después la UI local-first sin pisar filas pendientes.
- **Decisión humana:** una sola tabla con flag en lugar de dos listas; el `id` local pasa a ser el
  `idLocal` que envía el cliente. Se revisó que la UI no tocara Firestore.
- **Evidencia:** commits `4f8c1` y `46013`; `docs/evidencias/fase-4/room-schema.md`.

### Caso 4 — Sincronización idempotente con WorkManager (WP17)

- **Fecha:** 2026-12-04.
- **Petición (paráfrasis):** «Sincroniza las minutas pendientes con WorkManager; reintenta con red o
  5xx, detente con 401 y marca `errorSync` con el resto de 4xx; el `POST` debe ser idempotente».
- **Resultado:** `SincronizadorWorkManager`, `SyncPendientesWorker` (unique work `sync-minutas`),
  `idLocal` en el backend y `SincronizadorPendientes` con la política de reintentos.
- **Decisión humana:** el `401` no entra en bucle; un `4xx` de negocio se muestra en la lista con el
  error, no se reintenta para siempre. Se probó sin red y con reinicio.
- **Evidencia:** commits `0d961` y `aee76`; `docs/evidencias/fase-4/wp17-sincronizacion.md`.

### Caso 5 — Foto real offline y Coil (WP18)

- **Fecha:** 2026-12-04.
- **Petición (paráfrasis):** «Guarda la foto en local aunque no haya red, súbela al sincronizar y
  muéstrala con Coil; la cámara debe funcionar con FileProvider».
- **Resultado:** `AlmacenFotos` (JPEG 1280 px), `AdjuntarFotoUseCase`, `fotoPendiente` en Room,
  subida diferida en el sincronizador, `FileProvider` y `file_paths.xml`, Coil 3.4.0.
- **Decisión humana:** no subir Coil a 3.6.x porque su AAR exige `compileSdk 37` (el proyecto usa
  36.1); la foto se reescribe a JPEG para no arrastrar EXIF/HEIC.
- **Evidencia:** commit `6f56d`; `docs/evidencias/fase-4/wp18-foto.md`.

### Caso 6 — Integrar WP20–WP23a y reparar los fakes

- **Fecha:** 2026-12-04.
- **Petición (paráfrasis):** «Integra los commits de Fase 5 que llegaron de `sagochapu` y deja el
  proyecto compilando con sus tests».
- **Resultado:** el código entrante no compilaba `assembleDebugAndroidTest` (`FakeMinutaApi` sin
  `generarResumen`, `FakeMinutaDao` sin `guardarResumen`). La IA completó los fakes, exportó
  `app/schemas/…/3.json` y verificó 138 tests de backend y 61 de Android.
- **Decisión humana:** se aceptó el diseño de Jonathan (Gemini con `fetch` + `AbortController`,
  colas con `amqplib`) y se documentó que Render seguía en `0.3.0-fase2`.
- **Evidencia:** commit `14fe8`; `docs/FASE_5_PLAN.md` §0.

### Caso 7 — Completar WP23 (resumen IA en la app)

- **Fecha:** 2026-12-04.
- **Petición (textual):** «Completar WP23».
- **Resultado:** `MinutaRepository.generarResumen`, `GenerarResumenUseCase`,
  `MinutaDetailViewModel` (`generandoResumen`/`errorResumen`, bloqueo de `pendienteSync`), tarjeta
  «Resumen IA» con Generar/Regenerar, traducción de `AI_UNAVAILABLE`, 7 tests nuevos y el caso
  instrumentado v2→v3.
- **Decisión humana:** persistir el resumen después de `guardarRespuestaServidor` (el upsert normal
  no debe pisarlo); bloquear la petición si la minuta aún no existe en el servidor; no inventar una
  prueba en vivo: se documentó que el emulador solo alcanzó el `404` de Render.
- **Evidencia:** commit `fb320`; `docs/evidencias/fase-5/wp23.md` y `wp23-tests.txt`.

### Caso 8 — Cerrar lo pendiente de Fase 5

- **Fecha:** 2026-12-04.
- **Petición (textual):** «Empieza hacer lo que quede pendiente de la fase 5».
- **Resultado:** evidencia runtime de Google Sign-In (`wp24-*.png`), este documento, índice de
  evidencias, petición negativa de Postman y actualización de la rúbrica con lo que **sí** está
  probado y lo que sigue pendiente de deploy.
- **Decisión humana:** no marcar 15/15 ni +3 de colas mientras Render no sirva `0.5.0-fase5`; el
  `403` de usuario inactivo se deja documentado con su test de backend, sin desactivar la única
  cuenta real de pruebas (no hay endpoint para reactivarla).
- **Evidencia:** commits de cierre de Fase 5 y `docs/evidencias/fase-5/README.md`.

### Caso 9 — Verificar el deploy de Fase 5 en vivo

- **Fecha:** 2026-12-04.
- **Petición (textual):** «listo ya puse todo en render ya checa bien que todo funcione».
- **Resultado:** smoke test de Render (`0.5.0-fase5`, 14 paths, `401` sin token), comprobación del
  índice `eventos` en `READY`, resumen real con `gemini-3.5-flash-lite`, eventos con
  `origen: "rabbitmq"`, `403` de operador y newman completo (29/29 requests, 58/58 assertions).
- **Decisión humana:** aceptar el cambio de modelo a `gemini-3.5-flash-lite` (el 2.5 ya no existe para
  claves nuevas) y no marcar la fase como cerrada hasta ver el `200` real y newman en verde.
- **Evidencia:** `docs/evidencias/fase-5/deploy-verificacion.txt`, `wp21-resumen.json`, `wp22-eventos.json`
  y `newman.txt`.

> **Pendiente del equipo:** la rúbrica pide 2 prompts por integrante. Aquí están los casos
> registrados en este repositorio; Jonathan y Bryan deben añadir los suyos con su commit real antes
> de la entrega. No se rellenan por ellos.

---

## 3. Gemini dentro del producto (WP20/WP21)

### 3.1 Prompt de sistema (textual, `backend/src/config/gemini.ts`)

```
Redacta un resumen profesional en espanol, en un solo parrafo de maximo 90 palabras,
usando unicamente los datos proporcionados. No inventes clientes, fechas ni actividades.
No incluyas correos, telefonos ni identificadores internos.
```

### 3.2 Entrada y salida

- **Entrada** (`EntradaResumen`): `clienteNombre`, `vendedorNombre`, `fecha`, `hora`,
  `actividades[]`, `detalles`. Se construye con `entradaResumenDeMinuta`, que **excluye** `uid`,
  email, foto y ubicación.
- **Salida:** un párrafo de texto. Se descartan las partes con `thought: true` (el «thinking» de
  Gemini 2.5 no debe filtrarse al usuario), se recorta y se rechaza si supera **1200 caracteres**.
- **Persistencia:** `resumenIA`, `resumenIAAt` y `resumenIAModelo` en Firestore; la app los guarda
  en Room (v3) para verlos sin red.

### 3.3 Límites y manejo de errores

| Situación | Comportamiento |
|---|---|
| Sin `GEMINI_API_KEY` | El generador falla en la primera llamada y el endpoint responde `502 AI_UNAVAILABLE` |
| Timeout (`GEMINI_TIMEOUT_MS`, 15000 ms) | `AbortController` cancela; `502` con mensaje genérico |
| Respuesta vacía o demasiado larga | Se rechaza y se responde `502`; no se guarda nada |
| `forzar: false` y ya hay resumen | Se reutiliza el de Firestore (caché), sin llamar a Google |
| `forzar: true` | Se regenera y se sobrescribe |
| Fallo de Google | La respuesta cruda **no** se reenvía al cliente; en los logs solo queda el código HTTP |

### 3.4 Coste, cuota y privacidad

- Se usa la API pública de Google AI Studio con la capa gratuita; la cuota exacta depende del
  proyecto de Google y **no se documenta aquí como cifra**.
- La caché evita regenerar el mismo resumen y reduce llamadas.
- La clave vive solo en el entorno del backend (`GEMINI_API_KEY`), nunca en la app ni en el repo.
- El modelo solo ve datos operativos de la minuta; no ve identidad, correo ni la foto.
- **Revisión humana:** se revisaron el prompt, los límites (palabras, caracteres, timeout), la
  exclusión de PII y los tests con `fetch` simulado (`backend/tests/gemini.test.ts`, 6/6).

### 3.5 Estado real

Implementado y probado con simulaciones (138 tests de backend en verde) y, desde el 2026-12-04,
**verificado en vivo**: Render sirve `0.5.0-fase5` y `POST /minutas/{id}/resumen` responde `200` con
`gemini-3.5-flash-lite` (39 palabras; la segunda llamada sin `forzar` sale de caché en 0.36 s).
Evidencia en `docs/evidencias/fase-5/wp21-resumen.json` y `wp21-verificacion.txt`.

> Durante el deploy, `gemini-2.5-flash` respondió `404` («no longer available to new users»). Se
> migró el modelo a `gemini-3.5-flash-lite` en código, `render.yaml`, OpenAPI y documentación.

---

## 4. Errores y limitaciones de la IA detectados

| Caso | Qué pasó | Cómo se detectó | Corrección |
|---|---|---|---|
| `014f1` (WP13) | El asistente borró un import en uso y dejó firmas viejas en los tests | `assembleDebug` / `assembleDebugAndroidTest` | Correcciones mínimas + evidencia (`wp13-build-fix.txt`) |
| Contrato WP9 | Documentaba `fecha` ISO y la API devuelve `dd/mm/yyyy` | Auditoría `bug-hunter` | Contrato corregido y snapshot regenerado (`db4f6ad`) |
| Fakes de Fase 5 | El código entrante añadió métodos a la interfaz sin actualizar los fakes | `assembleDebugAndroidTest` | Fakes completados (`14fe8`) |
| Versión de Coil | La última versión exige `compileSdk 37` | Metadatos del AAR / lint | Fijar 3.4.0 (`gradle/libs.versions.toml`) |
| Caché del resumen | Un `upsert` normal podía pisar `resumenIA` al refrescar | Revisión del flujo de Room | `guardarResumen` separado (`fb320`) |
| Falsa sensación de «probado» | El endpoint existe en el repo pero no en Render | `GET /openapi.json` → `0.3.0-fase2` | Se documenta como pendiente hasta el deploy; desde el 2026-12-04 Render sirve `0.5.0-fase5` y el resumen responde `200` |
| Modelo de Gemini retirado | `gemini-2.5-flash` devolvía `404` y el endpoint `502` | Prueba directa a `generateContent` con la clave real | Migrar a `gemini-3.5-flash-lite` en código, `render.yaml` y OpenAPI |
| Evidencia con mojibake | El primer `wp21-resumen.json` guardó «atendiA3» en vez de «atendió» | Revisión del JSON con `node` antes de commitear | Re-leer la respuesta como UTF-8 y regenerar la evidencia; nunca publicar texto corrupto |
| newman con `409` en `POST /usuarios` | El email fijo ya existía y arrastraba un `TypeError` en cascada | Salida de newman | Usar `{{$randomEmail}}` en el body |
| Tests instrumentados | `connectedDebugAndroidTest` desinstala la app al terminar y borra sus datos | Observado el 2026-12-04 | Reinstalar y no usar la app como almacén de evidencias |

**Lección:** la IA acelera mucho, pero no sustituye la ejecución. Los tres fallos de compilación y el
contrato desalineado se detectaron **ejecutando** (`assemble*`, `test`, `lint`, newman), no leyendo.

---

## 5. Cómo se revisa una propuesta de IA en este proyecto

1. ¿Compila? `assembleDebug` + `assembleDebugAndroidTest` (Android) o `typecheck`/`build` (backend).
2. ¿Pasan los tests? `testDebugUnitTest` / `npm test`; si toca Room, `connectedDebugAndroidTest`.
3. ¿Lint limpio? `lintDebug` sin errores nuevos.
4. ¿Toca contrato? `openapi.yaml` es la fuente de verdad y se regenera el snapshot.
5. ¿Toca seguridad? Sin secretos, sin tokens en logs, sin reglas abiertas, sin PII a Gemini.
6. ¿La evidencia es real? Fecha, comando, salida y captura; si no se ejecutó, se dice.

Referencias: `docs/API_CONTRACT.md`, `docs/MODELO_DATOS.md`, `docs/evidencias/` y
`docs/FASE_5_PLAN.md`.
