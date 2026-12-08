# Evidencia — corrección del modo offline (2026-12-07)

Rama `jonycopia` · Android `com.sago.minutas` · backend Render `0.6.0-fase6`

## Problema reportado

Con el teléfono sin internet la app no entraba: mandaba a la pantalla de login y, si se
conseguía entrar, el formulario no tenía clientes y no dejaba guardar la minuta.

## Causa

1. `RestaurarSesionUseCase` descartaba la sesión guardada ante cualquier error, incluido
   `NetworkError`; sin red siempre caía al login.
2. El catálogo de clientes (`GET /clientes`) solo se pedía al abrir el formulario y no se
   guardaba, así que sin red el desplegable quedaba vacío. `MinutaFormScreen` bloquea el
   guardado sin cliente, por lo que crear una minuta offline era imposible.
3. El primer login **siempre** necesita internet (Google Credential Manager + Firebase); eso
   es una limitación del proveedor, no un bug. Solo se puede arrancar offline con una sesión
   ya guardada.

## Solución

- `auth/domain/RestaurarSesionUseCase.kt`: ante `NetworkError`/`UnknownError`/`5xx` conserva la
  sesión de DataStore y reconstruye el `Usuario` con `Session.toUsuarioOffline()`; solo `401`
  limpia la sesión.
- `clientes/data/local/ClienteCache.kt` + `ClienteDataStore.kt`: caché del catálogo en un
  DataStore propio (`sago_clientes`, qualifier `@ClienteDataStore`) para que el logout no la
  borre.
- `clientes/data/ClienteRepositoryImpl.kt`: guarda cada `GET /clientes` correcto y sirve la
  copia ante `NetworkError`/`UnknownError`; los errores HTTP reales no se ocultan.
- `SagoApplication.kt`: precarga el catálogo en cuanto hay sesión, para que baste con haber
  abierto la app una vez con red (no hace falta abrir el formulario en línea antes).
- `clientes/ui/ClienteDropdown.kt`: muestra «cargando», «sin catálogo guardado» con
  «Reintentar», o «sin clientes».
- `minutas/ui/gerente/MinutaBandejaGerenteViewModel.kt`: sin red pinta las pendientes de Room.
- Login (`strings.xml`, `values-en/strings.xml`, `LoginViewModel.kt`): avisa que la primera vez
  se necesita internet y traduce el error técnico «No credentials available».
- Room no cambió de esquema (sigue en v3); no hay migración nueva.

## Verificación

### Suites (esta máquina)

| Comprobación | Resultado |
|---|---|
| `assembleDebug` | BUILD SUCCESSFUL |
| `testDebugUnitTest` | **84 pruebas / 19 clases, 0 fallos** |
| `lintDebug` | **0 errores, 45 warnings** |
| `assembleDebugAndroidTest` | BUILD SUCCESSFUL |
| `connectedDebugAndroidTest` (`Pixel_10`, API 37) | **35 pruebas / 9 clases, 0 fallos** |
| `git diff --check` | limpio |

Clases nuevas o ampliadas:

- `RestaurarSesionUseCaseTest` (5): sin red y 5xx conservan la sesión; `401` la limpia.
- `ClienteRepositoryImplTest` (4): guarda al responder bien, sirve caché sin red, no tapa
  errores HTTP.
- `DataStoreClienteCacheTest` (4): guardar/leer en el DataStore real.
- `OfflineArranqueTest` (4, instrumentado): restauración sin red, `401`, y catálogo cacheado
  sobre DataStore real.
- `MinutaBandejaGerenteViewModelTest` (4): respaldo de Room cuando falla la red.

### Prueba manual en el emulador

Con sesión y catálogo sembrados en el DataStore real, modo avión activo y `force-stop`:

1. La app abre directo en «My minutas» con el operador guardado (no cae al login).
2. «New minuta» abre el formulario sin red.
3. El desplegable muestra el cliente cacheado `Cliente Offline DEMO`.
4. Al guardar, la minuta aparece en la lista como `Pendiente / Not synced`.

Transcripción completa: `verificacion-manual.txt`.
Capturas: `offline-01-lista-sin-red.png`, `offline-02-formulario.png`,
`offline-03-clientes-cacheados.png`, `offline-04-minuta-pendiente.png`.

> Nota: el AVD estaba en inglés y el formulario conserva algunos textos fijos en español
> (deuda de i18n de WP30, ajena a este cambio). Las capturas lo reflejan.

## Límites que siguen existiendo (por diseño)

- El **primer** inicio de sesión requiere internet (Google Sign-In + Firebase). La app lo
  indica en el login.
- No se debe cerrar sesión estando offline: volver a entrar exige red.
- `connectedDebugAndroidTest` desinstala `com.sago.minutas` al terminar, así que borra sesión
  y caché; cualquier prueba manual offline debe ir precedida de un login con red.
- Las fotos y las minutas pendientes siguen sincronizándose con `WorkManager` al volver la red
  (WP17/WP18, sin cambios en este trabajo).
