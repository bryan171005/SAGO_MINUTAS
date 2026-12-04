# WP19 — Demo de modo avión, evidencias y cierre de Fase 4

**Fecha:** 2026-12-04 (hora local, UTC-6; el emulador y Render registran UTC).
**Dispositivo:** `Pixel_10(AVD) - 17` (`emulator-5554`, API 37).
**Cuenta:** `bryan171005@gmail.com` (`operador`).
**Backend:** `https://sago-api.onrender.com` con el commit `0d961` desplegado en Render.
**APK:** el de WP18 (commit `6f56d`), instalado con `adb install -r` para conservar los datos de la app.
**Estado:** WP19 completo; demo real verificada end-to-end. La etiqueta `v0.4.0-fase4` está creada y
publicada en `origin` sobre el commit `c0e08`.

## 1. Guion de la demo (rúbrica)

| Paso | Qué se hizo | Resultado |
|---|---|---|
| 1 | Con red se abrió el formulario y se cargó el catálogo (`Fersa`, `Setramex Transportes`). Después se activó el modo avión (`airplane_mode_on=1`). | Catálogo disponible sin red en esa sesión. |
| 2 | Se creó **«WP19 Demo C SinFoto»** (Fersa, 04/12/2026 12:50) sin red. | Badge «Sin sincronizar», aviso «Hay minutas sin sincronizar» y **ningún `POST`** en `logcat`. |
| 3 | Se abrió otro formulario (requirió un instante de red por el catálogo sin caché), se volvió a activar el modo avión y se creó **«WP19 Demo D Con Foto»** (Fersa, 04/12/2026 13:00) eligiendo la foto de galería. | Badge «Sin sincronizar» en la lista y **ningún `POST`**; archivo local `files/fotos/b03ba9b8-….jpg` de **30 362 bytes**. |
| 4 | `am force-stop com.sago.minutas` y reapertura **sin red**. | La sesión se restauró y las minutas siguieron visibles desde Room (C ya sincronizada y D pendiente con su miniatura); solo fallaron los `GET` esperados, **sin `POST`**. |
| 5 | Se desactivó el modo avión sin tocar la app. | `SyncPendientesWorker` arrancó solo: `POST /minutas` → `201` y `POST /minutas/b03ba9b8-…/foto` → `200`, con `Worker result SUCCESS`. |
| 6 | Verificación contra la API y Firestore. | Las dos minutas existen con su `id` de Room; la de foto responde `fotoUrl` `200 image/jpeg` (30 362 bytes). |
| 7 | Reapertura con red y detalle de la minuta con foto. | Lista sin badges y detalle con la foto servida por Coil. |

Aclaración honesta del paso 3: el catálogo `GET /clientes` no está cacheado, así que para abrir el
segundo formulario hubo que restablecer la red un momento. En ese instante el worker sincronizó **C**
(`createdAt 2026-12-04T07:39:19.720Z`); por eso en las capturas 02 y 03 solo **D** aparece como
pendiente. La limitación es la misma que documentan WP17 y WP18; el caso de dos filas pendientes
simultáneas está cubierto por `SincronizadorPendientesTest`.

Además hay un par previo de ensayo, también creado sin red y sincronizado: **A** («WP19 Demo A»,
12:30, sin foto, `942c40b1-…`) y **B** («WP19 Demo B Con Foto», 12:40, con foto, `d6703202-…`,
30 362 bytes).

## 2. Ciclo final (C sin foto + D con foto)

### Creación sin red

- Creadas con el modo avión activo; en `logcat` **no hay ninguna línea `--> POST`** mientras estuvieron
  offline (se limpió el buffer antes de cada creación y se comprobó tras crear).
- En la lista: «Hay minutas sin sincronizar», botón «Reintentar» y badge «Sin sincronizar» en D
  (`wp19-02-lista-sin-sincronizar.png`).
- D guardó la foto normalizada a JPEG en `filesDir/fotos/b03ba9b8-9126-4c85-a86c-c9d3f7805989.jpg`
  (30 362 bytes, la misma imagen de 71,45 kB de galería reducida por `AlmacenFotos`).

### Reinicio sin red

```
airplane_mode_on = 1
adb shell am force-stop com.sago.minutas
adb shell am start -n com.sago.minutas/.MainActivity
```

La app abrió directo en «Mis minutas» con las filas de Room y sus miniaturas; los `GET` fallaron por
DNS (`UnknownHostException`) y **no hubo `POST`** (`wp19-03-reinicio-sin-red.png`).

### Sincronización automática al volver la red

`wp19-sync-log.txt` conserva el registro filtrado (sin cabeceras ni tokens):

```
01:41:22.365  Starting work for ...SyncPendientesWorker
01:41:22.436  --> POST https://sago-api.onrender.com/api/v1/minutas
01:41:23.160  <-- 201 https://sago-api.onrender.com/api/v1/minutas (723ms)
01:41:23.198  --> POST https://sago-api.onrender.com/api/v1/minutas/b03ba9b8-.../foto
01:41:24.083  <-- 200 https://sago-api.onrender.com/api/v1/minutas/b03ba9b8-.../foto (880ms)
01:41:24.153  Worker result SUCCESS for Work [...]
```

El `POST` de la minuta usó como `idLocal` el `id` de Room, por lo que el documento quedó con ese mismo
`id` (sin duplicados).

## 3. Verificación en API y Firestore

Salida completa y reproducible en `wp19-verificacion.txt` (peticiones reales, sin token):

```
GET /minutas?page=1&limit=100 -> 200; total=22
GET /minutas/7677ec33-0206-49db-a962-b6ec1a1e8a2f -> 200
  detalles=WP19 Demo C SinFoto  fecha=04/12/2026  hora=12:50:00  estatus=Pendiente
GET /minutas/b03ba9b8-9126-4c85-a86c-c9d3f7805989 -> 200
  detalles=WP19 Demo D Con Foto  fecha=04/12/2026  hora=13:00:00  estatus=Pendiente
  GET fotoUrl -> 200  image/jpeg  bytes=30362
```

Firestore (lectura con el Admin SDK, credenciales fuera del repo):

```
7677ec33-… cliente=Fersa vendedor=bryan171005 fecha=04/12/2026 hora=12:50:00 fotoUrl=false
b03ba9b8-… cliente=Fersa vendedor=bryan171005 fecha=04/12/2026 hora=13:00:00 fotoUrl=true
```

`idLocal` no aparece como campo: el backend lo usa como **id del documento** (`doc(idLocal).create`),
que es justo el contrato de WP17. La lista final se pintó desde la API, sin badges
(`wp19-05-lista-final.png`), y el detalle muestra la foto (`wp19-06-detalle-foto.png`).

## 4. Capturas

| Archivo | Qué muestra |
|---|---|
| `wp19-01-formulario-foto-offline.png` | Formulario con la foto de galería adjunta y su preview, con el modo avión activo. |
| `wp19-02-lista-sin-sincronizar.png` | D pendiente con miniatura y badge; C ya sincronizada; aviso «Hay minutas sin sincronizar». |
| `wp19-03-reinicio-sin-red.png` | App reabierta en modo avión: D sigue pendiente con su foto local y C sigue visible. |
| `wp19-04-sincronizada.png` | Tras volver la red: ya no hay pendientes (el aviso de la carga offline sigue visible hasta reabrir). |
| `wp19-05-lista-final.png` | Lista limpia tras reabrir con red: C y D sin badge, con la fecha/hora de la API. |
| `wp19-06-detalle-foto.png` | Detalle de D con la foto servida por Coil. |

## 5. Verificación automática

Salida en `wp19-tests.txt` (2026-12-04):

```
assembleDebug             -> BUILD SUCCESSFUL
testDebugUnitTest         -> 16 clases, 61 tests, 0 fallos
lintDebug                 -> 0 errores, 36 warnings
assembleDebugAndroidTest  -> BUILD SUCCESSFUL
connectedDebugAndroidTest -> 31 tests en 8 clases, 0 fallos (Pixel_10, API 37)
```

WP19 no cambia código: los tests son los mismos de WP18 y se volvieron a ejecutar para dejar la corrida
fechada.

## 6. Hallazgos y pendientes

- **Catálogo de clientes sin caché:** impide crear dos minutas offline seguidas sin un instante de red.
  Es la única desviación del guion; el caso de dos pendientes simultáneas está cubierto por
  `SincronizadorPendientesTest` (WP17) y este documento no lo presenta como probado en runtime.
- **Aviso de error tras sincronizar:** la lista mantiene el mensaje de la última carga offline hasta
  que se reabre o se refresca con red; no oculta los datos de Room. Queda como detalle de UX.
- **Datos de prueba en producción:** la cuenta tiene **22 minutas**, 5 con prefijo `WP19` (A, B, C, D y
  una anterior del 01/12). No hay endpoint `DELETE`; se dejan como evidencia, igual que en WP17/WP18.
- **Sesión:** se sembró en DataStore un ID token del service account (caducidad 1 h) para no depender
  del login de Google, ya verificado en `docs/evidencias/fase-3/`. El resto del flujo es el real.
- **Etiqueta `v0.4.0-fase4`:** creada y publicada el 2026-12-04 sobre `c0e08`, con confirmación del
  usuario.

## 7. Checkpoint 4

- [x] Room persiste minutas y el esquema está exportado (`1.json` y `2.json`).
- [x] Crear sin red deja la minuta con «Sin sincronizar» y **sin** `POST`.
- [x] Al recuperar red, el worker sube con el mismo `idLocal` y no duplica.
- [x] La foto se captura, se guarda, se sube y se ve con Coil en lista y detalle.
- [x] Reiniciar sin red sigue mostrando las minutas locales y su foto.
- [x] Comandos de verificación en verde y demo real con dos minutas (una con foto) verificadas en
      `GET /minutas` y Firestore.
