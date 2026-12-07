# WP18 — Foto real de evidencia + Coil (evidencia)

**Fecha:** 2026-12-03/04 (hora local, UTC-6; el emulador y Render registran 2026-12-04 en UTC).
**Dispositivo:** `Pixel_10(AVD) - 17` (`emulator-5554`, API 37).
**Cuenta:** `bryan171005@gmail.com` (`operador`).
**Backend:** `https://sago-api.onrender.com` con el commit `0d961` ya desplegado (el mismo de WP17).
**Estado:** WP18 completo y verificado end-to-end en el emulador.

## 1. Qué se implementó

### Captura y almacenamiento

- Cámara con `ActivityResultContracts.TakePicture` (foto a resolución completa) y
  `FileProvider` (`${applicationId}.fileprovider` + `res/xml/file_paths.xml`, carpeta
  `cache/fotos/`). Se descartó `TakePicturePreview` porque devuelve solo un thumbnail.
- Galería con `ActivityResultContracts.OpenDocument` filtrado a `image/*`.
- `AlmacenFotos` copia la imagen a `filesDir/fotos/<minutaId>.jpg` **siempre como JPEG**:
  - lado mayor a 1280 px (con `inSampleSize` antes de decodificar y luego escalado),
  - calidad 80, bajando de 10 en 10 hasta calidad 40 si aún supera 5 MB (el tope del backend),
  - rotación aplicada según el EXIF (`androidx.exifinterface`),
  - el origen se descarta si pasa de 25 MB, para no agotar memoria.

### Room y sincronización

- `MinutaEntity` usa las columnas que ya existían: `fotoLocal` (ruta) y `fotoPendiente` (flag).
  No hubo cambio de esquema en WP18 (la base sigue en v2).
- `MinutaDao`: `registrarFotoLocal` (ruta + pendiente + limpia `errorSync`), `fotosPendientes`
  (solo filas ya sincronizadas, con foto local y sin error), `reintentarFoto` (limpia el error y
  vuelve a encolar) y `marcarFotoSubida` (guarda `fotoUrl`, baja el flag y **conserva** la foto
  local).
- `AdjuntarFotoUseCase` decide el camino:
  - minuta local (`pendienteSync = true`) o inexistente → guarda y encola; el worker la sube
    cuando la creación termine;
  - minuta ya sincronizada → sube en el acto; si falla, deja la foto local y encola el reintento.
- `SincronizadorPendientes` ahora itera **primero minutas y después fotos**. Para las fotos aplica
  las mismas reglas que WP17: red/`5xx` → `REINTENTAR`, `401` → `SESION_INVALIDA`, otro `4xx` →
  `errorSync`. Si el archivo local no existe o la API no devuelve `fotoUrl`, también marca
  `errorSync` en vez de reintentar en bucle.
- El multipart se arma con `parteFoto(File)` y `image/jpeg`; se eliminaron `mimeDeFoto`,
  `MimeFotoTest` y `SubirFotoMinutaUseCase` (la foto siempre se normaliza a JPEG).

### UI

- Detalle: captura/galería, `AsyncImage` de Coil con `model = fotoLocal?.let(::File) ?: fotoUrl`
  (la foto local se pinta al instante), aviso «Foto guardada en el dispositivo, pendiente de
  subir», «Reintentar subida» y el error de subida visible.
- Formulario: foto **opcional** con preview; al crear la minuta se guarda en Room y se encola.
- Lista: miniatura de 64 dp con `AsyncImage` (local primero, luego `fotoUrl`).
- `MinutaDetailViewModel` limpia el aviso de error cuando Room emite la fila ya subida
  (`fotoPendiente = false` y `fotoUrl != null`), para que un reintento automático en segundo plano
  no deje un error obsoleto en pantalla.

### Dependencias

- Coil **3.4.0** (`coil-compose` + `coil-network-okhttp`) y `androidx.exifinterface:1.4.2`.
- **Desviación del plan** (decía Coil 3.6.3): se comprobó en el `aar-metadata.properties` de los
  AAR cacheados que `coil-compose-android:3.6.3` tiene `minCompileSdk=37`, mientras que el
  proyecto compila con `compileSdk 36.1`. `3.4.0` declara `minCompileSdk=35`. Fijar 3.6.3 obliga
  a subir el SDK de compilación, que no es parte de WP18.

## 2. Verificación automática (2026-12-03)

```
assembleDebug             -> BUILD SUCCESSFUL
testDebugUnitTest         -> 16 clases, 61 tests, 0 fallos
assembleDebugAndroidTest  -> BUILD SUCCESSFUL
connectedDebugAndroidTest -> 31 tests, 0 fallos (Pixel_10, API 37)
lintDebug                 -> 0 errores, 36 warnings
```

Los 2 warnings nuevos (34 → 36) son los avisos de versión de Coil (`3.4.0` → `3.6.3`), esperados
por la desviación anterior.

Instrumentadas (8 clases, 31 tests):

```
ExampleInstrumentedTest                                        1
DataStoreSessionManagerInstrumentedTest                        5
MinutaOfflineIntegrationTest                                   3
MinutaDaoTest                                                  9
MinutaMigracionTest                                            1
SincronizadorPendientesTest                                    7
MinutaFormScreenTest                                           3
MinutaListScreenTest                                           2
```

Pruebas nuevas o ampliadas de WP18:

- `EscaladoFotoTest` (5, unitarias): no escala si ya cabe, limita el lado mayor conservando la
  proporción, nunca deja un lado en 0, respeta dimensiones inválidas y verifica el muestreo previo
  a decodificar.
- `AdjuntarFotoUseCaseTest` (5, unitarias): minuta pendiente guarda y encola sin llamar a la API;
  minuta sincronizada sube en el acto; si la subida falla conserva la foto y encola; una imagen
  ilegible no toca Room ni la cola; una minuta ausente de Room se trata como pendiente.
- `MinutaDetailViewModelTest` (5, unitarias): pinta la fila de Room, subida OK limpia el error,
  foto ilegible muestra `error_foto`, el aviso se limpia cuando el worker sube la foto y
  «Reintentar subida» solo encola (no vuelve a pedir la imagen).
- `SincronizadorPendientesTest` (+1): sube la foto local **después** de sincronizar la minuta.
- `MinutaDaoTest` (+1): la foto local entra a la cola solo si la minuta ya se sincronizó.

## 3. Pruebas reales en el emulador (modo avión)

Registro filtrado del segundo ciclo en `wp18-sync-log.txt` (sin cabeceras ni tokens). El mismo
registro se usó para WP17; no se volvió a probar el login con Google, la sesión se sembró en
DataStore con un ID token del service account (caducidad 1 h) y todo lo demás es el flujo real.

### Ciclo 1 — crear sin red con foto de galería

1. Con red se abrió el formulario y se cargaron los clientes.
2. Modo avión activo (`airplane_mode_on=1`, `ping` → `Network is unreachable`) y se eligió
   `wp18-foto-galeria.jpg` de la galería del sistema.
3. Se creó la minuta **`138712d5-ae7e-47fc-95da-e58cb6dfdb23`** (Fersa, 04/12/2026 10:05,
   «WP18 Foto Offline») con la foto adjunta:
   - en `logcat` **no aparece ningún `POST`**;
   - la lista muestra la miniatura, el badge «Sin sincronizar» y «Hay minutas sin sincronizar»
     (`wp18-02-lista-foto-pendiente.png`);
   - el archivo existe en el dispositivo: `files/fotos/138712d5-….jpg`, **30 362 bytes**.
4. Al desactivar el modo avión, sin tocar la app, el worker envió la minuta y después la foto.
5. Comprobación contra la API:

```
GET /api/v1/minutas/138712d5-ae7e-47fc-95da-e58cb6dfdb23 -> 200
cliente=Fersa  estatus=Pendiente  fecha=04/12/2026  hora=10:05:00
fotoUrl=https://firebasestorage.googleapis.com/v0/b/sago-minutas.firebasestorage.app/o/fotos%2F138712d5-….jpg?alt=media
GET fotoUrl -> 200, 30 362 bytes, image/jpeg
```

### Reinicio sin red

Se activó el modo avión, `am force-stop` y se reabrió la app (`wp18-04-reinicio-sin-red.png`):
la sesión se restauró, la lista siguió pintando la minuta y su foto desde Room, y solo fallaron
los `GET` por DNS (`UnknownHostException`); **ningún `POST`**.

### Cámara en el detalle

Con red, desde el detalle se pulsó «Capturar foto», se tomó la foto con la cámara del sistema y se
confirmó con «Done» (`wp18-05-detalle-foto-camara.png`). La app subió la foto (la minuta ya estaba
sincronizada) y la comprobación contra la API lo confirma con el cambio de tamaño:

```
GET fotoUrl -> 200, 14 502 bytes, image/jpeg   (antes: 30 362 bytes)
```

### Reemplazo de foto sin red y reintento

1. Con modo avión se eligió otra imagen de la galería para la misma minuta.
2. La app intentó subirla (`--> POST …/foto`), falló por falta de red y mostró
   «Foto guardada en el dispositivo, pendiente de subir» + el error de subida
   (`wp18-06-foto-error-offline.png`). El archivo local quedó intacto
   (`files/fotos/138712d5-….jpg`, 31 420 bytes).
3. Al recuperar la red, el worker subió la foto solo (`<-- 200 …/138712d5-…/foto (2092 ms)` en el
   registro de la sesión), así que el botón «Reintentar subida» ya no estaba cuando se fue a
   pulsarlo. **El camino manual no se pudo ejercitar en runtime en ese ciclo**: está cubierto por
   `MinutaDetailViewModelTest.reintentar_subida_encola_la_foto_sin_pedirla_de_nuevo` y por el
   comportamiento del worker (limpia el aviso al subir). No se fuerza un fallo artificial.

### Ciclo 2 — ciclo limpio para el registro

1. Con red se abrió el formulario; se activó el modo avión y se adjuntó de nuevo
   `wp18-foto-galeria.jpg`.
2. Se creó la minuta **`acdd51cb-610c-4663-81de-1989bb304c11`** (Fersa, 04/12/2026 11:05,
   «WP18 Foto Final»): sin `POST` mientras estuvo offline, miniatura y badge en la lista
   (`wp18-07-lista-pendiente.png`), archivo local de **30 362 bytes**.
3. Al reactivar la red el worker la subió sola. `wp18-sync-log.txt` conserva el registro:
   `POST /api/v1/minutas` → `201`, y acto seguido
   `POST /api/v1/minutas/acdd51cb-…/foto` → `200`.
4. Comprobación contra la API:

```
GET /api/v1/minutas/acdd51cb-610c-4663-81de-1989bb304c11 -> 200
cliente=Fersa  fecha=04/12/2026  hora=11:05:00
GET fotoUrl -> 200, 30 362 bytes, image/jpeg
```

5. La lista quedó sin badge, con la miniatura pintada por Coil (`wp18-08-lista-con-foto.png`).

## 4. Capturas

| Archivo | Qué muestra |
|---|---|
| `wp18-01-formulario-foto.png` | Formulario con la foto de galería adjunta y su preview, aún sin red. |
| `wp18-02-lista-foto-pendiente.png` | Minuta local con miniatura, «Sin sincronizar» y aviso de pendientes. |
| `wp18-03-lista-sincronizada.png` | La misma minuta ya sincronizada, sin badge, con miniatura. |
| `wp18-04-reinicio-sin-red.png` | App reabierta en modo avión: minuta y foto locales visibles. |
| `wp18-05-detalle-foto-camara.png` | Detalle con la foto tomada con la cámara. |
| `wp18-06-foto-error-offline.png` | Reemplazo de foto sin red: pendiente de subir y error visibles. |
| `wp18-07-lista-pendiente.png` | Segundo ciclo: minuta «WP18 Foto Final» pendiente y con foto. |
| `wp18-08-lista-con-foto.png` | Segundo ciclo ya sincronizado, con miniatura. |

## 5. Hallazgos y pendientes

- **Coil 3.4.0 en vez de 3.6.3** (ver arriba). Documentado como desviación; no bloquea la rúbrica.
- **Catálogo de clientes sin caché:** sigue igual que en WP17; crear sin red solo funciona si el
  formulario se abrió con red en la misma sesión. Los dos ciclos se hicieron así.
- **Datos de prueba en producción:** la cuenta `bryan171005` tiene ahora **7 minutas**; las dos
  nuevas de WP18 son `138712d5-ae7e-47fc-95da-e58cb6dfdb23` («WP18 Foto Offline») y
  `acdd51cb-610c-4663-81de-1989bb304c11` («WP18 Foto Final»), ambas con `fotoUrl` que responde
  `200`. No hay endpoint `DELETE`; se dejan como evidencia.
- **URL de foto estable:** el backend guarda `fotos/<minutaId>.jpg`, así que reemplazar la foto
  conserva la URL. En el dispositivo el detalle pinta primero el archivo local, de modo que el
  cambio se ve al instante aunque Coil tenga cacheada la URL.
- **Login con Google:** no se re-probó en esta sesión (sesión sembrada, igual que WP17); sigue
  verificado en `docs/evidencias/fase-3/`.
