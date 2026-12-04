# FASE 4 — Room, offline y foto

**Objetivo de la fase:** que la app funcione sin red (crear y consultar minutas), sincronice sola al
recuperar conexión y muestre la foto de evidencia. Es el extra **Room +3** de la rúbrica
(`docs/PLAN_CUMPLIMIENTO_RUBRICA.md` §4.2) y el punto que sostiene la demo en modo avión
(§3.5 y §8 del mismo documento).

**Duración de la rúbrica:** 2 días · **Estimación real de este plan:** 2.5–3 días.

**Estado al escribir este plan (2026-12-02):** Fase 3 **no está cerrada**. El Checkpoint 3 sigue sin
marcar y la verificación en emulador del 2026-12-02 encontró fallos funcionales que bloquean la demo
offline. Por eso el plan arranca con `F4.0`, no con Room.

---

## 1. Punto de partida real (verificado, no supuesto)

| Pieza | Estado real | Cómo se comprobó |
|---|---|---|
| Room (`room-runtime`, `room-compiler`) | **No existe**: ni en `gradle/libs.versions.toml` ni en `app/build.gradle.kts` | lectura del catálogo y del build; `grep` de `androidx.room` en `app/src` sin resultados |
| WorkManager | **No existe** (ni dependencia ni `Worker`) | `grep` de `androidx.work` en `app/src` sin resultados |
| Coil | **No existe**; el detalle pinta `"Foto: <url>"` como texto | `MinutaDetailScreen.kt` |
| `MinutaEntity` / `MinutaDao` / `SagoDatabase` | **No existen** (Fase 3 los prometía como esqueleto y no llegaron) | `app/src/main/java/com/sago/minutas/minutas/data/` solo tiene `remote/` y el repositorio |
| Subida de foto a la API | **Código escrito** (`MinutaApi.subirFoto`, `MinutaDetailViewModel.subirFoto`), **sin verificar en runtime** | lectura de ambos archivos; el emulador se apagó antes de probarla |
| Lista del operador | **Rota**: `MinutaListScreen` nunca llama a `cargarMinutas` | no hay `LaunchedEffect` en el archivo |
| Navegación al detalle | **Inalcanzable**: `clickable {}` vacío y la ruta `MINUTA_DETALLE` no declara argumento `minutaId` | `MinutaListScreen.kt`, `SagoNavHost.kt` |
| Idempotencia al crear | **No existe**: `POST /minutas` no acepta id de cliente y el repo usa `.doc()` | `backend/src/minutas/minutas.schemas.ts` y `minutas.repository.ts` |
| Dependencias nuevas en caché local | **Ninguna** (`androidx.room`, `androidx.work`, `io.coil-kt` no están en `~/.gradle/caches`) | listado del caché de Gradle: la primera compilación necesitará red |
| Emulador | Apagado al iniciar la fase | último proceso del emulador terminó |

**Consecuencia:** sin `F4.0` no se puede demostrar nada de Fase 4, porque el flujo
"crear → ver en la lista → abrir detalle → subir foto" hoy no se puede recorrer ni con red.

---

## 2. Alcance

### Incluido

- Room como caché y **cola de pendientes** (`MinutaEntity`, `MinutaDao`, `SagoDatabase`, mappers).
- Lectura Room-first con `Flow` + refresco desde la API; escritura local-first para crear.
- `SyncPendientesWorker` con restricción de red, backoff exponencial y trabajo único.
- Idempotencia en `POST /minutas` (campo `idLocal`) para que un reintento no duplique minutas.
- Foto real: captura desde la app, copia a almacenamiento propio, compresión, subida diferida y
  visualización con Coil.
- Badge **"Sin sincronizar"** en lista y detalle, con reintento manual.
- Demo de modo avión con evidencia real (capturas + llamadas HTTP filtradas).

### Fuera de alcance

| Tema | Fase |
|---|---|
| Gemini, RabbitMQ, `/eventos`, Google Sign-In de release | Fase 5 |
| Panel web contra la API, CI/CD, traducciones | Fase 6 |
| Conflicto multiusuario avanzado (resolución por `updatedAt` con merge fino) | no requerido; se documenta la regla simple del §3.3 |
| Sincronización en segundo plano "para siempre" (periodic work) | no requerido; basta `OneTimeWorkRequest` en cola |

---

## 3. Decisiones de diseño (cerradas antes de codificar)

### 3.1 El `id` local **es** el `id` del servidor

`POST /minutas` aceptará `idLocal` (UUID generado por la app) y el backend lo usará como id del
documento de Firestore. Así:

- No hay que re-mapear ids después de sincronizar.
- Un reintento del worker es idempotente: si el documento ya existe, el backend devuelve la minuta
  existente en vez de crear otra.
- La foto se puede encolar contra el mismo id desde el primer momento.

Validación del id en el backend: `^[A-Za-z0-9_-]{8,64}$` (evita rutas y documentos basura).

### 3.2 Una sola tabla, un solo flag

`minutas` en Room guarda **todo** (servidor + pendientes) con `pendienteSync: Boolean`. No hay dos
tablas ni dos listas que se puedan desincronizar.

- `pendienteSync = false` → fila espejo de la API.
- `pendienteSync = true` → creada en el dispositivo, aún no confirmada por el servidor.

### 3.3 Reglas de conflicto (simples y explicables en la demo)

| Dato | Regla |
|---|---|
| Crear minuta | Local-first; el worker la sube; al `201/200` se marca `pendienteSync = false` y se guarda la respuesta |
| Listar | Se pinta Room al instante; el refresco de la API hace `upsert` **sin tocar** filas con `pendienteSync = true` |
| Estatus | Solo el gerente lo cambia por `PATCH`; el `upsert` del servidor siempre gana porque el operador no edita estatus en local |
| Foto | Se sube solo cuando la minuta ya existe en el servidor; si la subida falla, queda `fotoPendiente = true` y se reintenta en el mismo worker |
| Borrado | No existe borrado en la app; no se implementa tombstone |

### 3.4 El worker no inventa sesión

El `SyncPendientesWorker` lee el token de `SessionManager` (DataStore). Si no hay sesión o la API
responde `401`, el worker **no reintenta en bucle**: termina con `Result.failure()` y deja la fila
pendiente; el próximo login o el botón "Reintentar" lo vuelve a encolar.

### 3.5 Filtros locales

La lista del operador filtra por `vendedor` **en Room** (no en la API) para que el historial
funcione sin red. El gerente filtra `estatus = "Pendiente"` también en Room. La API se sigue
llamando con los mismos filtros para el refresco.

---

## 4. Work packages

### F4.0 — Cerrar los bloqueantes de WP13 (0.5 día) · **primero**

**Objetivo:** que el flujo con red funcione de punta a punta y que el Checkpoint 3 se pueda marcar
con evidencia real. Sin esto, la demo offline no tiene pantalla donde verse.

**Tareas**

1. `auth/ui/SessionUiState.kt` + `SessionViewModel.kt`: `Authenticated(rol, nombre)` (el `nombre` ya
   existe en `core/session/Session.kt`). Necesario para filtrar el historial del operador y
   prellenar el vendedor.
2. `minutas/ui/list/MinutaListScreen.kt`:
   - `LaunchedEffect(rol, nombre)` → `viewModel.cargarMinutas(vendedor = nombre)` para `operador`;
     sin filtro para `gerente`.
   - Nuevo parámetro `onMinutaClick: (String) -> Unit` y `Modifier.clickable { onMinutaClick(minuta.id) }`.
   - Mostrar "Nueva minuta" a **ambos** roles (la rúbrica permite crear al gerente).
   - Mostrar `vendedor` en la tarjeta.
3. `navigation/SagoNavHost.kt`:
   - Ruta con argumento: `"${Route.MINUTA_DETALLE}/{minutaId}"` + `navArgument("minutaId") { type = NavType.StringType }`;
     eliminar el hack `if (minutaId.isBlank()) MinutaListScreen(...)`.
   - Lista → detalle (`onMinutaClick`) y bandeja → detalle (para revisar la foto antes de autorizar).
   - "Volver" del detalle y del formulario → `navController.popBackStack()`.
   - Botón de la bandeja: texto `logout` y acción de logout (hoy dice "Volver" y cierra sesión).
   - `onMinutaCreada` → `popBackStack()` (regresa a lista o bandeja según de dónde se vino).
4. `minutas/ui/gerente/MinutaBandejaGerenteViewModel.kt`: `cambiandoEstatusId: String?`, guardia
   `if (cambiandoEstatusId != null) return`, error separado `errorEstatus` (un `409` no puede
   disfrazarse de "no se pudieron cargar las minutas").
5. `MinutaBandejaGerenteScreen.kt`: botones `enabled = cambiandoEstatusId == null && !isLoading`;
   mostrar `error_estatus` con su propio string.
6. `minutas/ui/form/MinutaFormScreen.kt`: `LaunchedEffect(state.minutaCreada)` en vez de llamar a
   `onMinutaCreada` dentro de la composición; `verticalScroll` (hoy el formulario no cabe y no
   scrollea); prellenar vendedor con el nombre de la sesión.
7. `minutas/ui/detail/MinutaDetailScreen.kt`: `verticalScroll`; botón de subir foto
   `enabled = !state.isLoading`.
8. Tests: `MinutaBandejaGerenteViewModelTest` (doble toque = una sola llamada; `409` guarda
   `errorEstatus`) y `MinutaListViewModelTest` (éxito pinta items, error pinta clave). Los tests
   existentes deben seguir verdes.
9. Evidencia en `docs/evidencias/fase-3/`: capturas de lista del operador, detalle, subida de foto,
   minuta creada y `PATCH` del gerente; marcar en `docs/FASE_3_PLAN.md` lo que realmente se cumpla.

**Verificación**

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

**Criterio de salida:** crear una minuta, verla con la misma `id` en `GET /minutas`, abrirla, subir
una foto y autorizarla con el rol gerente; `409` al repetir la transición y sin dobles `PATCH`
provocados por doble toque.

---

### WP15 — Base Room (0.5 día)

**Objetivo:** persistencia local compilando y probada, todavía sin cambiar el flujo de la UI.

**Tareas**

1. Añadir al catálogo (`gradle/libs.versions.toml`) y a `app/build.gradle.kts`:
   - `androidx.room:room-runtime:2.8.5` (desde 2.7 incluye `Flow`; **no** agregar `room-ktx`, está
     absorbido) + `room-compiler` por `ksp` + `room-testing` en `androidTestImplementation`.
     Argumento de KSP para exportar esquema:
     `ksp { arg("room.schemaLocation", "$projectDir/schemas") }` (y `schemas/` versionado).
2. `minutas/data/local/MinutaEntity.kt`: columnas = todas las de `Minuta` + `pendienteSync`,
   `fotoLocal`, `fotoPendiente`, `intentosSync`. `id` como `@PrimaryKey`.
3. `minutas/data/local/MinutaDao.kt`: `observarPorVendedor(vendedor)`, `observarPendientes(estatus)`,
   `observarPorId(id)`, `upsert(...)`, `upsertAll(...)`, `pendientesDeSync()`,
   `marcarSincronizada(id, respuesta)`, `marcarFotoSubida(id, url)`, `eliminar(id)`.
4. `minutas/data/local/SagoDatabase.kt` (`@Database(version = 1, exportSchema = true)`) y
   `minutas/data/local/MinutaMappers.kt` (`Entity ↔ Domain`).
5. `core/di/DatabaseModule.kt`: `Room.databaseBuilder(...).build()` + `provideMinutaDao`.
6. Test instrumentado `MinutaDaoTest` con `Room.inMemoryDatabaseBuilder` (insertar, observar,
   upsert sin duplicar, pendientes).

**Verificación:** `assembleDebug`, `assembleDebugAndroidTest` y `connectedDebugAndroidTest --tests
"*MinutaDaoTest"` (requiere emulador). Compilar el esquema en `app/schemas/`.

**Evidencia:** `docs/evidencias/fase-4/room-schema.md` (tabla + ruta del JSON exportado) y salida del
test.

---

### WP16 — Repositorio offline-first y UI con estado local (0.5 día)

**Objetivo:** la lista y el detalle leen de Room; crear escribe en Room y encola la sincronización.

**Tareas**

1. `MinutaRepository` (dominio) cambia a:
   - `observarMinutas(filtro): Flow<List<Minuta>>`
   - `suspend fun refrescar(filtro): ApiResult<Unit>` (upsert de la API respetando pendientes)
   - `suspend fun crear(nueva: NuevaMinuta): Minuta` (siempre local, `pendienteSync = true`)
   - `suspend fun reintentarPendientes()`
   - se conservan `obtener`, `cambiarEstatus`, `subirFoto`.
2. `MinutaRepositoryImpl`: implementa lo anterior; `crear` genera el UUID con `java.util.UUID`,
   escribe en Room y encola `SyncPendientesWorker` (el encolado real llega en WP17, aquí se deja la
   interfaz `Sincronizador`).
3. `MinutaFormViewModel`: deja de esperar `201`; emite éxito local y navega de inmediato.
4. `MinutaListViewModel`: `stateIn` del `Flow` del DAO + refresco al entrar y `pull` manual.
   Mantiene `isRefreshing`, `errorRefresco` (el error de red ya no vacía la lista).
5. `MinutaListScreen`: badge **"Sin sincronizar"** cuando `pendienteSync`; botón "Reintentar" si hay
   pendientes; distinguir "vacío de verdad" de "vacío porque no hay red".
6. `MinutaDetailViewModel`: observa la fila local y refresca desde la API; la foto se muestra desde
   `fotoLocal` si existe y si no desde `fotoUrl`.

**Verificación:** con red, crear → aparece al instante y se sincroniza; con avión, crear → aparece con
badge y **no** hay `POST` en el log.

**Evidencia:** capturas con badge y `logcat` filtrado (sin `eyJ` ni `Authorization`).

**Estado (2026-12-03): hecho y verificado en el emulador.** Commits en `sagochapu`:
`a53c75d` (WP16-1), `d8aa5ce` (WP16-2), `7268355` (WP16-3) y el de evidencias (WP16-4).

- `MinutaRepository` quedó con `observarMinutas`, `observarMinuta`, `refrescar`, `refrescarMinuta`,
  `crearLocal`, `reintentarPendientes`; conserva `listar`, `obtener`, `crear`, `cambiarEstatus` y
  `subirFoto`. **Desviación:** la creación local se llama `crearLocal(nueva): Minuta` en vez de
  reutilizar `crear`, para no romper la firma que aún usa la bandeja del gerente; ambas conviven y
  `MinutaFormViewModel` usa `crearLocal`.
- `Sincronizador` + `SincronizadorNoOp` (`@Binds` en `AppModule`): el encolado real llega en WP17.
- `MinutaListViewModel` usa `combine` + `flatMapLatest` + `stateIn(Eagerly)`; refresca al entrar y
  con el botón "Refrescar"; un error de red deja la lista intacta y se muestra
  `minuta_lista_vacia_sin_red` solo si de verdad no hay filas.
- UI: badge `BadgeSinSincronizar` en lista y detalle, aviso "Hay minutas sin sincronizar" con botón
  "Reintentar", y en el detalle el botón de foto se deshabilita mientras `pendienteSync`.
- **Pendiente de WP18:** pintar `fotoLocal` con Coil; hoy el detalle solo muestra `fotoUrl` y el
  campo `fotoLocal` ya viaja en el modelo.
- Verificación: `testDebugUnitTest` **49 tests / 13 clases / 0 fallos** (incluye
  `MinutaRepositoryImplTest` con 7 casos nuevos), `lintDebug` 0 errores / 34 warnings,
  `connectedDebugAndroidTest` **22/22** en `Pixel10_API36(AVD)` API 36, y
  `MinutaOfflineIntegrationTest` creando en local sin invocar `POST`.
- Evidencia: `docs/evidencias/fase-4/wp16-offline.md`, `androidtest-22-22.txt`,
  `wp16-02-offline-logcat.txt` y `wp16-01-lista-sin-sincronizar.png`.
- **No verificado:** la demo con login Google real en modo avión (el AVD es headless y sin cuenta);
  se cubrió con test instrumentado sobre Room real y API falsa. No se inventó la captura de logcat
  de la app real.

---

### WP17 — Sincronización con WorkManager + idempotencia en la API (0.5 día)

**Objetivo:** lo pendiente se sube solo al volver la red, sin duplicados.

**Tareas**

1. Backend:
   - `esquemaCrearMinuta`: `idLocal` opcional con regex `^[A-Za-z0-9_-]{8,64}$`.
   - `minutas.repository.crear`: si viene `idLocal`, `collection.doc(idLocal).create(...)`; si ya
     existe, devolver la minuta existente (idempotente, `200`); sin `idLocal`, comportamiento actual
     (`201` con id autogenerado).
   - Test en `backend/tests/minutas.test.ts`: dos `POST` con el mismo `idLocal` → una sola minuta.
   - `backend/openapi.yaml`: documentar `idLocal` y el `200` idempotente; regenerar
     `docs/evidencias/fase-2/api/openapi.json` desde `/openapi.json` y añadir la petición a Postman.
2. Android:
   - Dependencias `androidx.work:work-runtime-ktx:2.12.0`, `androidx.hilt:hilt-work:1.4.0`,
     `androidx.hilt:hilt-compiler` por `ksp`, `androidx.work:work-testing` en `androidTest`.
   - `SagoApplication : Application(), Configuration.Provider` con `HiltWorkerFactory`;
     quitar el inicializador por defecto de WorkManager en el manifest (`tools:node="remove"`).
   - `minutas/data/sync/SyncPendientesWorker.kt` (`@HiltWorker`, `CoroutineWorker`):
     lee pendientes del DAO, hace `POST` con `idLocal`, marca sincronizada, sube la foto pendiente y
     devuelve `Result.retry()` en error de red / `Result.success()` en `4xx` no recuperable (deja la
     fila y anota el error para que el usuario lo vea).
   - `Sincronizador` (dominio) + impl con `WorkManager`: `OneTimeWorkRequest` con
     `Constraints(NetworkType.CONNECTED)`, `BackoffPolicy.EXPONENTIAL` (30 s) y
     `enqueueUniqueWork("sync-minutas", KEEP)`.
   - Encolar al crear, al volver a la lista con pendientes y al arrancar la app con sesión.
3. Tests: `SyncPendientesWorkerTest` con `TestListenableWorkerBuilder` y repositorio fake (éxito,
   red caída → `retry`, `409/400` → no bucle).

**Verificación:** modo avión → 2 minutas pendientes → reactivar red → el worker corre una vez, los
`POST` llevan el mismo `idLocal`, y `GET /minutas` devuelve exactamente 2 filas nuevas.

**Evidencia:** `docs/evidencias/fase-4/sync-modo-avion.txt` + capturas; `POST` duplicado a mano con
`curl`/Postman mostrando que no duplica.

**Estado (2026-12-04): completo.** Backend desplegado en Render (`0d961`): `201` la primera vez y
`200` con el mismo `idLocal` sin duplicar. En el emulador se crearon B, C y D sin red (sin `POST`) y
el worker las subió solo al volver la red con su `idLocal`; el reenvío manual devolvió `200` con una
sola fila. Detalle en `docs/evidencias/fase-4/wp17-sincronizacion.md`. Un `4xx` no recuperable queda en
Room con `errorSync` y la lista muestra el motivo (`docs/evidencias/fase-4/wp17-errorsync.txt`).

Desviación: en vez de `TestListenableWorkerBuilder` se prueban el `SincronizadorPendientes` completo
(6 tests con Room en memoria y remoto fake) y la migración v1→v2 con `MigrationTestHelper`. En el
dispositivo no se pudieron dejar 2 pendientes simultáneas porque el catálogo de clientes aún no se
cachea (ver hallazgo en la evidencia); ese caso lo cubre el test instrumentado.

---

### WP18 — Foto real de evidencia + Coil (0.5 día)

**Objetivo:** la foto se captura, se guarda, se sube y se ve en la app.

**Tareas**

1. Captura: `ActivityResultContracts.TakePicturePreview` (rápido, sin CameraX) o `TakePicture` con
   `FileProvider`; la imagen se copia a `context.filesDir/fotos/<minutaId>.jpg`.
2. Compresión: bajar a ~1280 px de lado mayor y JPEG calidad 80 (`BitmapFactory` + `Bitmap.compress`),
   tope de 5 MB (el backend devuelve `413` por encima).
3. Room: `fotoLocal` (ruta), `fotoPendiente` (bool). Al crear offline con foto, la foto se guarda
   local y se sube cuando la minuta ya está sincronizada.
4. Coil 3 (`io.coil-kt.coil3:coil-compose`): `AsyncImage` en detalle y miniatura en la tarjeta,
   con `model = fotoLocal?.let(::File) ?: fotoUrl`. **Implementado con 3.4.0**, no con 3.6.3: los
   AAR de 3.6.3 declaran `minCompileSdk=37` y el proyecto compila con `compileSdk 36.1`; 3.4.0
   declara `minCompileSdk=35`.
5. Manejo de error: `fotoError` ya existe; añadir "Reintentar subida" y no perder la foto local.
6. Test: `MinutaDetailViewModelTest` (subida OK actualiza `fotoUrl`; `error_foto` cuando el
   `ContentResolver` no puede leer).

**Verificación:** subir una foto real de la galería y una capturada; comprobar `fotoUrl` con `200`
en el navegador y la miniatura en la lista tras reiniciar la app.

**Evidencia:** capturas antes/después y la URL pública de la foto.

**Implementado y verificado el 2026-12-03** (ver `docs/evidencias/fase-4/wp18-foto.md`):

- Cámara con `TakePicture` + `FileProvider` (`cache/fotos/`) y galería con `OpenDocument`; la foto
  se guarda siempre como JPEG en `filesDir/fotos/<minutaId>.jpg` (1280 px, calidad 80, bajando
  hasta 40 si supera 5 MB, rotación EXIF aplicada y origen limitado a 25 MB).
- `AdjuntarFotoUseCase`: minuta pendiente → guarda y encola; minuta sincronizada → sube en el acto
  y solo encola si falla. `SincronizadorPendientes` sube minutas y después fotos, con las mismas
  reglas de reintento de WP17.
- Detalle con captura/galería, `AsyncImage` (local primero), aviso de pendiente y «Reintentar
  subida»; formulario con foto opcional; miniatura de 64 dp en la lista.
- Verificación: `assembleDebug` OK, 61 tests unitarios / 16 clases, 31 instrumentados / 8 clases,
  `lintDebug` 0 errores / 36 warnings (los 2 nuevos son avisos de versión de Coil).
- Prueba real: dos minutas creadas sin red con foto (sin `POST`), sincronizadas al volver la red
  con `fotoUrl` `200`; reinicio sin red con la foto local visible; captura con cámara y reemplazo
  de foto sin red con reintento automático del worker.

---

### WP19 — Demo de modo avión, evidencias y cierre (0.5 día)

1. Guion de demo (5 pasos): modo avión → crear 2 minutas (una con foto) → ver badge → cerrar app →
   reabrir (siguen ahí) → quitar modo avión → sincronización automática → verificar en `GET /minutas`
   y en Firestore.
2. Evidencia en `docs/evidencias/fase-4/`: `README.md` con índice, capturas, log filtrado, salida de
   tests, y el `openapi.json` actualizado.
3. Actualizar `docs/PLAN_CUMPLIMIENTO_RUBRICA.md` (extra Room +3 tachado), `AGENTS.md` (estado real de
   Fase 4, dependencias nuevas, comandos) y `docs/FASE_3_PLAN.md` (Checkpoint 3 cerrado o pendiente
   concreto).
4. Tag `v0.4.0-fase4` cuando los checkpoints estén verdes (con confirmación del usuario para push/tag).

**Criterio de aceptación (rúbrica):** apagar datos, crear 2 minutas, cerrar la app, abrirla, reactivar
red y ver las 2 minutas en la API/Firestore **con foto**.

**Estado 2026-12-04 — completado.** Demo real en `Pixel_10` (API 37) con el APK de WP18
(`adb install -r`): «WP19 Demo C SinFoto» (12:50) y «WP19 Demo D Con Foto» (13:00) creadas sin red
(sin `POST`), reinicio con `force-stop` sin red y sincronización automática al volver la red
(`POST /minutas` → `201`, `POST /minutas/{id}/foto` → `200`, `Worker result SUCCESS`). Verificado en
`GET /minutas` y en Firestore; `fotoUrl` → `200 image/jpeg` (30 362 B). Ficha en
`docs/evidencias/fase-4/wp19-demo.md`, índice en `docs/evidencias/fase-4/README.md` y salida en
`wp19-verificacion.txt`, `wp19-sync-log.txt` y `wp19-tests.txt`. Desviación honesta: el catálogo
`GET /clientes` no está cacheado, así que entre las dos creaciones se restableció la red un momento
(eso sincronizó C antes del reinicio); el caso de dos pendientes simultáneas está cubierto por
`SincronizadorPendientesTest`. La etiqueta `v0.4.0-fase4` se creó y se publicó en `origin` el
2026-12-04 sobre el commit `c0e08`.

---

## 5. Orden, dependencias y tamaño

```
F4.0 ──► WP15 ──► WP16 ──► WP17 ──► WP18 ──► WP19
 (runtime)  (Room)  (offline UI) (worker)  (foto)  (demo)
```

| WP | Depende de | Bloquea a | Día |
|---|---|---|---|
| F4.0 | — | todo | 0.5 |
| WP15 | F4.0 (rama limpia) | WP16 | 0.5 |
| WP16 | WP15 | WP17, WP18 | 0.5 |
| WP17 | WP16 + backend | WP19 | 0.5 |
| WP18 | WP17 (foto diferida) | WP19 | 0.5 |
| WP19 | todo | — | 0.5 |

Rama sugerida: `feature/android-room` (la rúbrica la nombra como ejemplo), con PR a `CopiaHugo`.

---

## 6. Checkpoint 4 — fin de Fase 4

- [x] Room persiste minutas y el esquema está exportado en `app/schemas/` (`1.json` y `2.json`).
- [x] Crear sin red deja la minuta en Room con "Sin sincronizar" y **sin** `POST` en el log.
- [x] Al recuperar red, `SyncPendientesWorker` sube las pendientes con el mismo `idLocal` y no duplica.
- [x] La foto se captura, se guarda, se sube y se ve con Coil en lista y detalle. (WP18)
- [x] Reiniciar la app sin red sigue mostrando las minutas locales (y su foto).
- [x] Cuatro comandos de verificación en verde (`assembleDebug`, `testDebugUnitTest`, `lintDebug`,
      `connectedDebugAndroidTest`): 61 unitarias en 16 clases, 31 instrumentadas en 8 clases,
      lint 0 errores / 36 warnings (2026-12-03).
- [x] Evidencias en `docs/evidencias/fase-4/` con capturas reales: `README.md`, `wp17-sincronizacion.md`,
      `sync-modo-avion.txt`, `wp17-0*.png`, `wp18-foto.md`, `wp18-sync-log.txt`, `wp18-0*.png`,
      `wp19-demo.md`, `wp19-sync-log.txt`, `wp19-verificacion.txt`, `wp19-tests.txt` y `wp19-0*.png`.
- [x] Demo final (2026-12-04): dos minutas creadas sin red (una con foto), reinicio sin red y
      sincronización automática verificada en `GET /minutas` y Firestore.

---

## 7. Riesgos y mitigaciones

| Riesgo | Nivel | Mitigación |
|---|---|---|
| WorkManager + Hilt mal inicializado (doble inicializador) | Alto | `Configuration.Provider` + quitar `WorkManagerInitializer` del manifest; probar el worker en el emulador antes de la demo |
| Reintentos duplican minutas | Alto | `idLocal` como id de documento + `.create()` idempotente + test de doble `POST` |
| Render tarda ~20 s en despertar y el worker da timeout | Medio | backoff exponencial, `Result.retry()` y botón manual "Reintentar"; no usar `periodicWork` |
| Room y KSP rompen el build (versiones nuevas sin caché) | Medio | fijar Room 2.8.5 / Work 2.12.0 / Coil 3.6.3 (verificadas en Maven) y compilar con red la primera vez |
| La caché pisa cambios del servidor | Medio | el `upsert` del refresco nunca toca filas con `pendienteSync = true`; el estatus solo lo cambia el gerente vía API |
| Datos reales contaminados con pruebas | Medio | crear las minutas de demo con un cliente marcado "DEMO" y documentarlo |
| `401` durante el worker | Bajo | `Result.failure()`, no bucle; se reintenta tras login o manualmente |
| Emulador apagado en cada sesión | Bajo | arrancarlo al inicio de cada WP y documentar el comando |

---

## 8. Comandos de verificación (raíz del repo)

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"

.\gradlew.bat assembleDebug
.\gradlew.bat assembleDebugAndroidTest
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest        # requiere emulador

# Regla de la rúbrica: la UI no toca Firestore
Get-ChildItem app\src\main -Recurse -Filter *.kt | Select-String 'FirebaseFirestore'   # sin salida
```

Backend (solo WP17):

```powershell
cd backend
npm.cmd run typecheck
npm.cmd run typecheck:scripts
npm.cmd run build
npm.cmd test
```

---

## 9. Definición de terminado (DoD de la fase)

1. Checkpoint 4 completo con evidencia real y fechada.
2. `AGENTS.md`, `PLAN_CUMPLIMIENTO_RUBRICA.md` y este plan actualizados con el estado **verificado**.
3. Sin secretos, `logcat` crudo, `.idea/misc.xml`, `backend/backups/` ni `app/schemas` generado a
   medias en los commits.
4. Un PR revisado a `CopiaHugo` (no push directo a `master` sin confirmación del usuario).
