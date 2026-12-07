# WP15 — Base Room (evidencia)

**Fecha:** 2026-12-03 (hora local de la máquina).
**Dispositivo:** `Pixel_10(AVD) - 17` (`emulator-5554`, API 37).

## Dependencias

| Librería | Versión | Verificada en |
|---|---|---|
| `androidx.room:room-runtime` | 2.8.5 | `dl.google.com/dl/android/maven2/androidx/room/room-runtime/maven-metadata.xml` (200) |
| `androidx.room:room-compiler` | 2.8.5 (KSP) | mismo catálogo |
| `androidx.room:room-testing` | 2.8.5 (`androidTest`) | mismo catálogo |

No se añadió `room-ktx`: desde Room 2.7 el soporte de `Flow` está en `room-runtime`.

## Esquema exportado

- Ruta: `app/schemas/com.sago.minutas.minutas.data.local.SagoDatabase/1.json`
- `version = 1`, `identityHash = 472ab07b6a6cfc2d33875aeeb046df73`
- Tabla `minutas`, clave primaria `id` (TEXT). Columnas:

| Columna | Tipo | Nulo |
|---|---|---|
| `id` | TEXT | no (PK) |
| `cliente`, `vendedor`, `clienteId`, `clienteNombre`, `vendedorId`, `vendedorNombre` | TEXT | sí |
| `fecha` | TEXT | no |
| `fechaISO` | TEXT | sí |
| `hora`, `detalles` | TEXT | no |
| `talachear`, `semaforear`, `recolectarDesecho`, `recolectarRenovado` | INTEGER | no |
| `estatus` | TEXT | no |
| `fotoUrl` | TEXT | sí |
| `latitud`, `longitud` | REAL | sí |
| `ubicacionTexto` | TEXT | sí |
| `createdAt`, `updatedAt` | TEXT | sí |
| `pendienteSync` | INTEGER | no (default `0`) |
| `fotoLocal` | TEXT | sí |
| `fotoPendiente` | INTEGER | no (default `0`) |
| `intentosSync` | INTEGER | no (default `0`) |

Las actividades y la ubicación se aplanan en columnas; no hay converters.

## Tests

`MinutaDaoTest` (`app/src/androidTest/.../minutas/data/local/MinutaDaoTest.kt`), con
`Room.inMemoryDatabaseBuilder`:

Comando: `gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.sago.minutas.minutas.data.local.MinutaDaoTest"`

```
testsuites tests="6" failures="0" errors="0" skipped="0" time="1.512" timestamp="2026-12-03T02:20:08"
insertar_y_observar_por_vendedor                         OK
upsert_no_duplica_filas                                  OK
pendientes_de_sync_solo_devuelve_las_locales             OK
marcar_sincronizada_limpia_flag_y_copia_respuesta        OK
marcar_foto_subida_y_observar_pendientes_por_estatus     OK
observar_por_id_inexistente_devuelve_null                OK
```

## Verificación de compilación

```
assembleDebug            -> BUILD SUCCESSFUL
assembleDebugAndroidTest -> BUILD SUCCESSFUL
testDebugUnitTest        -> 12 clases, 39 tests, 0 fallos
lintDebug                -> 0 errors, 34 warnings
```

## Qué no cambia todavía

La UI sigue leyendo de la API. Room existe, compila y está probado, pero ninguna pantalla lo usa
aún: eso es WP16.
