# AGENTS.md — SAGO Minutas

Android app (Kotlin + Jetpack Compose) for field "minutas" (tire-service visit reports), plus a
standalone React/Vite admin dashboard in `app/web`. A Node/TypeScript REST API now exists in
`backend/` and is the source of truth for business data; it is deployed at
`https://sago-api.onrender.com`.

`docs/PLAN_CUMPLIMIENTO_RUBRICA.md` is the overall roadmap and scoring plan — it describes the
**target**, not always the current code. Fase 2 is closed. Fase 3 is in its closing stretch (WP14
pending). **Fase 4 is complete** (offline + Room + foto): F4.0 and WP15–WP19 are done and verified;
read `docs/FASE_4_PLAN.md` and `docs/evidencias/fase-4/README.md`. Read `docs/FASE_3_PLAN.md` for
WP11–WP14 and `docs/evidencias/fase-3/README.md` for what was actually verified. **Fase 5** (3rd
party, IA y colas) is **closed in code and verified live** against Render `0.5.0-fase5` on
2026-12-04/05: Gemini responds `200` with `gemini-3.5-flash-lite` (cached), RabbitMQ writes events
with `origen: "rabbitmq"` and newman passes 29/29 requests with 58/58 assertions. WP23 (Android
resumen IA) is complete and verified end-to-end: the real summary was generated and regenerated
**from the app** on `Pixel_10` against Render and survived `force-stop` (repository, use case,
ViewModel, «Resumen IA» card, v2→v3 migration and 68 unit + 32 instrumented tests). The tag
`v0.5.0-fase5` is created and pushed on `a708b` (2026-12-04, with the user's confirmation). Read `docs/FASE_5_PLAN.md`, `docs/DEPLOY_FASE_5.md` and
`docs/evidencias/fase-5/`.

**Last verified against the repo:** 2026-12-05 (branch `feature/fase6-panel-gps`, commit `32bc6`, Fase 6:
panel web, GPS, idioma and CI; see `docs/evidencias/fase-6/`). Before that, 2026-12-04 (branch `CopiaHugo`; WP17, WP18 and WP19 verified
end-to-end on `Pixel_10` with backend `0d961` deployed in Render — see
`docs/evidencias/fase-4/wp17-sincronizacion.md`, `wp18-foto.md` and `wp19-demo.md`; WP23 verified
end-to-end on `Pixel_10` — 68 unit + 32 instrumented tests, v2→v3 migration, the `404` error path and
the real summary generated/regenerated from the app, see `wp23.md` and `wp23-resumen-real.txt`; Fase 5
verified live — deploy `0.5.0-fase5`, newman 29/29 and Gemini `200`, see `deploy-verificacion.txt`,
`wp21-resumen.json`, `wp22-eventos.json` and `newman.txt`).
Check `git log -1` for the current HEAD, since this file is versioned too. Recent history: on
2026-11-30 `migrar:apply` ran and the Postman collection passed against Render; on 2026-12-01
`storage.rules`, `firestore.rules` and indexes were deployed, tag `v0.3.0-fase2` was created, and WP10
was merged from `sagochapu` (`6cd4e`). On 2026-12-02 WP13 arrived from `sagochapu` (tip `014f1`,
which did not compile and was fixed here). On 2026-12-02/03 the Fase 4 entry work (F4.0 A1–A3) was
verified on the emulator against Render, and WP15 (Room) was added. On 2026-12-04 WP19 closed Fase 4
with the airplane-mode demo (two minutas created offline, one with photo, restart without network and
automatic sync verified in the API and Firestore). On the same day the five Fase 5 commits from
`sagochapu` reached `CopiaHugo` (WP20–WP22 + Android data layer); they did not compile the test fakes
and were fixed here. On 2026-12-04 Render was redeployed by the user to `0.5.0-fase5`, the `eventos`
index reached `READY`, and the live checks passed: Gemini `200` with `gemini-3.5-flash-lite` (after
migrating from the retired `gemini-2.5-flash`), events with `origen: "rabbitmq"`, operator `403`, and
newman 29/29 requests / 58/58 assertions. The collection now uses `{{$randomEmail}}` in `POST
/usuarios` because a fixed email failed with `409` on reruns.

## Phase status

| Phase | Status | Evidence |
|---|---|---|
| Fase 0 — repo/backlog | Done | `docs/FASE_0_PLAN.md` |
| Fase 1 — API base + Google auth + Swagger + deploy | **Done**, tag `v0.2.0-fase1` on `a98bf` | `docs/FASE_1_PLAN.md`, `docs/API_CONTRACT.md`, `docs/EVIDENCIAS.md` |
| Fase 2 — business API + secure Firestore | **Done**, tag `v0.3.0-fase2`: WP6–WP9 + audit fixes, `migrar:apply`, QA newman 24/24, `storage.rules` y `firestore.rules`/índices desplegados (cliente directo `403`). Nota: capturas de consola y reviews formales pendientes | `docs/FASE_2_PLAN.md`, `docs/MODELO_DATOS.md`, `docs/evidencias/fase-2/README.md` |
| Fase 3 — Android refactor | **Closing (WP14 pending)**. Verified on the emulator against Render: gerente (A2) and operador + `403` (A3), see `docs/evidencias/fase-3/`. Previous status: WP10–WP13 delivered (WP13 arrived from `sagochapu`/`CopiaHugo` at tip `014f1` on 2026-12-02): Hilt/KSP, Retrofit/OkHttp/serialization, DataStore, Credential Manager, Firebase Auth, `auth/` flow, minutas CRUD (`listar`, `obtener`, `crear`, `cambiarEstatus`, `subirFoto`), `clientes` catálogo + `ClienteDropdown`, navegación por rol (operador → lista, gerente → bandeja `Pendiente`), detalle de minuta con subida de foto, y el `minutascreen.kt` legacy con Firestore **eliminado**. Ojo: `014f1` **no compilaba**; se corrigió el 2026-12-02 (imports `LaunchedEffect`/`height`, `LocalActivity`, `RequestBody` y el fake del test Compose) y se verificó en esta máquina: `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` (28 tests, 0 fallos) y `lintDebug` (0 errores, 34 warnings) en verde. WP14 (DoD final, más tests de UI Compose y ejecutar el test instrumentado nuevo) pending | `docs/FASE_3_PLAN.md`, `docs/evidencias/fase-3/README.md`, `docs/PLAN_CUMPLIMIENTO_RUBRICA.md` |
| Fase 4 — offline + Room + foto | **Done** (tag `v0.4.0-fase4` on `c0e08`, pushed 2026-12-04). F4.0 (A1 `connectedDebugAndroidTest` 9/9, A2 gerente en runtime, A3 operador + `403` en runtime), **WP15** (Room 2.8.5, `MinutaEntity`/`MinutaDao`/`SagoDatabase`, `DatabaseModule`, esquema exportado, `MinutaDaoTest` 6/6), **WP16** (UI local-first, integrado en `46013`), **WP17** (WorkManager + `idLocal`; verificado end-to-end el 2026-12-04 con Render `0d961`: `201`/`200` idempotente, offline sin `POST`, sincronización automática al volver la red y reinicio sin red), **WP18** (foto real offline + Coil 3.4.0; verificado el 2026-12-04: dos minutas creadas sin red con foto y sin `POST`, subida automática al volver la red con `fotoUrl` `200`, reinicio sin red con la foto local, captura con cámara y reintento visible) y **WP19** (demo y cierre; verificado el 2026-12-04: C sin foto y D con foto creadas sin red, `force-stop` + reapertura sin red, sincronización automática con `POST` `201` + foto `200`, `GET /minutas` y Firestore, `fotoUrl` `200 image/jpeg`; desviación: el catálogo sin caché obliga a un instante de red entre las dos creaciones) | `docs/FASE_4_PLAN.md`, `docs/evidencias/fase-4/README.md`, `docs/evidencias/fase-4/room-schema.md`, `wp16-offline.md`, `wp17-sincronizacion.md`, `sync-modo-avion.txt`, `wp17-errorsync.txt`, `wp18-foto.md`, `wp18-sync-log.txt`, `wp19-demo.md`, `wp19-verificacion.txt`, `wp19-sync-log.txt`, `wp19-tests.txt`, `wp19-0*.png`, `docs/evidencias/fase-3/a2-gerente-runtime.txt`, `docs/evidencias/fase-3/a3-operador-runtime.txt` |
| Fases 5–7 — extra, web, docs | **Fase 5 cerrada y verificada en vivo; 6–7 not started.** Fase 5 plan in `docs/FASE_5_PLAN.md` (3rd party + Gemini + RabbitMQ, reparto entre 3). **WP20–WP22** backend desplegado en Render `0.5.0-fase5` (14 paths): Gemini responde `200` con `gemini-3.5-flash-lite` y caché (`wp21-resumen.json`), RabbitMQ escribe eventos con `origen: "rabbitmq"` y el operador recibe `403` (`wp22-eventos*.json`), índice `eventos` `READY`. **WP23** completo y verificado end-to-end (repositorio, caso de uso, ViewModel, tarjeta «Resumen IA», 68 unitarios, 32 instrumentados, migración v2→v3 y **resumen real «Generar»/«Regenerar» desde la app** en `Pixel_10`, con persistencia tras `force-stop`; ver `wp23-resumen-real.txt`). **WP24** con evidencia runtime de Google Sign-In y **WP25** con `docs/AI_USAGE.md` (faltan 2 prompts de Jonathan y Bryan). **WP26** cerrado: Postman 29 requests, newman contra Render **29/29 requests y 58/58 assertions**, `tests.txt` y guía `docs/DEPLOY_FASE_5.md`; el tag `v0.5.0-fase5` quedó creado y publicado en `a708b` (2026-12-04). **Fase 6** en curso en la rama `feature/fase6-panel-gps` (commit `32bc6`, subida a `origin`, sin PR ni tag): **panel web contra la API** verificado en vivo (login gerente real, 31 minutas, validar/rechazar, resumen IA del servidor, PDF y CSV; sin Firestore ni claves de IA en el navegador), **GPS en Android** (permisos runtime, ubicación en la minuta, mapa en el detalle; `ProveedorUbicacionTest` 2/2 ejecutado solo), **idioma español/inglés** con AppCompat (selector en login, persistencia tras `force-stop`) y **workflows de CI** `android-ci`, `backend-ci`, `web-ci` escritos pero aún no ejecutados en GitHub. Pendiente: PR y protección de ramas (WP31), dominio del panel en CORS (`CORS_ORIGINS` en Render), verificar en la app una minuta aprobada desde el panel, rotar y restringir la API key web. Suites: Android 73 unitarios y 34 instrumentados (1 GPS omitido en suite), backend 138, web lint/build OK | `docs/FASE_6_PLAN.md`, `docs/evidencias/fase-6/` (README, `tests.txt`, `wp27-login.md`, `wp28-*.md`, `wp30-i18n.md`), `docs/FASE_5_PLAN.md`, `docs/DEPLOY_FASE_5.md`, `docs/AI_USAGE.md`, `docs/evidencias/fase-5/README.md`, `gemini.md`, `colas.md`, `google-signin.md`, `wp23.md`, `wp21-resumen.json`, `wp22-eventos.json`, `newman.txt`, `tests.txt`, `deploy-verificacion.txt`, `docs/PLAN_CUMPLIMIENTO_RUBRICA.md` §12 |

WP6–WP9 of `docs/FASE_2_PLAN.md` are implemented. WP6 adds
`backend/src/config/storage.ts`, `firestore.rules`, `storage.rules`, `firebase.json`,
`firestore.indexes.json`, `scripts/migrar-datos.ts` and `docs/MODELO_DATOS.md`; its `dry-run` ran
against real Firestore on 2026-11-24 (4 usuarios, 2 clientes, 7 minutas; 6 fotos pendientes;
0 escrituras). WP7 adds `backend/src/minutas/` and 5 endpoints under `/api/v1/minutas` (list with
filters/order/pagination, get by id, create, status change by gerente, photo upload), with
Firestore compatibility writes, a transactional `Pendiente → Autorizado|Rechazado` transition and
Storage uploads via `getBucket()`. WP8 adds `backend/src/clientes/`, `backend/src/metricas/` and
`backend/src/usuarios/usuarios.catalogo.*`, registering `/api/v1/clientes`, `/api/v1/usuarios`
and `/api/v1/metricas` in `app.ts`. WP9 (2026-11-29) expanded `backend/openapi.yaml` to
`0.3.0-fase2` (12 paths, 14 business operations, 20 schemas, `409`/`415` responses), rewrote
`docs/API_CONTRACT.md` for Fase 2, expanded the Postman collection to 24 requests in 6 folders and
added `docs/evidencias/fase-2/`.

A `bug-hunter` audit of WP9 found 10 confirmed bugs (1 high: `fecha` was documented as ISO while
the API returns `dd/mm/yyyy`); all were fixed in commit `db4f6ad` (pushed): real response formats in
the contract, `Minuta.ubicacion` with `type: object` + `nullable: true` + `allOf`, `413` on every
JSON-body endpoint, photo upload validating the minuta before writing to Storage (with regression
test), a real PNG fixture plus `fixturesDir` variable for Postman, and regenerated evidence. WP9's
deliverables are complete. Production `/docs/` and `/openapi.json` answer `200`, and the newman
collection was executed against Render on 2026-11-30 (24/24 requests, 48/48 assertions, 0 failures;
evidence in `docs/evidencias/fase-2/newman-produccion.txt`). Both rulesets are now active and the
OpenAPI contract passes Redocly lint (valid, 3 warnings).

**Fase 2 is closed** (tag `v0.3.0-fase2`): `migrar:apply` was executed successfully on 2026-11-30
(9 minutas, 2 clientes, 8 fotos, 5 usuarios saneados; backup in
`backend/backups/2026-11-30T20-30-45-050Z/`). On 2026-12-01 `storage.rules` was deployed (`fotoUrl`
`200`) and `firestore.rules` + indexes were deployed (`cloud.firestore` → ruleset `39374cb3…`;
anonymous read/write `403`; evidence in `docs/evidencias/fase-2/reglas-desplegadas.txt`). Render's
`ADMIN_EMAILS` is set to `qa@sagominutas.test` since 2026-12-01 (redeploy verified), so a first-time
admin login is stored as `gerente`; an existing Firestore `rol` still wins. The task-8 deviation
(legacy users have no `uid`/email to assign) remains documented in `docs/MODELO_DATOS.md`.

Fase 3 started with WP10 (2026-11-30/12-01), merged into `CopiaHugo` as `6cd4e`: Hilt/KSP,
Retrofit/OkHttp/serialization, DataStore, Credential Manager and Firebase Auth are wired, and the
new `auth/` flow replaces the plaintext-password `loginscreen.kt` (removed). On 2026-12-01 the
package tree **and** `applicationId` were renamed to `com.sago.minutas`: a new Firebase Android app
(`1:672807690917:android:d3ca2ef77f4cd0f38c234c`) was registered with this machine's debug SHA-1
and SHA-256, and `google-services.json` was regenerated keeping both package clients.
`docs/FASE_3_PLAN.md` already contains WP10, which was implemented by another team member, so treat
that section as the record of what exists and WP11–WP14 as the remaining roadmap.

WP13 (from another team member) reached `CopiaHugo` on 2026-12-02 as a fast-forward from `sagochapu`
(tip `014f1`): API-based minutas screens (`list/`, `form/`, `detail/`, `gerente/`), the `clientes`
catalog with `ClienteDropdown`, navigation by role and photo upload. **Its tip did not compile**: the
last commit deleted the `LaunchedEffect` import while keeping the call, and also missed `height`,
`androidx.activity.compose.LocalActivity` and OkHttp 4's `toRequestBody`. The fake repository in the
new Compose test still had the old `subirFoto(id)` signature, so `assembleDebugAndroidTest` failed
too. All of it was fixed on 2026-12-02, the legacy Firestore `uisago/screens/minutascreen.kt` was
deleted (its only remaining use was a "loading" screen, now `navigation/PantallaCargando.kt`), and
`assembleDebug` + `assembleDebugAndroidTest` + `testDebugUnitTest` (28 tests) + `lintDebug` pass on
this machine. `connectedDebugAndroidTest` was **not** re-run after WP13 (no emulator at the time).

## Build & run — Android

`java` is not on PATH. The Gradle wrapper needs the Android Studio JBR:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```

- Toolchain: Gradle 9.3.1, AGP 9.1.1, Kotlin 2.2.10, compileSdk 36.1, minSdk 24, Java 11 bytecode.
- `local.properties` (`sdk.dir`) is machine-specific and gitignored.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.
- WP10 adds `BuildConfig.API_BASE_URL` (default
  `https://sago-api.onrender.com/api/v1/`) and `BuildConfig.GOOGLE_WEB_CLIENT_ID` (from the
  `googleWebClientId` Gradle property). The real Web client ID is committed in `gradle.properties`
  (it is a public OAuth identifier, not a secret); override it with `-PgoogleWebClientId=...` and
  the API URL with `-PapiBaseUrl=...`.
- `app/google-services.json` now includes the debug SHA-1 (`371bd227…`) and its `oauth_client`
  entries (Android type 1 + Web type 3), so Credential Manager login works on this machine. Each
  team member must register their own debug SHA-1 in Firebase to test the real login.
- `android.disallowKotlinSourceSets=false` is set in `gradle.properties` so KSP can add generated
  sources under AGP 9's built-in Kotlin. It emits one experimental-option warning.
- WP18 adds `coil-compose`/`coil-network-okhttp` **3.4.0** and `androidx.exifinterface:1.4.2`
  (`gradle/libs.versions.toml`). Do not bump Coil to 3.6.x without raising `compileSdk` to 37:
  3.6.3's AAR declares `minCompileSdk=37` and this project uses `compileSdk 36.1` (3.4.0 declares
  35). The camera needs the `FileProvider` in `AndroidManifest.xml` (`${applicationId}.fileprovider`)
  and `res/xml/file_paths.xml`; without it `TakePicture` cannot hand the file to the camera app.
- Verified on 2026-12-02 on `CopiaHugo`: `assembleDebug`, `assembleDebugAndroidTest`,
  `testDebugUnitTest` (28 tests, 0 failures) and `lintDebug` (0 errors, 34 warnings) all pass;
  `git diff --check` is clean apart from Git's LF→CRLF notices. This verification is what proved
  that the WP13 tip `014f1` was **broken** (it did not compile) before its fixes were applied.
- WP11 verified on 2026-12-01: `HttpClientFactory` adds `HttpLoggingInterceptor` (`BODY` in debug,
  `Authorization` redacted) and 30 s connect/read/write timeouts; `DataStoreSessionManager` receives
  `DataStore<Preferences>` from Hilt (`SessionDataStore.kt` + `AppModule.provideSessionDataStore`).
  `testDebugUnitTest` passes with 28 tests (0 failures) on 2026-12-01 and `connectedDebugAndroidTest`
  ran 6 tests on `Pixel_10` (API 37) at WP11; after WP13 the suite has 9 `@Test` in 3 classes, which
  compile (`assembleDebugAndroidTest`) but were not executed again. `lintDebug` / `assembleDebug`
  are green. The login screen was confirmed
  with `uiautomator` after the refactor. The real Google login was verified on 2026-12-01 with
  `hugoponcegonzalez50@gmail.com`: `POST /auth/google` → `200` with `rol: "gerente"`, the session
  persisted in DataStore (1328 bytes) and, after `am force-stop`, `GET /auth/me` → `200` with
  `Authorization: ██` and the app opened directly on the minuta screen. Evidence in
  `docs/evidencias/fase-3/login-real-google.txt` and `sesion-restaurada.png`. Explicit logout and
  the runtime `401` path were verified later that day on the same AVD: "Cerrar sesión" takes
  DataStore from 1328 to 0 bytes and returns to login, and after `force-stop` the app does not
  auto-enter (no `/auth/me` call); for `401`, the ID token signature was invalidated in DataStore
  and the Firebase Auth user store deleted, so `GET /auth/me` → `401`, `refresh()` returned `null`,
  the session was cleared and the app returned to login in a single request with no crash. Evidence
  in `docs/evidencias/fase-3/logout.txt` and `401.txt` (plus `401-pantalla.png`; there is no logout
  screenshot because it came out corrupted and was discarded).
- `namespace` and `applicationId` are both `com.sago.minutas` since 2026-12-01. Firebase project
  `sago-minutas` now has a second Android app (`1:672807690917:android:d3ca2ef77f4cd0f38c234c`,
  display name `SAGO Minutas`) with the debug SHA-1 `371bd227…` and SHA-256 `ac25cfe0…`; the old
  `com.example.sgominutas` client stays in `google-services.json` so old builds don't break. Because
  the `applicationId` changed, the OS treats it as a new app: no inherited DataStore session.

## Build & run — backend / API (`backend/`)

Standalone Node 22 + TypeScript + Express 5 service named `sago-api`. It is **not** a Gradle module.

```powershell
cd backend
npm install                 # node_modules is gitignored and not committed
npm run dev                 # tsx watch src/server.ts
npm run typecheck           # tsc --noEmit
npm run typecheck:scripts   # tsc --noEmit -p tsconfig.scripts.json (scripts/)
npm run build               # tsc -p tsconfig.json -> dist/
npm test                    # vitest run
npm run migrar:dry-run      # tsx scripts/migrar-datos.ts --dry-run (read-only, needs Firebase creds)
```

On Windows with PowerShell execution policy blocking `npm.ps1`, use `npm.cmd` / `npx.cmd`.

- Entry points: `src/server.ts` (listen) and `src/app.ts` (router registration). `app.ts` already
  registers health, auth, minutas, clientes, usuarios catálogo and metricas; coordinate edits
  there to avoid merge conflicts.
- Structure today: `src/config/` (firebase Admin lazy init + `storage.ts` with `getStorage()`,
  `getBucket()` and `nombreBucket()`), `src/middlewares/` (`requiereAuth`, `requiereRol`, error
  handling), `src/auth/`, `src/routes/`, `src/types/`. Fase 2 adds `backend/scripts/` (migration),
  `src/minutas/` (types, adapter, schemas, repository, service, storage, controller, routes),
  `src/clientes/`, `src/metricas/`, `src/usuarios/usuarios.catalogo.*`, plus tests
  `datos-seguros.test.ts`, `minutas.test.ts` and `catalogos.test.ts`. WP7 added `multer`.
- `backend/openapi.yaml` is the **single source of truth** for Swagger. `/openapi.json` and `/docs/`
  are generated from it; don't hand-maintain a second copy.
- Tests: `backend/tests/health.test.ts`, `auth.test.ts`, `datos-seguros.test.ts`,
  `minutas.test.ts`, `catalogos.test.ts`, `gemini.test.ts` and `eventos.test.ts` — 7 files,
  **152 tests passing** as of 2026-12-06 (138 before the security hardening), using fake
  repositories, fake
  generators/queues and pure adapter functions (no live Firebase or broker in unit tests). They pass
  from `backend/` and from the repo root via
  `node backend/node_modules/vitest/vitest.mjs run --root backend`.
- Verified 2026-11-29 on `sagochapu` after integrating `CopiaHugo`: `npm install` (adds `multer`),
  `typecheck`, `typecheck:scripts`, `build` and `npm test` (104 tests). Re-verified 2026-11-29 on
  `feature/contrato-fase2` (`db4f6ad`) after the WP9 fixes: same four checks, `git diff --check`
  clean and the local server `/openapi.json` regenerating evidence byte-for-byte from `openapi.yaml`.
  Earlier verification on
  `CopiaHugo`: `createApp()` boots without Firebase credentials and protects the new routes with
  401. `migrar:dry-run` was executed against real Firebase with `GOOGLE_APPLICATION_CREDENTIALS`
  pointing to the service account outside the repo; it reported 4 usuarios, 2 clientes,
  7 minutas, 6 fotos pendientes, 0 fotos omitidas, 4 usuarios saneados, and wrote nothing.
  Verified 2026-11-30: `migrar:apply` (9/2/8/5) and the full Postman collection against Render
  (24/24 requests, 48/48 assertions). On 2026-12-01 `storage.rules` was deployed (release
  `firebase.storage/sago-minutas.firebasestorage.app` → ruleset `0eafc3bf…`, public `fotoUrl`
  `200`) and `firestore.rules` + indexes were deployed (`cloud.firestore` → ruleset `39374cb3…`;
  anonymous read/write `403`; evidence in `docs/evidencias/fase-2/reglas-desplegadas.txt`). The
  OpenAPI contract passes Redocly lint (valid, 3 warnings).
- Deployed on Render as service `sago-api`, connected to branch **`jonycopia`** since 2026-12-07
  (PR #8 merged `integracion/fase6` there). Earlier it deployed `CopiaHugo`, which is no longer
  the deploy branch. WP6 was merged into
  `CopiaHugo` on 2026-11-24, WP7 on 2026-11-25, WP8 on 2026-11-29 and WP9 on 2026-11-29
  (fast-forward merge of `sagochapu` into `CopiaHugo`, pushed). Verified live on 2026-11-30:
  `/health`, `/docs/` and `/openapi.json` return `200`, version `0.3.0-fase2`, 12 paths; the newman
  collection passes all 24 requests / 48 assertions. The real photo upload writes to
  `sago-minutas.firebasestorage.app` and returns `200` with `fotoUrl`; after deploying
  `storage.rules` (2026-12-01) the public URL also returns `200`. `firestore.rules` and the three
  `minutas` indexes are active since 2026-12-01, so direct client access is rejected with `403`.
  `ADMIN_EMAILS` is set to `qa@sagominutas.test` in Render (2026-12-01), so a first-time admin login
  is stored as `gerente` (an existing Firestore `rol` wins afterwards).
- Fase 5 backend (WP20–WP22, integrated and **deployed** 2026-12-04): `backend/openapi.yaml` is
  `0.5.0-fase5` with `POST /api/v1/minutas/{id}/resumen` (Gemini, cache unless `forzar`, `502
  AI_UNAVAILABLE`) and `GET /api/v1/eventos` (gerente only). New env vars: `GEMINI_API_KEY`,
  `GEMINI_MODEL`, `GEMINI_TIMEOUT_MS`, `EVENTOS_MODO`, `RABBITMQ_URL`, `RABBITMQ_EXCHANGE`,
  `RABBITMQ_QUEUE` and `SAGO_CONSUMER`; `amqplib` is a dependency and `firestore.indexes.json` adds
  the `eventos` composite index. Verified locally on 2026-12-04: `typecheck`, `typecheck:scripts`,
  `build` and `npm test` (7 files, 152 tests). Render now serves `0.6.0-fase6` (14 paths) and the
  live checks pass: `/resumen` → `200` with `gemini-3.5-flash-lite` (39 words, cached in 0.36 s),
  `/eventos` → `200` with `origen: "rabbitmq"`, operator `403`, index `READY` and newman 29/29
  requests / 58/58 assertions. Important: `gemini-2.5-flash` is retired for new keys (`404`); the
  default and `render.yaml` use `gemini-3.5-flash-lite`. `EVENTOS_MODO=rabbitmq` is set in Render and
  in `render.yaml`.
- Fase 5 Android and QA (2026-12-04): WP24 evidence in `docs/evidencias/fase-5/google-signin.md`
  (runtime login `200`, `/auth/me` `200` after `force-stop`, invalid token `401` with DataStore wiped,
  logout; five `wp24-*.png` and `wp24-logcat.txt` filtered, no tokens). WP25 is `docs/AI_USAGE.md`
  (policy, 8 real cases with commits, Gemini section, detected mistakes). WP26: the Postman
  collection has 29 requests (adds `POST /minutas/{id}/resumen`, `GET /eventos` and the operator
  `403`), `docs/evidencias/fase-5/README.md` indexes the phase, and `tests.txt` records the closure
  run (Android 68 unit + 32 instrumented, backend 138, lint 0 errors, web lint/build, newman 29/29 and
  the live Gemini/RabbitMQ checks). The Postman run uses `{{$randomEmail}}` in `POST /usuarios` to
  avoid `409` on reruns. Note: `connectedDebugAndroidTest` uninstalls `com.sago.minutas`, so the
  emulator ends with the APK reinstalled and no session; the seeded WP23 row is gone.
- Credentials come **only** from environment variables (Firebase service account as base64). The real
  service account JSON lives outside the repo. Never add `.env`, IDs, tokens or keys to git.
- WP6 adds optional `FIREBASE_STORAGE_BUCKET`: when empty, `nombreBucket()` uses
  `<FIREBASE_PROJECT_ID>.appspot.com`. The real bucket of this project is
  **`sago-minutas.firebasestorage.app`** (`app/google-services.json`, `app/web/src/firebase.js`),
  so it must be set explicitly in local shells and in Render (`render.yaml`). Leaving it empty
  makes `npm run migrar:apply` fail with `404 The specified bucket does not exist` on the first
  photo upload; the `dry-run` cannot catch it because it only builds the URL. `backend/.env.example`
  documents the non-secret variables. `npm run migrar:apply` requires credentials and exports a
  backup to `backend/backups/` (gitignored) before writing; it now runs a `getBucket().exists()`
  preflight. Executed successfully on 2026-11-30 with
  `FIREBASE_STORAGE_BUCKET=sago-minutas.firebasestorage.app`; the earlier failed attempts left
  byte-identical backups and no writes. See `docs/MODELO_DATOS.md`.

## Tests, lint — Android

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest
.\gradlew.bat testDebugUnitTest --tests "com.sago.minutas.ExampleUnitTest"   # single test
.\gradlew.bat connectedDebugAndroidTest   # requires emulator/device
.\gradlew.bat lintDebug
```

Android has **84 unit tests in 19 classes** under `app/src/test/` (verified 2026-12-07 with
`testDebugUnitTest`, 0 failures; they include the auth, session, HTTP, repository, mappers, photo
scaling, `AdjuntarFotoUseCase`/`MinutaDetailViewModel`, the WP23 `GenerarResumenUseCase` suites and
the offline ones: `RestaurarSesionUseCaseTest`, `ClienteRepositoryImplTest`,
`DataStoreClienteCacheTest`).

Instrumented tests under `app/src/androidTest/` ran on `Pixel_10` (API 37):

- `connectedDebugAndroidTest` full run: **35 tests in 9 classes, 0 failures** (2026-12-07). The
  classes are `DataStoreSessionManagerInstrumentedTest` (5, real file-backed DataStore),
  `MinutaOfflineIntegrationTest` (3), `MinutaDaoTest` (9, in-memory Room),
  `SincronizadorPendientesTest` (7, Room + fake remote, includes the deferred photo),
  `MinutaMigracionTest` (2, `MigrationTestHelper` v1→v2 and WP23 v2→v3), `MinutaFormScreenTest`
  (3, Compose UI), `MinutaListScreenTest` (2), `ExampleInstrumentedTest` (1) and
  `OfflineArranqueTest` (4: session restore without network, `401` clears it, catalog cache on real
  DataStore). `ProveedorUbicacionTest` (2) is run alone because it needs GPS.
- Earlier runs: 32/32 (2026-12-04), 31/31 after WP18 and before WP23 (2026-12-04), 29/29 before WP18
  (2026-12-04), 9/9 on 2026-12-03 (`docs/evidencias/fase-3/androidtest-9-9.txt`) and
  `MinutaDaoTest` alone (`docs/evidencias/fase-4/room-schema.md`).
- Note: `connectedDebugAndroidTest` does **not** accept `--tests`; use the runner argument above.
  It also uninstalls the app when it finishes, so the emulator ends with no saved session.

`lintDebug` passes with 0 errors / 45 warnings. CI lives in
`.github/workflows/` (`android-ci.yml`, `backend-ci.yml`, `web-ci.yml`): it runs on `pull_request`, on
push to `master`/`CopiaHugo`/`jonycopia` and manually with `workflow_dispatch`.

## Web dashboard (`app/web`)

Standalone Vite app — **not** a Gradle module despite living under `app/`. Do not add it to
`settings.gradle.kts`.

```powershell
cd app\web
npm install        # node_modules is gitignored and not committed
npm run dev
npm run lint       # oxlint
npm run build
```

Verified on 2026-11-20: `npm run lint` and `npm run build` pass.

- `app/web/Dockerfile` is multi-stage (`node:22-alpine` + `npm ci` → `nginx:alpine`) and receives the
  `VITE_*` variables as build args, so no local config is baked in. `docker-compose.yml` at the root
  runs API + panel + RabbitMQ locally:
  `docker compose --env-file app/web/.env.local up --build` (API `:3000`, panel `:8080`, RabbitMQ
  `:15672`). Render still deploys only `backend/`; the panel has no public hosting yet.
- The unused `@google/genai` dependency was removed from `app/web/package.json` on 2026-12-07 (the
  summary is produced by the backend, the browser never calls Gemini).

## Current architecture — do not mistake it for the target

Web is still **pre-Fase 2/3** and talks to Firestore directly. Android is migrated to the API:
`auth/` and all minuta screens use it (WP10, WP13), the legacy Firestore screen is gone, and Room
(WP15) is now the source the lists and detail paint from (WP16): the UI shows Room first and refreshes
from the API in parallel, keeping pending rows untouched.

- Namespace and `applicationId` are `com.sago.minutas`, and the source tree follows it
  (`app/src/main/java/com/sago/minutas`). Source is split into feature packages (`auth/`, `core/`,
  `navigation/`) plus the legacy `uisago/screens/`.
- `SagoApplication.kt` is `@HiltAndroidApp`, implements `Configuration.Provider` with
  `HiltWorkerFactory` (WP17); `MainActivity.kt` is a thin `@AndroidEntryPoint` host that applies
  `SagoTheme` and `SagoNavHost`. Hilt/KSP, Retrofit/OkHttp/serialization, DataStore, Credential
  Manager, Firebase Auth and WorkManager are wired. Room is wired (WP15, v3 in WP23): `minutas/data/local/`
  holds `MinutaEntity` (table `minutas`, `id` = Firestore doc id, `pendienteSync` flag, `fotoLocal`,
  `fotoPendiente`, `intentosSync`, `errorSync`, `resumenIA`, `resumenIAAt`), `MinutaDao`, `SagoDatabase`
  (version 3 with `MIGRACION_1_2`/`MIGRACION_2_3`, schemas `1.json`–`3.json` exported to
  `app/schemas/`) and `MinutaMappers`; the database `sago.db` is provided by
  `core/di/DatabaseModule.kt`. Coil 3.4.0 (`coil-compose` + `coil-network-okhttp`, pinned because
  3.6.x needs compileSdk 37) and `androidx.exifinterface:1.4.2` are wired (WP18); AppCompat 1.7.1
  drives the es/en language switch (Fase 6). `firebase-firestore` was removed from
  `app/build.gradle.kts` on 2026-12-07 because nothing in `app/src` uses it (Firebase stays only for
  Auth through the BOM + `firebase-auth`); a duplicated `material-icons-extended` line went too.
- WP23 is **complete in code and verified locally**: `resumenIA`/`resumenIAAt` in DTO, domain and
  Room v3, `guardarResumen`, `MinutaApi.generarResumen`, `MinutaRepository.generarResumen` (writes
  the summary after `guardarRespuestaServidor`), `GenerarResumenUseCase`, `MinutaDetailViewModel`
  (`generandoResumen`/`errorResumen`, blocks `pendienteSync` with `error_resumen_local`) and the
  «Resumen IA» card with Generar/Regenerar. `mensajeError` maps `AI_UNAVAILABLE`. The v2→v3
  migration was also exercised on a seeded v2 database in `Pixel_10`
  (`docs/evidencias/fase-5/wp23.md`). Not verified live: Render has no `/resumen` yet, so the app
  only showed the `404` error path (`wp23-error-backend-404.png`).
- WP17 sync: `SincronizadorWorkManager` enqueues `SyncPendientesWorker` (unique work `sync-minutas`,
  network required). `SincronizadorPendientes` posts each pending row with `idLocal` = row id; 201/200
  mark it synced, network/5xx retry, 401 stops without loop, other 4xx set `errorSync`. Room is v3
  (`errorSync` in v2, `resumenIA`/`resumenIAAt` in v3, `MIGRACION_1_2`/`MIGRACION_2_3`); the list
  paints it under the badge («Error al sincronizar: …»), so a rejected row is not silent. Backend
  `POST /minutas` with `idLocal` is idempotent (200 on repeat).
- WP18 photo: camera via `TakePicture` + `FileProvider` (`${applicationId}.fileprovider`,
  `cache/fotos/`) and gallery via `OpenDocument`; `AlmacenFotos` always rewrites to JPEG in
  `filesDir/fotos/<id>.jpg` (1280 px, quality 80, down to 40 if >5 MB, EXIF rotation).
  `AdjuntarFotoUseCase` saves + queues for a pending minuta and uploads in the act for a synced one;
  `SincronizadorPendientes` syncs minutas first and then photos (`fotoPendiente`), applying the same
  retry rules. Detalle and lista paint `fotoLocal` first and `fotoUrl` as fallback with Coil
  `AsyncImage`; the detalle shows «Foto guardada…, pendiente de subir», the error and «Reintentar
  subida».
- Offline startup (2026-12-07): `RestaurarSesionUseCase` keeps the DataStore session on
  `NetworkError`/`UnknownError`/`5xx` and rebuilds the `Usuario` from it (`Session.toUsuarioOffline`),
  so an operator who already signed in opens straight into the minuta list with no network. Only
  `401` clears the session. The very first login still needs internet (Google Credential Manager +
  Firebase), and the login screen says so.
- Client catalog cache (2026-12-07): `clientes/data/local/` holds `ClienteCache` backed by its own
  DataStore (`sago_clientes`, qualifier `@ClienteDataStore` so logout does not wipe it).
  `ClienteRepositoryImpl` saves every successful `GET /clientes` and serves the copy on
  `NetworkError`/`UnknownError`; `SagoApplication` prefetches it whenever there is a session, so
  after one online run the form works offline even if it was never opened online. `ClienteDropdown`
  now explains when there is no cache and offers «Reintentar». Evidence in
  `docs/evidencias/offline/` (manual run on `Pixel_10` in airplane mode: session restored, form,
  cached client and pending minuta; log in `verificacion-manual.txt` plus four screenshots).
- Room rules: one table with a `pendienteSync` flag (not two lists). Any schema change needs a bump
  of `version` and a `Migration`; never edit `app/schemas/` by hand. The `id` of a local minuta is
  the same id the server stores (`idLocal`, implemented in WP17).
- `auth/` flow: Credential Manager Google ID token → Firebase Auth → Firebase ID token →
  `POST /auth/google`; `LoginViewModel` exposes loading/success/error and `SessionViewModel` restores
  and observes the session. Logout clears DataStore, Firebase Auth and credential state.
- **There is no per-role login.** Everyone signs in with the same "Continuar con Google" button; the
  role is decided by the API (`backend/src/auth/auth.service.ts:53`): an existing Firestore
  `usuarios/{uid}.rol` wins, otherwise an email in `ADMIN_EMAILS` becomes `gerente`, otherwise
  `operador` (a new profile is created with `activo: true`). `403 Usuario inactivo` blocks disabled
  accounts. On Render `ADMIN_EMAILS=qa@sagominutas.test`, but the profile created on 2026-12-01 for
  `hugoponcegonzalez50@gmail.com` is already `gerente`. Changing `ADMIN_EMAILS` does **not** change a
  role already stored in Firestore. WP13 delivers navigation by role (operador → `MINUTA_LISTA`,
  gerente → `MINUTA_BANDEJA_GERENTE`).
- `auth/**`, `core/**`, `navigation/**` and `MainActivity` contain no Firestore code. The old
  plaintext-password `loginscreen.kt` and the purple `ui/theme/` were removed.
- There is **no** `FirebaseFirestore` anywhere in `app/src`: the legacy
  `uisago/screens/minutascreen.kt` (hardcoded strings, in-composable Firestore writes) was deleted on
  2026-12-02, and its only remaining use — a loading screen while restoring the session — is now
  `navigation/PantallaCargando.kt`. All minuta data goes through the API screens in `minutas/`. The
  old plaintext-password `loginscreen.kt` and the purple `ui/theme/` were removed earlier.
- Real Firestore data after `migrar:apply` (2026-11-30): `usuarios` (7 docs: 5 legacy **without
  `contrasena`**, `activo: false`, `proveedor: "legacy"`, `migrado: false`; plus the two Google
  profiles `qa@sagominutas.test` — `rol: gerente` — and `bryan171005@gmail.com` — `rol: operador`),
  `clientes` (2 docs normalizados) and `minutas` (9 docs with `clienteNombre`/`vendedorNombre`/
  `fotoUrl` and the legacy `cliente`/`vendedor`/`fotoBase64` fields kept). The 5 legacy users have
  no `uid`/email, so task 8's "assign `uid`/rol" cannot be done for them (documented exception in
  `docs/MODELO_DATOS.md`). `backend/firestore.rules` is deployed (2026-12-01), so direct client
  reads/writes are rejected with `403`; Android and web must go through the API in Fase 3/5. Do not
  rename fields directly: use the compatibility adapters in `scripts/migrar-datos.ts` and
  `docs/MODELO_DATOS.md`.
- `app/google-services.json` is committed and now carries the debug SHA-1 + `oauth_client` entries;
  the web Firebase config is hardcoded in `app/web/src/firebase.js`. Never add service-account keys
  or other secrets.

## API contract and evidence

- `backend/openapi.yaml` → Swagger UI at `/docs/` (302/301 to `/docs/`), spec at `/openapi.json`.
  Version `0.6.0-fase6`: 14 paths and 20+ schemas covering health, auth, minutas, clientes,
  usuarios, metricas and eventos, with `409 CONFLICT`, `413 PAYLOAD_TOO_LARGE` on every JSON-body
  endpoint and `415 UNSUPPORTED_MEDIA_TYPE`. Response examples use the real formats (`fecha`
  `dd/mm/yyyy`, `fechaISO` `yyyy-mm-dd`, `hora` `HH:mm:ss`); `Minuta.ubicacion` is explicitly nullable
  and `resumenIAModelo` shows `gemini-3.5-flash-lite`.
- `docs/API_CONTRACT.md` documents Fase 1 and Fase 2 in prose (17 endpoints, roles, payloads,
  pagination, error codes and models); `openapi.yaml` always wins on discrepancies.
- `backend/postman/SAGO.postman_collection.json` is the exported collection: 7 folders
  (Health, Auth, Minutas, Catalogos, Metricas, Eventos, Negativos), **29 requests**, variables `baseUrl`,
  `token`, `tokenOperador`, `minutaId`, `clienteId`, `usuarioUid` and `fixturesDir`; tokens stay
  empty. Fase 5 adds `POST /api/v1/minutas/{{minutaId}}/resumen`, `GET /api/v1/eventos?limit=5` and
  the negative `GET /api/v1/eventos` with `tokenOperador` → `403`. `backend/postman/fixtures/foto-valida.png`
  is attached by the photo request and `backend/postman/fixtures/svg-rechazado.svg` backs the `415`
  negative test. Both `src` fields use `{{fixturesDir}}`, relative to the CWD; run newman from the
  repo root or override the variable. The full collection ran against Render on 2026-12-04 with real
  tokens: **29/29 requests and 58/58 assertions, 0 failures** (`docs/evidencias/fase-5/newman.txt`);
  the earlier 24/24 run was on 2026-11-30. The pre-request scripts use
  `pm.variables.get(...)`, so `--env-var` / `-e` works (before they read only `pm.collectionVariables`
  and the documented command failed with 21 pre-request errors).
- `docs/EVIDENCIAS.md` indexes Fase 1 evidence and links the Fase 2 and Fase 3 indexes. Two Fase 1
  screenshots are still pending because they require a logged-in session:
  `docs/evidencias/fase-1/render-servicio.png` (Render dashboard) and
  `docs/evidencias/fase-1/firebase/firestore-usuario.png`. Fase 2 evidence includes a real
  newman run against Render (`newman-produccion.txt`), the applied migration and the deployed rules
  (`reglas-desplegadas.txt`: `storage.rules` and `firestore.rules`/indexes, anonymous client `403`);
  the console screenshots remain pending. WP10 evidence is `docs/evidencias/fase-3/` (`README.md`,
  `tests.txt`). Real Google Sign-In **was verified** on 2026-12-01 (`login-real-google.txt`,
  `logout.txt`, `401.txt`) and repeated for Fase 5 on 2026-12-04
  (`docs/evidencias/fase-5/google-signin.md` + `wp24-*.png`). Don't fake them.

## Git reality

- Remote: `https://github.com/bryan171005/SAGO_MINUTAS.git`. Default branch is **`master`**, not `main`
  (confirmed via `git ls-remote --symref origin HEAD`).
- The WP6 commit (`feat(fase2): datos seguros, reglas y migracion con dry-run (WP6)`) was authored
  by Jonathan Garcia Martinez `<alu.23131213@correo.itlalaguna.edu.mx>`. Git identity is configured
  locally in this repo only. Check `git rev-list --count HEAD` for the current commit count.
- Tag `v0.2.0-fase1` marks `a98bf`. Fase 2 is tagged `v0.3.0-fase2` on the closure commit (docs,
  rules/indexes evidence and QA); check `git show v0.3.0-fase2 --stat`.
- Fase 4 is tagged `v0.4.0-fase4` on `c0e08` (2026-12-04), created and pushed to `origin` after the
  user confirmed; check `git show v0.4.0-fase4 --stat`.
- Fase 5 is tagged `v0.5.0-fase5` on `a708b` (2026-12-04), created and pushed to `origin` after the
  user confirmed and after verifying the real summary from the app; check
  `git show v0.5.0-fase5 --stat` and `git ls-remote --tags origin "v0.5.0*"`.
- Fase 6 is on `feature/fase6-panel-gps` (not `CopiaHugo`), with commit `32bc6` pushed to
  `origin/feature/fase6-panel-gps` on 2026-12-05 after the team authorized the branch push. Not yet:
  a PR, a tag `v0.6.0-fase6`, a merge into `master` or `CopiaHugo`, or CORS for the panel domain
  (the domain is still undecided; do not change `CORS_ORIGINS` until the team gives it).
- Integration branch `integracion/fase6` (created from `origin/CopiaHugo` on 2026-12-05) merges
  `feature/fase6-panel-gps`. It keeps the team's `sagochapu` Fase 6 commits (WP27/WP28 from
  `origin/CopiaHugo`, including `c197b0c`, `ce8a929`, `1a04387`, `a31a66d`, `841d010`): their plan is
  preserved as `docs/FASE_6_PLAN_POR_PERSONAS.md` and their evidence README as
  `docs/evidencias/fase-6/README-equipo-wp27.md`. Their web `api/*` and `App.jsx` were replaced by our
  versions. Their legacy Android Firestore screens (`uisago/screens/loginscreen.kt`,
  `minutascreen.kt`) and `services/LocationHelper.kt` were removed (superseded by the API screens and
  `core/location`). `CopiaHugo` on the remote is untouched and is no longer the deploy branch:
  Render deploys **`jonycopia`** since 2026-12-07.
- Recent commits on `CopiaHugo` for this closure: `63be3` (modelo `gemini-3.5-flash-lite` + deploy
  docs), `c464c` (verificación en vivo de Gemini/colas/newman) y `a708b` (resumen IA desde la app,
  base del tag `v0.5.0-fase5`).
- `master` is at `7dfe0` (PR #6 merged the previous `CopiaHugo`); the Fase 2 closure commit and WP10
  live on `CopiaHugo` and were **not** merged into `master` (the user chose to keep them there).
- Remote branches (verified with `git ls-remote --heads origin`): WP6/WP7/WP8 code is present on
  `sagochapu` and `CopiaHugo`; `feature/datos-seguros` still has only WP6 at `3f6b4d2`;
  `feature/api-catalogos` now exists; `jonycopia` at `0a7715`; `master` at `1df968`; plus
  `Rayocopia` and `copia-main`. Local branches are `master`, `sagochapu`, `CopiaHugo`,
  `feature/datos-seguros` and `feature/contrato-fase2` (WP9, created from `sagochapu` on
  2026-11-29). On 2026-11-29 the user chose to discard a local `.idea`-only commit and
  fast-forward `sagochapu` from `CopiaHugo` with `--ff-only`.
- WP6 was pushed to `origin/sagochapu`, `origin/feature/datos-seguros` and `origin/CopiaHugo`;
  WP7/WP8 reached `sagochapu` by merging `origin/CopiaHugo`. WP9 commit `4578d49` was pushed to
  `origin/feature/contrato-fase2`, together with the audit fixes `db4f6ad` and the docs commit
  `55b1279`. On 2026-11-29 WP9 was fast-forward merged into `sagochapu` (from `9bca9e2` to
  `41310fe`) and into `CopiaHugo` (from `0e5bb26` to `5155a1d`), and both were pushed.
  No PR and no push to `master` were made for WP9.
- WP10 is pushed to `origin/sagochapu` and reached `CopiaHugo` through merge `6cd4e`
  (`Merge branch 'sagochapu' into CopiaHugo`, 2026-11-30). Push to `master` is not allowed without
  explicit user confirmation.
- `.idea/` is tracked, so `git status` is usually dirty (e.g. `M .idea/misc.xml`). Don't include
  unrelated IDE churn in commits.
- No branch protection or required checks yet (WP31), and PR merging is manual, although
  `.github/workflows/` already has the three CI workflows (`android-ci`, `backend-ci`, `web-ci`).
  The plan proposes Git Flow (`main`/`develop`/`feature/*`); until it exists, don't push,
  rewrite history or create release branches without the user's confirmation. Pushes and the
  `--hard` reset on 2026-11-29 were explicitly confirmed. The plan's merge order is still
  `feature/datos-seguros` → `feature/api-minutas` → `feature/api-catalogos` → `feature/contrato-fase2`,
  although WP7/WP8 reached `CopiaHugo` directly and were later pulled into `sagochapu`.
- Full WP ownership and merge details remain in `docs/FASE_2_PLAN.md` §3.
- Fase 4 commits on `CopiaHugo` (pushed to `origin/CopiaHugo`): `16356` (F4.0 base, A1, A2),
  `235d7` (A3 evidence), `4f8c1` (WP15 Room), `46013` (WP16 + WP14 from `sagochapu`), `f708a`
  (fix de compilación y `AGENTS.md`), `0d961` (WP17 backend `idLocal`), `aee76` (WP17 Android) y
  `6f56d` (WP18 foto + Coil), seguido del commit de cierre de WP19 (2026-12-04: demo, evidencias y
  documentación).
  The git branch name is **`CopiaHugo`** (capitalised); there is no lowercase `copiahugo` branch.
- The evidence index in `docs/evidencias/fase-3/README.md` lists the WP13 screenshots
  (`wp13-01-login.png`, `wp13-02-bandeja.png`, `wp13-03-autorizada.png`).
- `.idea/misc.xml` is still modified locally and is **never** committed (see rule 5 below).

## Before finishing a change

1. Android: `.\gradlew.bat assembleDebug` → `testDebugUnitTest` → `lintDebug` (with `JAVA_HOME` set).
   If you touch Room or DAOs also run `assembleDebugAndroidTest` and the `MinutaDaoTest` runner
   argument on the emulator, and check that `app/schemas/` is regenerated.
2. Backend: `npm run typecheck` → `npm run typecheck:scripts` → `npm run build` → `npm test`
   inside `backend/`; `npm run migrar:dry-run` only when Firebase credentials are available.
3. Web: `npm run lint` → `npm run build` inside `app/web`.
4. After changing `backend/openapi.yaml`, regenerate `docs/evidencias/fase-2/api/openapi.json`
   from `/openapi.json` so the snapshot matches the final contract.
5. Never commit `.idea/misc.xml`, `.env`, service accounts, tokens, generated `dist/` or
   `backend/backups/`. The root `.gitignore` covers `node_modules/`, `dist/`, `.env*`,
   `firebase-adminsdk*.json` and `backend/backups/`; update it if a new dependency needs another
   ignore rule.
