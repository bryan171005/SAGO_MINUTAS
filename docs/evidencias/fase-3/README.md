# Evidencias - Fase 3 (WP10, WP11, WP12, auth en runtime y arreglo de WP13)

**Fecha:** 2026-12-01
**Rama:** `CopiaHugo`
**Base:** `ee732` (WP11)
**Alcance:** base arquitectónica Android, autenticación con Google/API, WP11 (red, sesión y DI) y
la verificación real en emulador de login, logout y camino `401`. WP13 (minutas vía API y
navegación por rol) queda para la siguiente entrega.

Esta carpeta contiene evidencia **local y reproducible**. No se capturó ningún Firebase ID token ni
se inventaron capturas de Firebase, Render o Storage.

## 1. Índice

| Evidencia | Archivo | Qué demuestra | Estado |
|---|---|---|---|
| Compilación | `tests.txt` | `assembleDebug` con `EXIT_CODE=0` | ✅ |
| Tests unitarios | `tests.txt` | 9 clases, **28 tests**, 0 fallos/errores | ✅ |
| Tests instrumentados | `tests.txt` | 2 clases, **6 tests** en `Pixel_10` (API 37), 0 fallos | ✅ |
| Lint | `tests.txt` | `lintDebug` con `EXIT_CODE=0` | ✅ |
| Diff de whitespace | `tests.txt` | `git diff --check` con `EXIT_CODE=0` (solo avisos LF→CRLF de Git) | ✅ |
| Pantalla de login (sin sesión) | `login-pantalla.png`, `login-pantalla.txt` | La app arranca con Hilt/DataStore tras WP11 y muestra el login; el `.txt` es el volcado real de `uiautomator` | ✅ |
| Login real con Google | `login-real-google.txt` | `POST /auth/google` → `200` con `rol: "gerente"`; sesión persistida (1328 bytes) y `GET /auth/me` → `200` con `Authorization: ██` tras reiniciar el proceso | ✅ |
| Sesión restaurada en arranque en frío | `sesion-restaurada.png` | Tras `am force-stop`, la app entra directo a la pantalla de minuta sin pasar por el login | ✅ |
| Logout explícito | `logout.txt` | DataStore 1328 → 0 bytes, vuelta a login y, tras `force-stop` + reabrir, **no** auto-entra (sin llamada a `/auth/me`); sin crash. Incluye el volcado de `uiautomator` con los textos del login; la captura de pantalla se descartó por salir corrupta y no se commitea | ✅ |
| `401` en runtime | `401.txt`, `401-pantalla.png` | `GET /auth/me` → `401` con el token invalidado; `refresh()` devuelve `null`, la sesión se borra (1328 → 0 bytes) y la app vuelve a login en una sola petición, sin crash | ✅ |
| Navegación por rol | `SagoNavHost.kt` (código), `a2-gerente-runtime.txt`, `a3-operador-runtime.txt` | Implementada: operador → `MINUTA_LISTA`, gerente → `MINUTA_BANDEJA_GERENTE`. Verificada en runtime: el gerente en A2 (2026-12-02) y el operador en A3 (2026-12-03) | ✅ |
| Test de UI Compose del formulario | `androidtest-9-9.txt` | **9 tests en 3 clases, 0 fallos** en `Pixel_10` (API 37) el 2026-12-03, incluidos los 3 de `MinutaFormScreenTest`; la primera corrida falló por un hilo mal usado en el test y destapó dos bugs reales de WP13 (dropdown sin `cargarClientes()` y sin `menuAnchor()`), ya corregidos | ✅ |
| Capturas de WP13 (login, bandeja y autorización del gerente) | `wp13-01-login.png`, `wp13-02-bandeja.png`, `wp13-03-autorizada.png` | Capturas del flujo WP13 tomadas durante el arreglo; no sustituyen a A2/A3 | ✅ |
| Arreglo del build de WP13 | `wp13-build-fix.txt` | El tip `014f1` no compilaba (4 errores + el fake del test); tras el arreglo `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` (28/0) y `lintDebug` (0 errores) en verde el 2026-12-02 | ✅ |
| A2 — rol gerente en runtime | `a2-gerente-runtime.txt` + `a2-01…a2-12` | Login/sesión, bandeja, detalle y «Volver», alta de minuta (`POST` 201), foto (`415` → fix de MIME → `200` con URL pública), `PATCH` 200 con un solo envío en doble toque y `409` con mensaje localizado, todo contra Render | ✅ |
| A3 — rol operador y `403` en runtime | `a3-operador-runtime.txt` + `a3-01…a3-04` | Login/sesión con `bryan171005@gmail.com`, «Mis minutas» filtrado por vendedor, alta de minuta (`POST` 201) que aparece en el histórico (`GET` 200), detalle (`GET /minutas/{id}` 200) y `PATCH /estatus` como operador → **403 `FORBIDDEN` («Rol insuficiente»)** sin cambiar el estatus | ✅ |

El detalle de la corrida real (líneas de logcat ya filtradas, rol devuelto por la API y árbol de
accesibilidad) está en `login-real-google.txt`. El cuerpo de `POST /auth/google` contiene el
`idToken` de Google y **no** se guarda; el header `Authorization` aparece redactado por el
interceptor.

## Correcciones posteriores a la revisión

- `RestaurarSesionUseCase` conserva la sesión ante `NetworkError` y `UnknownError`.
- Solo elimina la sesión ante `401 UNAUTHORIZED`.
- Se añadieron 3 tests de regresión en `RestaurarSesionUseCaseTest`.
- Las reglas de respaldo excluyen `datastore/` de nube y transferencia del dispositivo,
  evitando que el Firebase ID token almacenado en DataStore se copie en un backup.

## 2. Lo implementado en WP10

- `@HiltAndroidApp` en `SagoApplication` y `MainActivity` convertido en host delgado con
  `SagoTheme` + `SagoNavHost`.
- Paquetes por feature: `auth/`, `navigation/`, `core/di`, `core/network`, `core/session`,
  `core/ui/theme`. `uisago/screens/minutascreen.kt` queda como destino temporal hasta WP11.
- `core/network`: `ApiClient`, `AuthInterceptor`, `ApiResult`, `safeApiCall` y decodificación del
  sobre de error `{ "error": { "code", "message" } }`. Ante `401`, `AuthRepositoryImpl.me()`
  renueva una vez el Firebase ID token y reintenta.
- `core/session`: `SessionManager` con DataStore para token, uid, rol, nombre y email; logout
  limpia la sesión, cierra Firebase Auth y llama a `ClearCredentialStateRequest`.
- `auth`: Credential Manager + Google ID token → Firebase Auth → Firebase ID token → API;
  `LoginViewModel`, `SessionViewModel`, casos de uso y tests unitarios.
- Todos los textos nuevos del login/sesión están en `res/values/strings.xml`.
- No hay `FirebaseFirestore` en `auth/`, `core/`, `navigation/` ni en el `MainActivity`.

### WP11 — red, sesión y DI (2026-12-01)

- `core/network/HttpClientFactory` es la única fábrica de `OkHttpClient`: agrega el
  `AuthInterceptor`, un `HttpLoggingInterceptor` con `BODY` solo en debug y `redactHeader`
  para `Authorization`, y timeouts de 30 s en connect/read/write.
- `NetworkModule` ya no construye el cliente a mano; delega en la fábrica con
  `BuildConfig.DEBUG`.
- `core/session/SessionDataStore.kt` expone la única instancia de DataStore
  (`sago_session`) y `AppModule.provideSessionDataStore` la entrega a
  `DataStoreSessionManager`, que ahora recibe `DataStore<Preferences>` en vez de `Context`.
- Tests nuevos:
  - `HttpClientFactoryTest` (JVM): timeouts de 30 s, `BODY` en debug, `NONE` en release y el
    `AuthInterceptor` antes del logging.
  - `DataStoreSessionManagerTest` (JVM): `save`, `updateToken`, `updateProfile` y `clear` sobre un
    `DataStore` en memoria.
  - `DataStoreSessionManagerInstrumentedTest` (emulador): los mismos casos con DataStore real
    respaldado por archivo. Se separó del test JVM porque DataStore 1.3 usa `File.renameTo` y en
    JVM/Windows no puede reemplazar el archivo existente (`FileMoves.android.kt:33`).
- La app se reinstaló y abrió en `Pixel_10`: `mCurrentFocus` apunta a
  `com.sago.minutas/.MainActivity`, sin `FATAL EXCEPTION` en logcat, y `uiautomator` confirma los
  textos del login (`login-pantalla.txt`). No se inició sesión.

### WP12 — verificación en runtime del ciclo de sesión (2026-12-01)

Todo se ejecutó en el emulador `Pixel_10` (API 37) contra
`https://sago-api.onrender.com/api/v1/` con la cuenta `hugoponcegonzalez50@gmail.com`
(`rol: gerente`). No se capturaron tokens.

- **Login real:** `POST /auth/google` → `200` y sesión persistida (1328 bytes). Detalle en
  `login-real-google.txt`.
- **Restauración:** tras `am force-stop`, `GET /auth/me` → `200` con `Authorization` redactado y la
  app entra directo a la pantalla de minuta (`sesion-restaurada.png`).
- **Logout** (`logout.txt`): al pulsar “Cerrar sesión”, DataStore pasa de 1328 a 0 bytes y la UI
  vuelve a `Iniciar sesión`. Tras reiniciar, la app **no** auto-entra porque
  `RestaurarSesionUseCase` no llama a `/auth/me` sin sesión guardada. Firebase Auth queda en su
  esqueleto (65 bytes) y no hay `FATAL EXCEPTION`. No hay captura de pantalla del logout: la que se
  tomó salió corrupta y se descartó; el estado queda probado por el volcado de `uiautomator`.
- **`401`** (`401.txt`): se invalidó la firma del ID token dentro del DataStore (mismos bytes, firma
  sustituida por `A`) y se borró el usuario persistido de Firebase Auth, para que
  `FirebaseTokenRefresher.refresh()` devolviera `null`. Al arrancar, `GET /auth/me` → `401`; la app
  borró la sesión (1328 → 0 bytes) y volvió a login **en una sola petición**, sin reintentos ni
  crash. El arranque posterior no hizo ninguna llamada de red.

Cómo se forzó el `401` sin tocar código ni backend (resumen reproducible):

```powershell
adb shell am force-stop com.sago.minutas
# 1) invalidar la firma del ID token en DataStore (mismo tamaño, firma -> "A" * 342)
# 2) borrar el usuario persistido de Firebase Auth:
adb shell run-as com.sago.minutas rm -f shared_prefs/com.google.firebase.auth.api.Store.<id>.xml
adb shell am start -n com.sago.minutas/.MainActivity
```

## 3. Cómo reproducir

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
git diff --check
```

La URL de la API y el Web client ID se pueden sobrescribir sin editar archivos:

```powershell
.\gradlew.bat assembleDebug `
  -PapiBaseUrl="http://10.0.2.2:3000/api/v1/" `
  -PgoogleWebClientId="..."
```

- `API_BASE_URL` por defecto: `https://sago-api.onrender.com/api/v1/`.
- `GOOGLE_WEB_CLIENT_ID` se toma de `googleWebClientId` en `gradle.properties` (valor público real
  del proyecto); con la propiedad vacía, el login devuelve `CONFIG_GOOGLE`.
- `app/google-services.json` ya incluye `oauth_client` (Android tipo 1 y Web tipo 3) para los
  paquetes `com.sago.minutas` y `com.example.sgominutas` desde el 2026-12-01. Cada integrante debe
  registrar su propio SHA-1 para probar el login.

> **Actualización de integración (2026-12-01):** WP10 se mergeó en `CopiaHugo` (`6cd4e`) y se
> corrigió la configuración perdida en el merge: `googleWebClientId` volvió a `gradle.properties` y
> `google-services.json` se regeneró con el SHA-1 de debug (`371bd227…`) y el cliente Web. El SHA-1
> es de esta máquina; no sustituye la prueba en otro equipo. Ese mismo día se renombró el árbol
> Kotlin **y el `applicationId`** a `com.sago.minutas`: se registró la app Android
> `1:672807690917:android:d3ca2ef77f4cd0f38c234c` con SHA-1/SHA-256 de debug, se regeneró
> `google-services.json` (conserva el cliente `com.example.sgominutas`) y `clean assembleDebug`,
> 20 tests y `lintDebug` volvieron a pasar.

`tests.txt` se generó ejecutando esos tres comandos y `git diff --check` desde la raíz del repo y
guardando la salida real. El resumen de tests se leyó de `app/build/test-results/testDebugUnitTest`.

## 4. Decisiones de dependencias

- Hilt `2.60.1`, KSP `2.2.10-2.0.2`, Retrofit `2.12.0`, OkHttp `4.12.0`, DataStore `1.3.0`,
  Credentials `1.6.0`, lifecycle `2.10.0`, Navigation `2.7.7` y hilt-navigation-compose `1.2.0`
  por compatibilidad con compileSdk 36.1 y el Kotlin integrado de AGP 9.
- `kotlinx-serialization-json` `1.9.0` y `googleid` `1.1.0`: las versiones más nuevas están
  compiladas con metadata Kotlin 2.4 y no las lee el compilador 2.2 integrado en AGP.
- `retrofit2-kotlinx-serialization-converter` `1.0.0`; su paquete real es
  `com.jakewharton.retrofit2.converter.kotlinx.serialization`.
- `android.disallowKotlinSourceSets=false` se habilitó en `gradle.properties` porque KSP agrega
  fuentes generadas y AGP 9 usa Kotlin integrado.

Room, WorkManager, Coil y AppCompat se difieren a Fase 4 para reducir el riesgo de esta entrega.

## 5. Pendiente y no verificado

- ~~Probar el login en un dispositivo/emulador con el SHA-1 de depuración registrado en Firebase y
  el Web client ID pasado por `-PgoogleWebClientId`.~~ Verificado el 2026-12-01 en `Pixel_10`
  (API 37) con `hugoponcegonzalez50@gmail.com`: ver `login-real-google.txt`. No se capturaron tokens.
- ~~Logout explícito (limpieza de DataStore) y camino `401` en runtime.~~ Verificados el 2026-12-01
  en `Pixel_10`: ver `logout.txt` y `401.txt`.
- WP13 llegó el 2026-12-02 (`sagochapu` → `CopiaHugo`, tip `014f1`) y su tip **no compilaba**; el
  arreglo y su verificación están en `wp13-build-fix.txt`. Con ese arreglo, `app/src` ya no contiene
  `FirebaseFirestore` (se eliminó `uisago/screens/minutascreen.kt`).
- ~~Sigue sin verificarse en runtime: crear/listar minutas contra Render, historial del operador,
  bandeja y autorización del gerente, `403` del operador, y `ClienteDropdown` contra `GET /clientes`.~~
  El rol **gerente** se verificó en runtime el 2026-12-02: el alta (`POST` 201), la bandeja, la
  autorización (`PATCH` 200) y el `ClienteDropdown` contra `GET /clientes` están en
  `a2-gerente-runtime.txt`. El **rol operador** y el **`403`** se verificaron en runtime el
  2026-12-03 con `bryan171005@gmail.com`: «Mis minutas», alta (`POST` 201) e intento de
  `PATCH /estatus` → **403 `FORBIDDEN` («Rol insuficiente»)** sin cambiar el estatus, en
  `a3-operador-runtime.txt` y `a3-01…a3-04`. Siguen sin ejecutarse con la app el **`403` de usuario
  inactivo** (login de una cuenta dada de baja) y el **`413`** de una foto > 5 MB.
- `connectedDebugAndroidTest` se ejecutó por primera vez completo el 2026-12-03 en `Pixel_10` (API 37):
  **9 tests en 3 clases, 0 fallos** (ver `androidtest-9-9.txt`). La primera corrida falló por un
  `setContent` fuera del hilo principal en `MinutaFormScreenTest`; al corregirlo salieron dos bugs
  reales de WP13 (el dropdown nunca llamaba a `cargarClientes()` y le faltaba `menuAnchor()`), ya
  corregidos. La corrida de 6 tests documentada en `tests.txt` es de WP11.
- La evidencia del `401` (`401.txt`) es de la versión anterior de `RestaurarSesionUseCase`, que ahora
  devuelve `Usuario?` en vez de `Boolean`; conviene repetirla con el código actual.
- Fase 2 ya está cerrada (`v0.3.0-fase2`); solo quedan pendientes las capturas de consola de Render
  y Firebase, que no se inventaron. Ver `docs/evidencias/fase-2/README.md`.

## 6. Seguridad

- No se guardaron ID tokens, service accounts, claves ni `.env`.
- El logging HTTP de debug redacta el header `Authorization`, pero el nivel `BODY` imprime también
  el cuerpo de `POST /auth/google`, que contiene el `idToken` de Google. Cualquier evidencia runtime
  se filtra y nunca se commitea logcat crudo.
- El Web client ID de Google es un identificador público y se versiona en `gradle.properties`
  (`googleWebClientId`); se puede sobrescribir con `-PgoogleWebClientId=...`. No es un secreto.
- No se capturearon pantallas autenticadas de Firebase, Render ni Storage.
