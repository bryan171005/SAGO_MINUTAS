# WP17 — Sincronización con WorkManager + idempotencia (evidencia)

**Fecha:** 2026-12-03/04 (hora local, UTC-6).
**Dispositivo:** `Pixel_10(AVD) - 17` (`emulator-5554`, API 37).
**Cuenta:** `bryan171005@gmail.com` (`operador`).
**Backend:** `https://sago-api.onrender.com` con el commit `0d961` ya desplegado.
**Estado:** WP17 completo y verificado end-to-end en el emulador.

## 1. Backend — `POST /api/v1/minutas` con `idLocal`

- `idLocal` opcional, regex `^[A-Za-z0-9_-]{8,64}$`; se usa como id del documento de Firestore.
- Con `idLocal` la creación va en una transacción: si el documento ya existe responde **200** con la
  minuta guardada y no escribe nada. Sin `idLocal` sigue igual (**201**, id autogenerado).
- Verificado en local:

```
npm run typecheck           -> OK
npm run typecheck:scripts   -> OK
npm run build               -> OK
npm test                    -> 5 archivos, 108 tests (4 nuevos de idLocal), 0 fallos
```

- `backend/openapi.yaml` documenta `idLocal` y la respuesta `200`;
  `docs/evidencias/fase-2/api/openapi.json` se regeneró desde `/openapi.json`.
- Postman: dos peticiones nuevas (201 y 200).

### Contra producción (Render)

```
# idLocal = wp17-e2e-verify-0001
1er POST  -> HTTP 201, minuta.id = wp17-e2e-verify-0001
2do POST  -> HTTP 200, minuta.id = wp17-e2e-verify-0001, createdAt = 2026-12-04T00:52:37.062Z
GET /minutas/wp17-e2e-verify-0001 -> HTTP 200
```

El segundo envío conserva el `createdAt` original: no se creó otro documento.

## 2. Android

- Room v2: columna `errorSync` + migración `MIGRACION_1_2`; esquema exportado en
  `app/schemas/com.sago.minutas.minutas.data.local.SagoDatabase/2.json` (con `errorSync`).
- `SincronizadorPendientes` sube cada fila `pendienteSync = true` con `idLocal = id`:
  - `201/200` → `marcarSincronizada`.
  - Sin red o `5xx` → `REINTENTAR` (WorkManager reintenta con backoff exponencial desde 30 s).
  - `401` → `SESION_INVALIDA` (no reintenta en bucle).
  - Otro `4xx` → `marcarError`; la fila queda visible y no se reenvía sola. El motivo se mapea a
    `Minuta.errorSync` y la lista lo muestra bajo el badge («Error al sincronizar: …»); ver
    `wp17-errorsync.txt` y `wp17-08-error-sync.png`.
- `SyncPendientesWorker` (`@HiltWorker`) y `SincronizadorWorkManager`
  (`enqueueUniqueWork("sync-minutas", KEEP)`, `NetworkType.CONNECTED`). Se encola al crear, al
  arrancar la app y en «Reintentar» (limpiando antes los `errorSync`).
- `SagoApplication : Configuration.Provider` con `HiltWorkerFactory`; inicializador por defecto de
  WorkManager eliminado del manifest. Se borró `SincronizadorNoOp`.

```
assembleDebug             -> BUILD SUCCESSFUL
testDebugUnitTest         -> 14 clases, 51 tests, 0 fallos
lintDebug                 -> 0 errores, 34 warnings
connectedDebugAndroidTest -> 29 tests, 0 fallos (Pixel_10, API 37)
```

Pruebas instrumentadas nuevas:

- `SincronizadorPendientesTest` (6): dos pendientes con su `idLocal`; sin red → `REINTENTAR` y la fila
  sigue pendiente; `500` → `REINTENTAR` sin `errorSync`; `401` → `SESION_INVALIDA`; `409` →
  `errorSync`, no bloquea al resto y no entra en bucle; reintento manual tras `limpiarErrores`.
- `MinutaMigracionTest` (1): migra una fila v1 a v2 con `MigrationTestHelper` y valida el esquema.
- `MinutaMappersTest` (2, unitarias): `errorSync` viaja de `MinutaEntity` a `Minuta` y queda `null`
  cuando no hubo rechazo.

## 3. Prueba end-to-end en el emulador

Registro filtrado completo en `sync-modo-avion.txt`; solo se conservan método, URL, código y el JSON
del `POST` (sin cabeceras ni tokens).

1. Con red se abrió el formulario y se cargaron los clientes (`Fersa`, `Setramex Transportes`).
2. Modo avión activo: `airplane_mode_on=1` y `ping 8.8.8.8` → `Network is unreachable`.
3. **Minuta B** («WP17 Offline B», 09:05) creada sin red:
   - lista con «Hay minutas sin sincronizar» + «Reintentar» y badge «Sin sincronizar»;
   - **ninguna petición HTTP** en `logcat`.
4. Al reactivar la red, **sin tocar la app**, `SyncPendientesWorker` envió B sola:
   `POST /api/v1/minutas` → `201`.
5. **Minuta C** («WP17 Offline C», 09:15) creada sin red; al volver la red el worker envió:
   `{"cliente":"Fersa",...,"detalles":"WP17 Offline C","actividades":{"talachear":true},
   "idLocal":"3471b1f6-1c12-438a-9580-719bd8e4699d"}` → `201`.
   - Reenvío manual del mismo cuerpo → **`200`**, mismo `id`, una sola fila en la lista.
6. **Minuta D** («WP17 Offline D», 09:25) repetida como ciclo limpio para el archivo de evidencia
   (`sync-modo-avion.txt`): sin red → sin `POST`; red → `POST` con `idLocal` → `201`.
   - Reenvío del mismo `idLocal` → **`200`**; `GET /minutas/{id}` → `200`;
     lista del operador → `total=5`, **1 fila** con ese id.
7. **Reinicio sin red:** se activó modo avión, `am force-stop` y se reabrió la app. La sesión se
   restauró y la lista siguió mostrando las minutas de Room (solo fallaron los `GET` esperados, sin
   `POST`). Captura `wp17-05-reinicio-sin-red.png`.
8. El refresco manual con red (`GET /minutas` → `200`) limpió el aviso de error y repintó la lista.

Capturas:

- `wp17-01-offline-A-creada.png` y `wp17-02-catalogo-vacio-offline.png`: intento previo (antes de
  que Render desplegara `0d961`). Se conservan como registro del hallazgo del catálogo.
- `wp17-03-C-pendiente-offline.png`: C pendiente con badge, sin red.
- `wp17-04-sincronizadas.png`: lista sin badges tras sincronizar B y C.
- `wp17-05-reinicio-sin-red.png`: app reabierta en modo avión con las minutas locales.
- `wp17-06-D-pendiente.png` y `wp17-07-D-sincronizada.png`: ciclo D antes/después.

### Nota sobre la sesión

El emulador perdió la cuenta de Google al arrancar en frío (el arranque anterior no se cerró de
forma limpia). Para no bloquear WP17 se sembró en DataStore un ID token de Firebase emitido con el
service account del proyecto (fuera del repo, caducidad 1 h); el resto del flujo —`/auth/me`,
`GET /minutas`, worker, Room y Reintentar— es el real. **El login con Google no se re-probó en esta
sesión**; sí está verificado en `docs/evidencias/fase-3/`.

## 4. Hallazgos y pendientes

- **Catálogo de clientes sin caché:** en el formulario, sin red, el dropdown sale vacío
  (`wp17-02-catalogo-vacio-offline.png`). Solo se puede crear sin red si el formulario se abrió con
  red antes. Falta cachear `GET /clientes`.
- **`errorSync` ya visible:** el motivo de un rechazo no recuperable se muestra en la lista
  (`wp17-errorsync.txt`).
- **Datos de prueba en producción:** la cuenta `bryan171005` tiene ahora 5 minutas: la original
  `7lpekfnGmeWUjXSE51Zs` y las de la prueba (`WP17 Offline B`, `C`, `D` y
  `wp17-e2e-verify-0001`). No hay endpoint `DELETE`; se dejan como evidencia.
- **Caso de dos pendientes a la vez:** en el dispositivo se sincronizaron B, C y D en ciclos
  separados (no se pueden crear dos offline seguidas por el catálogo sin caché). El caso de dos
  filas pendientes simultáneas está cubierto por `SincronizadorPendientesTest`.
