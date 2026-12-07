# WP16 — Repositorio offline-first y UI con estado local (evidencia)

**Fecha:** 2026-12-03.
**Dispositivo:** `Pixel10_API36(AVD)` — Android 16 (API 36), `emulator-5554`, aceleración AEHD.
**Comandos:**

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat connectedDebugAndroidTest
```

## Resultado

`androidtest-22-22.txt`: **22 tests, 0 fallos, 0 errores, 0 omitidos**.

| Clase | Tests |
|---|---|
| `ExampleInstrumentedTest` | 1 |
| `DataStoreSessionManagerInstrumentedTest` | 5 |
| `MinutaOfflineIntegrationTest` (WP16, nueva) | 3 |
| `MinutaDaoTest` (WP15, ampliada en WP16) | 8 |
| `MinutaFormScreenTest` | 3 |
| `MinutaListScreenTest` (WP16, nueva) | 2 |

## Qué demuestra cada evidencia

### `MinutaOfflineIntegrationTest` (Room en memoria + `MinutaApi` falsa)

1. `crear_local_persiste_y_sobrevive_a_un_refresco_sin_red`
   - `crearLocal` genera un UUID, guarda `pendienteSync = true`, `estatus = "Pendiente"` y encola
     una sincronización (`Sincronizador.encolarSincronizacion`).
   - **No se invoca `MinutaApi.crear`** (`crearLlamadas == 0`), es decir no hay `POST /api/v1/minutas`.
   - Un `refrescar` que termina en `NetworkError` **no** borra la fila local.
2. `refrescar_con_red_agrega_la_del_servidor_y_conserva_la_local`
   - El upsert de la API agrega la minuta remota y deja intacta la local pendiente.
3. `refrescar_no_pisa_una_fila_pendiente_que_el_servidor_tambien_devuelve`
   - Si el servidor devuelve el mismo `id`, la fila con `pendienteSync = true` conserva sus datos
     locales (no se sobreescribe el estatus).

### `wp16-02-offline-logcat.txt`

Salida de `adb shell am instrument` para esa clase y `logcat` filtrado:

- 3 tests OK.
- 0 líneas `--> POST`.
- 0 apariciones de `Authorization` y 0 de `eyJ` (no se filtra ningún token).

### `wp16-01-lista-sin-sincronizar.png`

Captura real (PNG, 1080x2400) del composable `MinutaListScreen` renderizado en el emulador por
`MinutaListScreenTest`, con una minuta pendiente y otra sincronizada: se ve el badge
**"Sin sincronizar"** solo en la pendiente y el botón **"Reintentar"**. El PNG se extrajo con
`adb pull` desde `getExternalFilesDir()` antes de desinstalar el APK de test.

## Limitaciones (honestas)

- La demo "modo avión con login real" no se ejecutó: el AVD es headless y no tiene una cuenta Google
  con sesión. La verificación runtime se hizo con un test instrumentado que usa Room real y una API
  falsa, más la captura del test Compose. La app sigue leyendo de Room en las pantallas reales.
- La sincronización real (`POST` con `idLocal`, worker) es WP17. En WP16 `SincronizadorNoOp` solo
  registra la intención: el badge permanece hasta WP17.
- `MinutaDetailScreen` ya observa `fotoLocal` en el modelo, pero **no** la pinta todavía: mostrar la
  foto local con Coil es WP18. Mientras la minuta esté pendiente, el botón de subir foto queda
  deshabilitado con el aviso `minuta_foto_espera_sync`.
- La bandeja del gerente (`MinutaBandejaGerenteViewModel`) sigue leyendo la API; se migrará cuando
  exista la sincronización (WP17/WP19).
