# Evidencias — Fase 4 (Room, offline, foto y demo)

**Fecha:** 2026-12-03/04 (hora local, UTC-6).
**Dispositivo:** `Pixel_10(AVD) - 17` (`emulator-5554`, API 37).
**Cuenta de las pruebas:** `bryan171005@gmail.com` (`operador`).
**Backend:** `https://sago-api.onrender.com` (Render, commit `0d961`).
**Rama:** `CopiaHugo`.
**Estado:** Fase 4 completa (F4.0, WP15–WP19). La etiqueta `v0.4.0-fase4` está creada y publicada
en `origin` sobre el commit `c0e08` (2026-12-04).

Esta carpeta contiene evidencia **real y reproducible**. No se incluyen tokens, cabeceras
`Authorization`, `logcat` crudo, credenciales ni capturas inventadas. Las lecturas de Firestore se
hicieron con el Admin SDK y un service account que vive fuera del repo.

## 1. Índice

### Cierre de Fase 4 — WP19

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Demo de modo avión (ficha) | `wp19-demo.md` | Guion completo: dos minutas creadas sin red (una con foto), reinicio sin red, sincronización automática y verificación en API/Firestore |
| Formulario con foto sin red | `wp19-01-formulario-foto-offline.png` | Foto de galería adjunta y preview con `airplane_mode_on=1` |
| Lista con pendiente | `wp19-02-lista-sin-sincronizar.png` | Minuta D con badge «Sin sincronizar», miniatura y aviso de pendientes |
| Reinicio sin red | `wp19-03-reinicio-sin-red.png` | Tras `force-stop`, la app reabre y sigue pintando las minutas locales y la foto |
| Sincronizada | `wp19-04-sincronizada.png` | Tras recuperar red ya no hay pendientes |
| Lista final | `wp19-05-lista-final.png` | Lista limpia desde la API, sin badges |
| Detalle con foto | `wp19-06-detalle-foto.png` | La foto de la minuta D servida por Coil |
| Log filtrado de sincronización | `wp19-sync-log.txt` | `POST /minutas` → `201` y `POST /minutas/{id}/foto` → `200` con `Worker result SUCCESS` |
| Verificación API/Firestore | `wp19-verificacion.txt` | `GET` de las dos minutas (`200`), `fotoUrl` `200 image/jpeg` (30 362 B) y documentos de Firestore |
| Verificación automática | `wp19-tests.txt` | `assembleDebug`, 61 unitarias, `lintDebug` y 31 instrumentadas en verde |

### WP18 — Foto real de evidencia + Coil

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Ficha WP18 | `wp18-foto.md` | Implementación, desviación de Coil 3.4.0, pruebas y dos ciclos reales |
| Formulario con foto | `wp18-01-formulario-foto.png` | Foto adjunta antes de crear la minuta |
| Pendiente y sincronizada | `wp18-02-lista-foto-pendiente.png`, `wp18-03-lista-sincronizada.png` | Badge y miniatura antes/después del worker |
| Reinicio sin red | `wp18-04-reinicio-sin-red.png` | Minuta y foto locales tras reabrir el proceso |
| Cámara | `wp18-05-detalle-foto-camara.png` | Foto tomada con `TakePicture` desde el detalle |
| Error y reintento | `wp18-06-foto-error-offline.png` | Reemplazo sin red con aviso y error visibles |
| Segundo ciclo | `wp18-07-lista-pendiente.png`, `wp18-08-lista-con-foto.png` | Ciclo limpio antes/después de sincronizar |
| Log filtrado | `wp18-sync-log.txt` | `POST` de minuta y foto con sus códigos |

### WP17 — WorkManager, `idLocal` e idempotencia

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Ficha WP17 | `wp17-sincronizacion.md` | Backend idempotente, reglas del worker y pruebas reales |
| Log de modo avión | `sync-modo-avion.txt` | Peticiones filtradas de los ciclos offline |
| Capturas | `wp17-01…wp17-08` | Creación offline, catálogo vacío, pendientes, sincronizadas, reinicio sin red y `errorSync` |
| Rechazo no recuperable | `wp17-errorsync.txt` | `4xx` distinto de `401` deja `errorSync` visible y no entra en bucle |

### WP16 — UI local-first

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Ficha WP16 | `wp16-offline.md` | Lectura desde Room + refresco en paralelo |
| Lista sin sincronizar | `wp16-01-lista-sin-sincronizar.png` | La UI pinta el estado local |
| Log offline | `wp16-02-offline-logcat.txt` | Sin red no se pisan las filas pendientes |

### WP15 — Base Room

| Evidencia | Archivo | Qué demuestra |
|---|---|---|
| Ficha y esquema | `room-schema.md` | Room 2.8.5, entidad, DAO, base v2 y esquemas exportados |
| Tests instrumentados | `androidtest-22-22.txt` | 22 tests en 6 clases el 2026-12-03 (incluye `MinutaDaoTest`) |

## 2. Cómo reproducir

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"

.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest   # requiere emulador/dispositivo
```

Para la demo: abrir la app con red y el formulario (para cargar el catálogo), activar el modo avión,
crear la minuta (con o sin foto), `adb shell am force-stop com.sago.minutas`, reabrir sin red,
desactivar el modo avión y esperar al worker (`adb logcat` filtrado por `OkHttpClient` y
`SyncPendientesWorker`). No pegar el `logcat` completo: puede contener tokens.

## 3. Pendientes conocidos

- El catálogo `GET /clientes` no está cacheado: crear sin red exige abrir el formulario con red antes.
- No hay endpoint `DELETE`: las minutas de prueba quedan en la cuenta `bryan171005` (22 en total).
- El aviso de error de la última carga offline permanece en pantalla hasta refrescar o reabrir.
