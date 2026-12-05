# Fase 3 — Refactor Android a Screaming Architecture + Retrofit

**Duración estimada:** 3 días (días 6–8 del cronograma) · **Equipo:** 3 personas ·
**Rama base:** `CopiaHugo` (punta `5eb1c`, tag `v0.3.0-fase2`)

**Resultado esperado:** la app deja de hablar con Firestore y pasa a consumir la API por feature.
`MainActivity` queda como host, cada pantalla tiene su ViewModel y su repositorio, y el flujo
**login → crear minuta → listar** funciona contra `https://sago-api.onrender.com` con el rol real
del usuario. La UI no importa Retrofit, Room ni Firebase.

> Fuente: `docs/PLAN_CUMPLIMIENTO_RUBRICA.md`, sección **“Fase 3 — Refactor Android a Screaming
> Architecture”** (tareas 1–10), árbol objetivo 3.2, contrato 3.3, reparto 6.4 y cronograma 7. Este
> archivo es el desglose operativo; el documento original manda si hay diferencias.

---

## 0. Dónde encaja esta fase

```text
Fase 0  ✅ Repo y backlog
Fase 1  ✅ API base + auth Google + Swagger + deploy        (tag v0.2.0-fase1)
Fase 2  ✅ API de negocio + Firestore seguro                (tag v0.3.0-fase2)
Fase 3  ⬅ Refactor Android + Retrofit + ViewModels          (esta fase)
Fase 4    Room + WorkManager + offline + foto persistida
Fase 5    Google Sign-In completo, Gemini, RabbitMQ
Fase 6    Web contra API + CI/CD + traducciones
Fase 7    Docs, demo y ensayo
```

La Fase 2 dejó las reglas de Firestore activas: **el cliente Android ya recibe `403` si intenta
leer o escribir directo**. Eso no es un bug, es el disparador de esta fase: sin refactor, la app no
puede volver a funcionar.

---

## 1. Estado real de partida

Verificado en el repo el 2026-11-30 (sin inventar capturas ni datos):

### 1.1 Archivos Android actuales

```text
app/src/main/java/com/example/sgominutas/
├── MainActivity.kt                     # host + NavHost mínimo + chequeo de FirebaseAuth
├── ui/theme/{Color,Theme,Type}.kt      # SagoTheme definido pero NO aplicado
└── uisago/screens/
    ├── loginscreen.kt                  # package com.example.sgominutas (declara otro paquete)
    └── minutascreen.kt                 # formulario con Firestore y cámara en memoria
```

### 1.2 Dependencias y configuración hoy

| Elemento | Estado actual | Consecuencia |
|---|---|---|
| `namespace` / `applicationId` | `com.example.sgominutas` | `google-services.json` está registrado con ese paquete |
| Plugins Gradle | AGP 9.1.1, Kotlin 2.2.10, Compose, `google-services` | AGP 9 trae Kotlin integrado; **no** aplicar `kotlin-android` |
| Compose BOM | `2026.02.01` | Material 3 ya disponible |
| Firebase | solo `firebase-auth-ktx` | falta Storage, Credential Manager, etc. |
| Red | **ninguna** | no hay Retrofit/OkHttp/serialización |
| Persistencia | **ninguna** | no hay Room/DataStore |
| DI | **ninguna** | no hay Hilt/KSP |
| Tests | `ExampleUnitTest` / `ExampleInstrumentedTest` (`2+2==4`) | no hay tests de ViewModel/UI |
| Permiso `INTERNET` | **ausente** en `AndroidManifest.xml` | cualquier llamada HTTP fallaría |
| `buildConfig` | deshabilitado por defecto | no hay dónde poner `API_BASE_URL` |
| Java bytecode | 11 | `java.time` en `minSdk 24` exige *desugaring* |

### 1.3 Hallazgos que condicionan el plan

1. **El login legacy está roto**: `loginscreen.kt` compara `usuarios.contrasena` en Firestore, campo
   que la migración de Fase 2 eliminó. Se reemplaza por Google + API, no se parchea.
2. **`loginscreen.kt` declara `package com.example.sgominutas`** aunque vive en `uisago/screens/`.
   Compila porque la declaración manda, pero rompe cualquier reorganización. Se corrige al mover.
3. **`minutascreen.kt` consulta Firestore y tiene clientes hardcodeados**. Debe pasar a
   `MinutaFormScreen` + `MinutaFormViewModel` + `MinutaRepository`.
4. **La cámara vive en memoria** (`TakePicturePreview`) y nunca se sube. En Fase 3 se conserva la
   captura visual, pero la subida real a `POST /minutas/{id}/foto` es de **Fase 4**.
5. **`SGOMINUTASTheme` no se aplica** en `MainActivity`; los colores están hardcodeados por pantalla.
6. **Todos los textos están en los composables** salvo `app_name`. La rúbrica los exige en
   `strings.xml` desde esta fase (riesgo “traducciones a última hora”).
7. **`GET /api/v1/minutas` no filtra por rol**: el backend devuelve lo que pidan los query params.
   La separación operador/gerente se resuelve en la app (y `PATCH /estatus` sí está restringido a
   `gerente` en el servidor).
8. **`google-services.json` no trae `oauth_client`**: el *Web client ID* para Credential Manager hay
   que copiarlo de la consola de Firebase (ver §6.3). Sin él, el login con Google no compila la
   configuración.

### 1.4 Decisión de paquete (`namespace` vs `applicationId`)

La rúbrica pide el árbol `com.sago.minutas`. Cambiar **`applicationId`** obliga a registrar una app
nueva en Firebase (nuevo `google-services.json`, SHA-1 de debug y release y cliente OAuth), y un
error ahí rompe Google Sign-In y Storage. **El 2026-12-01 se hizo ese renombre** con
`firebase-tools` (§1.5); la tabla conserva la decisión original y su resultado:

| Campo | Decisión | Resultado |
|---|---|---|
| Paquete Kotlin (`namespace` + carpetas) | **`com.sago.minutas`** | aplicado: cumple el árbol 3.2 y la corrección de `loginscreen.kt` |
| `applicationId` | **`com.sago.minutas`** desde el 2026-12-01 | nueva app Android `1:672807690917:android:d3ca2ef77f4cd0f38c234c` con SHA-1/SHA-256 de debug |
| `google-services.json` | regenerado con `apps:sdkconfig` | conserva el cliente antiguo `com.example.sgominutas` y agrega el nuevo |

> `namespace` y `applicationId` son independientes en AGP: el plugin de Google Services compara el
> **`applicationId`**. El cliente antiguo se conservó para no romper builds con el ID viejo. Al ser
> un `applicationId` nuevo, Android lo instala como otra app: no hereda la sesión de DataStore y hay
> que volver a iniciar sesión. Detalle en `AGENTS.md` y §1.5.

### 1.5 Registro del `applicationId` nuevo en Firebase (2026-12-01)

Ejecutado con `firebase-tools` 15.37.0 sobre el proyecto `sago-minutas`:

1. `firebase apps:create ANDROID "SAGO Minutas" --package-name com.sago.minutas` →
   app ID `1:672807690917:android:d3ca2ef77f4cd0f38c234c`.
2. `firebase apps:android:sha:create` con el SHA-1 de debug
   `371bd2273501894be007b9bdf9dcd0ad760f3362` y el SHA-256
   `ac25cfe03da434da385fc8e7dcf33cbd8549de66c32e9d05d7ac8e95c14c3901` de
   `~/.android/debug.keystore`.
3. `firebase apps:sdkconfig ANDROID <appId> -o google-services.json`; el archivo resultante
   conserva el cliente `com.example.sgominutas` y agrega `com.sago.minutas` con su OAuth Android
   tipo 1, más el cliente Web tipo 3 compartido.
4. `applicationId = "com.sago.minutas"` en `app/build.gradle.kts` y assert de
   `ExampleInstrumentedTest` actualizado.

Verificado con `clean assembleDebug`, `testDebugUnitTest` (20 tests) y `lintDebug`; el manifest
fusionado queda con `package="com.sago.minutas"`. **Cada integrante debe registrar su propio SHA-1**
en esa app Android para probar Google Sign-In en su máquina.

---

## 2. Alcance

### Incluido (tareas 1–10 de la rúbrica)

- [ ] Reorganizar paquetes al árbol 3.2 y corregir el `package` de la pantalla de login.
- [ ] Agregar dependencias: Hilt + KSP, Retrofit/OkHttp/kotlinx.serialization, Room + KSP,
      DataStore, WorkManager, Coil, lifecycle-viewmodel-compose, Credential Manager, Firebase
      Auth/Storage, AppCompat.
- [ ] `core/network` (`ApiClient`, `AuthInterceptor`, `ApiResult`, `safeApiCall`) y
      `core/session/SessionManager` con DataStore.
- [ ] `auth`: Credential Manager + `LoginViewModel` + estado de sesión + **logout**.
- [ ] `minutas`: DTOs, mappers, `MinutaApi`, `MinutaRepositoryImpl`, `MinutaDao`/`MinutaEntity`,
      casos de uso y `MinutaFormViewModel`/`MinutaListViewModel`.
- [ ] `MinutaFormScreen` + `components/` sin Firebase, con `loading/error/success` y validación en
      el ViewModel.
- [ ] Navegación por rol: operador → formulario/historial; gerente → bandeja de validación.
- [ ] `SagoTheme` aplicado en `MainActivity` y colores/tipografía en `core/ui`.
- [ ] Todos los textos en `res/values/strings.xml`.
- [ ] Tests unitarios de ViewModel/UseCase y un test de UI Compose del formulario.

### Fuera de alcance (explícito)

| Tema | Fase | Por qué se difiere |
|---|---|---|
| Offline real, `SyncPendientesWorker`, backoff | Fase 4 | la rúbrica lo separa; en Fase 3 solo se crea el esqueleto Room |
| Subida de foto a Storage y visualización con Coil | Fase 4 | requiere minuta creada + `multipart/form-data` |
| Google Sign-In “completo” con evidencia y release | Fase 5 | Fase 3 monta el mecanismo; Fase 5 lo demuestra y publica |
| Gemini, RabbitMQ, `/eventos` | Fase 5 | extra |
| Web, CI/CD, traducciones a otros idiomas | Fase 6 | otro cliente |
| Renombrar `applicationId` | hecho el 2026-12-01 | se registró la app `com.sago.minutas` y sus SHA-1/SHA-256 con `firebase-tools` (§1.5) |

### Dos contradicciones de la rúbrica, resueltas

1. **Room y WorkManager aparecen en las tareas 2 y 5 de Fase 3, pero el offline es Fase 4.**
   En Fase 3 se agregan las dependencias y se crean `MinutaEntity`, `MinutaDao` y `SagoDatabase`
   **compilando y con tests triviales**, sin estrategia offline. La fuente de verdad sigue siendo la
   API. En Fase 4 se implementa Room-first + sincronización.
2. **Google Sign-In aparece en Fase 3 y en Fase 5.** En Fase 3 se implementa el flujo técnico
   (Credential Manager → Firebase Auth → ID token → `POST /auth/google`) y el logout. En Fase 5 se
   completa la configuración de release (SHA-1, consent screen) y se graba la evidencia de los 15
   puntos.

---

## 3. Arquitectura objetivo

### 3.1 Árbol de paquetes

```text
app/src/main/java/com/sago/minutas/
├── SagoApplication.kt                 # @HiltAndroidApp
├── MainActivity.kt                    # solo host + SagoTheme + NavHost
├── core/
│   ├── di/                            # AppModule, NetworkModule, DatabaseModule
│   ├── network/                       # ApiClient, AuthInterceptor, ApiResult, safeApiCall
│   ├── session/                       # SessionManager (DataStore: uid, rol, nombre, email)
│   ├── ui/                            # SagoTheme, SagoButton, SagoTextField, Loading, ErrorState
│   └── util/                          # DateUtils, Validators, NetworkMonitor
├── navigation/                        # Routes.kt, SagoNavHost.kt
├── auth/
│   ├── data/                          # AuthApi, AuthRepositoryImpl, GoogleSignInDataSource, dto/
│   ├── domain/                        # Usuario, Rol, AuthRepository, LoginUseCase
│   └── ui/                            # LoginScreen, LoginViewModel, LoginUiState
├── minutas/
│   ├── data/
│   │   ├── remote/                    # MinutaApi, dto/MinutaDto, mapper
│   │   ├── local/                     # MinutaDao, MinutaEntity, SagoDatabase
│   │   └── MinutaRepositoryImpl.kt
│   ├── domain/                        # Minuta, Actividades, Estatus, MinutaRepository,
│   │                                  # CrearMinutaUseCase, GetMinutasUseCase
│   └── ui/
│       ├── form/                      # MinutaFormScreen + MinutaFormViewModel
│       ├── list/                      # MinutaListScreen + MinutaListViewModel
│       ├── detail/                    # MinutaDetailScreen + MinutaDetailViewModel
│       └── components/                # ClienteDropdown, ActividadesSelector, FotoEvidencia
├── clientes/ {data, domain, ui}
├── perfil/   {data, domain, ui}
└── admin/    {data, domain, ui}       # bandeja del gerente
```

`ui/theme/` desaparece: su contenido se mueve a `core/ui/`. El paquete `uisago/` se elimina.

### 3.2 Reglas de dependencia

```text
ui ──▶ domain ◀── data
         ▲
      use cases
```

- La **UI nunca** importa Retrofit, Room, OkHttp ni Firebase.
- `FirebaseAuth`/Credential Manager solo viven en `auth/data`.
- `FirebaseFirestore` **no aparece en ningún archivo** (lo reemplaza `MinutaApi`).
- El `Repository` del `domain` es una interfaz; `*RepositoryImpl` está en `data`.
- Los `dto` se mapean a modelos de dominio; la UI nunca ve `MinutaDto`.

### 3.3 Flujo de una pantalla

```text
Composable ──evento──▶ ViewModel ──▶ UseCase ──▶ Repository (interfaz)
     ▲                    │                          │
     └── UiState ◀────────┘                 ┌────────┴────────┐
                                     MinutaApi (Retrofit)   MinutaDao (Room, Fase 4)
```

---

## 4. Contrato de API que consume la app

Fuente de verdad: `backend/openapi.yaml` (versión `0.3.0-fase2`). Base:
`https://sago-api.onrender.com` (con `/` final para Retrofit).

### 4.1 Endpoints usados en Fase 3

| Método | Ruta | Rol | Uso en la app |
|---|---|---|---|
| `POST` | `/api/v1/auth/google` | público | body `{idToken}` → `{usuario}` |
| `GET` | `/api/v1/auth/me` | autenticado | refrescar perfil/rol al abrir |
| `GET` | `/api/v1/minutas` | autenticado | historial y bandeja (`page`, `limit`, `estatus`, `vendedor`, `fechaDesde`, `fechaHasta`, `orderBy`, `order`) |
| `POST` | `/api/v1/minutas` | operador/gerente | crear (`NuevaMinuta`) → `201 {minuta}` |
| `GET` | `/api/v1/minutas/{id}` | autenticado | detalle |
| `PATCH` | `/api/v1/minutas/{id}/estatus` | gerente | `{estatus: Autorizado\|Rechazado}` |
| `POST` | `/api/v1/minutas/{id}/foto` | operador/gerente | **Fase 4** (`multipart/form-data`, campo `foto`) |
| `GET` | `/api/v1/clientes` | autenticado | `ClienteDropdown` → `{clientes}` |

No se usan en Fase 3: `POST /clientes`, `PATCH/DELETE /clientes/{id}`, `/usuarios`,
`/metricas/resumen`.

### 4.2 Formas reales de respuesta

```jsonc
// POST /auth/google  y  GET /auth/me
{ "usuario": { "uid": "...", "nombre": "...", "email": "...", "rol": "operador|gerente",
               "activo": true, "proveedor": "google",
               "fechaAlta": "2026-12-01T00:00:00.000Z", "ultimoAcceso": "..." } }

// GET /minutas
{ "items": [ { "id": "min-001", "cliente": "Acme", "vendedor": "Juan Perez",
               "clienteId": "cli-1", "clienteNombre": "Acme",
               "vendedorId": "uid-1", "vendedorNombre": "Juan Perez",
               "fecha": "24/11/2026", "fechaISO": "2026-11-24", "hora": "09:30:00",
               "detalles": "...", "actividades": { "talachear": true,
                 "semaforear": false, "recolectarDesecho": false, "recolectarRenovado": false },
               "estatus": "Pendiente", "fotoUrl": null,
               "ubicacion": null, "createdAt": "...", "updatedAt": "..." } ],
  "meta": { "page": 1, "limit": 20, "total": 1, "totalPages": 1 } }

// POST /minutas (201)  ·  GET /minutas/{id}  ·  PATCH /estatus  ·  POST /foto
{ "minuta": { /* igual que el item de arriba */ } }

// GET /clientes
{ "clientes": [ { "id": "cli-1", "nombre": "Acme", "direccion": "...", "contacto": "...",
                  "telefono": null, "activo": true, "nombreEmpresa": "Acme",
                  "ciudad": "...", "contactoPrincipal": "...", "unidadesTotales": 10,
                  "fechaRegistro": "...", "createdAt": "...", "updatedAt": "..." } ] }
```

### 4.3 Errores

Todos los errores comparten forma:

```json
{ "error": { "code": "VALIDATION_ERROR", "message": "cliente debe ser un texto" } }
```

Códigos: `VALIDATION_ERROR` (400), `UNAUTHORIZED` (401), `FORBIDDEN` (403), `NOT_FOUND` (404),
`CONFLICT` (409), `PAYLOAD_TOO_LARGE` (413), `UNSUPPORTED_MEDIA_TYPE` (415), `INTERNAL_ERROR` (500).
`safeApiCall` los traduce a `ApiResult.Error` y la UI muestra `message`.

### 4.4 Autenticación

- `AuthInterceptor` agrega `Authorization: Bearer <Firebase ID token>`.
- El token se obtiene con `FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()`.
- Si el backend responde `401`, el `AuthRepository` limpia sesión y la navegación vuelve a login.
- **No se guarda el ID token en DataStore**: Firebase lo cachea y lo refresca; guardar el perfil
  (`uid`, `rol`, `nombre`, `email`) basta para navegar sin esperar a la red.

---

## 5. Reparto entre los 3 integrantes

La rúbrica exige **commits de los 3** y **revisión cruzada de PRs**. El equipo confirma los nombres;
la columna “rol” viene de `PLAN_CUMPLIMIENTO_RUBRICA.md` §6.4.

| WP | Contenido | Líder | Apoyo / revisión |
|---|---|---|---|
| **WP10** | Gradle, Hilt/KSP, manifest, `Application`, decisión de paquete, tema | Integrante B (Android) | A revisa Gradle/DI |
| **WP11** | `core/network`, `core/session`, `core/di` | Integrante A (backend/red) | B revisa contratos |
| **WP12** | `auth` (Credential Manager, login, logout, navegación inicial) | Integrante B | C revisa UI/strings |
| **WP13** | `minutas` + `clientes` (DTOs, repos, use cases, ViewModels, pantallas) | Integrante B + A | C revisa formulario |
| **WP14** | `core/ui`, `strings.xml`, tests de ViewModel/Compose, evidencia y DoD | Integrante C (QA) | A y B revisan |

### Orden de merge (importante)

```text
CopiaHugo
   └─ feature/android-architecture        (WP10)
        ├─ feature/android-network        (WP11)  ──▶ merge a la anterior
        ├─ feature/android-auth           (WP12)  ──▶ después de WP11
        └─ feature/android-minutas        (WP13)  ──▶ después de WP11
             └─ feature/android-qa        (WP14)  ──▶ al final, sobre todo lo anterior
```

- Sin PR no hay revisión: cada WP entra con PR a `feature/android-architecture` (o a `develop` si
  ya existe), con **1 aprobación de otro integrante**.
- Commits con Conventional Commits: `feat(android): ...`, `refactor(android): ...`,
  `test(android): ...`, `chore(android): ...`.
- El PR de WP14 solo se abre cuando WP10–WP13 están mergeados y el build está en verde.

---

## 6. Detalle por WP

### WP10 — Base de proyecto, dependencias y decisión de paquete

> **Estado real (2026-12-01): WP10 está implementado y mergeado en `CopiaHugo` (`6cd4e`).**
> Lo entregado difiere del objetivo de abajo en tres puntos deliberados:
> 1. **Árbol de paquetes y `applicationId` renombrados el 2026-12-01**: `namespace`, carpetas y
>    `applicationId` son `com.sago.minutas`. Los `package`/`import` de los 54 archivos Kotlin se
>    actualizaron, `ExampleInstrumentedTest` verifica el `applicationId` nuevo y Firebase tiene la
>    app `1:672807690917:android:d3ca2ef77f4cd0f38c234c` con SHA-1/SHA-256 de debug (§1.5).
> 2. La propiedad de Gradle para el Web client ID es **`googleWebClientId`** y su valor público
>    está en `gradle.properties`; no existe `SAGO_WEB_CLIENT_ID`.
> 3. Room, WorkManager, Coil, AppCompat y `coreLibraryDesugaring` **no** se añadieron: se difieren
>    a Fase 4 para reducir el riesgo.
>
> La evidencia y el detalle están en `docs/evidencias/fase-3/README.md`. Los pasos siguientes se
> conservan como referencia del objetivo original.

**Objetivo:** que el proyecto compile con Hilt, KSP y las librerías nuevas **sin tocar todavía la
lógica de las pantallas**.

1. Crear la rama y el árbol `com/sago/minutas` (§3.1), moviendo `MainActivity`, `ui/theme` y las
   pantallas. Corregir `loginscreen.kt` para que su `package` coincida con la ruta.
2. Fijar `namespace = "com.sago.minutas"` y `applicationId = "com.sago.minutas"` en
   `app/build.gradle.kts` (el renombre del `applicationId` se hizo el 2026-12-01, §1.5). El
   `AndroidManifest` usa `.MainActivity`, que se resuelve contra el namespace.
3. Agregar `INTERNET` al manifest y `buildFeatures { buildConfig = true }`.
4. Agregar el *core library desugaring* (necesario para `java.time` con `minSdk 24`):

```kotlin
// app/build.gradle.kts
android {
    namespace = "com.sago.minutas"
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    defaultConfig {
        applicationId = "com.sago.minutas"   // registrado en Firebase el 2026-12-01
        buildConfigField("String", "API_BASE_URL", "\"https://sago-api.onrender.com/api/v1/\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID",
            "\"${project.findProperty("googleWebClientId") ?: ""}\"")
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime.ktx)
    implementation(libs.coil.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.firebase.auth.ktx)
    implementation(libs.firebase.storage.ktx)
    implementation(libs.appcompat)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
```

5. Aplicar los plugins nuevos en `app/build.gradle.kts` (y declararlos con `apply false` en el
   `build.gradle.kts` raíz, igual que ya se hace con `google-services`):

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)   // nuevo: kotlinx.serialization
    alias(libs.plugins.ksp)                    // nuevo: Hilt y Room
    alias(libs.plugins.hilt)                   // nuevo: com.google.dagger.hilt.android
    id("com.google.gms.google-services")
}
```

6. Catálogo de versiones. Las versiones exactas se fijan en este WP con la **última estable
   compatible**; las de abajo son el mínimo conocido y hay que validarlas con `assembleDebug`:

```toml
# gradle/libs.versions.toml — extracto; verificar cada versión al instalar
[versions]
ksp = "2.2.10-<ksp>"          # debe coincidir con Kotlin 2.2.10 (github.com/google/ksp/releases)
hilt = "2.52"
hiltNavigationCompose = "1.2.0"
retrofit = "2.11.0"
okhttp = "4.12.0"
kotlinxSerialization = "1.7.3"
room = "2.7.2"               # 2.7+ es la línea con soporte de KSP para Kotlin 2.x
datastore = "1.1.1"
work = "2.9.1"
coil = "2.7.0"
navigationCompose = "2.8.5"
lifecycle = "2.8.7"
credentials = "1.3.0"
googleid = "1.1.1"
appcompat = "1.7.0"
desugarJdkLibs = "2.1.4"
coroutinesTest = "1.9.0"
turbine = "1.2.0"

[libraries]
hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-compiler = { group = "com.google.dagger", name = "hilt-android-compiler", version.ref = "hilt" }
hilt-navigation-compose = { group = "androidx.hilt", name = "hilt-navigation-compose", version.ref = "hiltNavigationCompose" }
retrofit = { group = "com.squareup.retrofit2", name = "retrofit", version.ref = "retrofit" }
retrofit-kotlinx-serialization = { group = "com.jakewharton.retrofit", name = "retrofit2-kotlinx-serialization-converter", version = "1.0.0" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
okhttp-logging = { group = "com.squareup.okhttp3", name = "logging-interceptor", version.ref = "okhttp" }
kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "kotlinxSerialization" }
kotlinx-coroutines-play-services = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-play-services", version = "1.9.0" }
room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
work-runtime-ktx = { group = "androidx.work", name = "work-runtime-ktx", version.ref = "work" }
coil-compose = { group = "io.coil-kt", name = "coil-compose", version.ref = "coil" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }
androidx-credentials = { group = "androidx.credentials", name = "credentials", version.ref = "credentials" }
androidx-credentials-play-services-auth = { group = "androidx.credentials", name = "credentials-play-services-auth", version.ref = "credentials" }
googleid = { group = "com.google.android.libraries.identity.googleid", name = "googleid", version.ref = "googleid" }
appcompat = { group = "androidx.appcompat", name = "appcompat", version.ref = "appcompat" }
desugar-jdk-libs = { group = "com.android.tools", name = "desugar_jdk_libs", version.ref = "desugarJdkLibs" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutinesTest" }
turbine = { group = "app.cash.turbine", name = "turbine", version.ref = "turbine" }

[plugins]
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
```

7. `SagoApplication` + `@HiltAndroidApp`, registrada en `AndroidManifest.xml` con
   `android:name=".SagoApplication"`.
8. Aplicar `SagoTheme` en `MainActivity` (aún sin cambiar navegación) y mover
   `Color.kt`/`Theme.kt`/`Type.kt` a `core/ui/`.

**Verificación WP10**

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

Debe compilar y abrir la app con el tema aplicado. Si Hilt o Room piden Java 17, subir
`sourceCompatibility`/`targetCompatibility` a 17 (el JBR que usa Gradle ya es una JDK moderna) y
anotarlo en el PR.

---

### WP11 — `core/network`, `core/session` y DI

**Objetivo:** una sola forma de llamar a la API y una sola forma de leer la sesión.

**`ApiResult` + `safeApiCall`** (`core/network/ApiResult.kt`):

```kotlin
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(val code: String, val message: String, val httpCode: Int? = null) :
        ApiResult<Nothing>
}

@Serializable
data class ApiErrorEnvelope(val error: ApiErrorDto)

@Serializable
data class ApiErrorDto(val code: String, val message: String)

suspend fun <T> safeApiCall(json: Json, block: suspend () -> T): ApiResult<T> = try {
    ApiResult.Success(block())
} catch (e: HttpException) {
    val body = e.response()?.errorBody()?.string()
    val parsed = body?.let { runCatching { json.decodeFromString<ApiErrorEnvelope>(it) }.getOrNull() }
    ApiResult.Error(
        code = parsed?.error?.code ?: "HTTP_${e.code()}",
        message = parsed?.error?.message ?: "Error ${e.code()}",
        httpCode = e.code()
    )
} catch (e: IOException) {
    ApiResult.Error("SIN_RED", "Sin conexión a internet")
} catch (e: Exception) {
    ApiResult.Error("DESCONOCIDO", e.message ?: "Error inesperado")
}
```

**`AuthInterceptor`** (`core/network/AuthInterceptor.kt`):

```kotlin
class AuthInterceptor @Inject constructor(
    private val auth: FirebaseAuth
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = runBlocking {
            auth.currentUser?.getIdToken(false)?.await()?.token
        }
        val request = chain.request().newBuilder()
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .build()
        return chain.proceed(request)
    }
}
```

> `runBlocking` es aceptable aquí porque OkHttp ya ejecuta el interceptor en un hilo de red; la
> alternativa (interceptor asíncrono) complica el árbol. Se documenta en el PR.

**`NetworkModule`** (`core/di/NetworkModule.kt`):

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides @Singleton
    fun provideJson(): Json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Provides @Singleton
    fun provideOkHttp(interceptor: AuthInterceptor): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) BODY else NONE
            })
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

    @Provides @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)   // termina en "/"
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
}
```

**`SessionManager`** (`core/session/SessionManager.kt`) con `DataStore<Preferences>`:

```kotlin
data class Sesion(val uid: String, val nombre: String, val email: String, val rol: Rol)

class SessionManager @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    val sesion: Flow<Sesion?> = dataStore.data.map { p ->
        val uid = p[UID] ?: return@map null
        Sesion(
            uid = uid,
            nombre = p[NOMBRE].orEmpty(),
            email = p[EMAIL].orEmpty(),
            rol = Rol.valueOf(p[ROL] ?: Rol.OPERADOR.name)
        )
    }

    suspend fun guardar(usuario: Usuario) {
        dataStore.edit {
            it[UID] = usuario.uid
            it[NOMBRE] = usuario.nombre
            it[EMAIL] = usuario.email
            it[ROL] = usuario.rol.name
        }
    }

    suspend fun limpiar() { dataStore.edit { it.clear() } }
}
```

**`AppModule`** (`core/di/AppModule.kt`) provee lo que Hilt no puede construir solo:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    private val Context.dataStore by preferencesDataStore("sago_session")

    @Provides @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.dataStore

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SagoDatabase =
        Room.databaseBuilder(context, SagoDatabase::class.java, "sago.db").build()

    @Provides
    fun provideMinutaDao(db: SagoDatabase): MinutaDao = db.minutaDao()
}
```

> `FirebaseFirestore` no se provee: la app ya no lo usa. `SagoDatabase` y `MinutaDao` existen desde
> WP10 para que el grafo de Hilt compile; su uso real llega en Fase 4.

**Verificación WP11:** un test unitario de `safeApiCall` (con `MockWebServer` o un `HttpException`
fabricado) y otro de `SessionManager` con un `DataStore` temporal. Sin red real.

**Estado de entrega (2026-12-01):** implementado y verificado. **WP11 cerrado** el 2026-12-01:
código y tests en `ee732`, evidencia del login real en `2e0ee`, ambos en `origin/CopiaHugo`.

- `core/network/HttpClientFactory` centraliza OkHttp: `HttpLoggingInterceptor` con `BODY` solo en
  debug (y `redactHeader("Authorization")`), y timeouts de 30 s en connect, read y write.
- `DataStoreSessionManager` recibe `DataStore<Preferences>` inyectado por Hilt
  (`core/session/SessionDataStore.kt` + `AppModule.provideSessionDataStore`).
- El test de sesión se dividió por una limitación de plataforma: DataStore 1.3 usa
  `File.renameTo` en Android (`FileMoves.android.kt:33`) y en JVM/Windows no puede reemplazar un
  archivo existente. Por eso `DataStoreSessionManagerTest` (JVM, `DataStore` en memoria) cubre las
  claves, el rol y la limpieza, y `DataStoreSessionManagerInstrumentedTest` (emulador, archivo real)
  cubre la persistencia real.
- Resultado: 28 tests JVM (antes 20) y 6 tests instrumentados, 0 fallos; `lintDebug` y
  `assembleDebug` en verde.
- `BODY` también registra el cuerpo de `POST /auth/google`, que contiene el `idToken` de Google: la
  evidencia runtime se filtra y **no** se commitea logcat crudo.

---

### WP12 — `auth`: Credential Manager, login y logout

**Objetivo:** obtener un ID token de Google, canjearlo en `POST /auth/google` y navegar según el rol.

**Prerrequisitos operativos (no inventar):**

1. En Firebase Console → Authentication → Sign-in method, el proveedor **Google** debe estar
   habilitado.
2. Copiar el **Web client ID** de Firebase Console → Authentication → Google → *Web SDK
   configuration* (o de Google Cloud Console → Credentials) a `gradle.properties` como
   `googleWebClientId=...` (ya está el valor real del proyecto; es un identificador público). Se
   puede sobrescribir con `-PgoogleWebClientId=...`.
3. Registrar el **SHA-1 de debug** (`keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore`)
   en la app Android de Firebase. Sin SHA-1, Credential Manager devuelve error de configuración.

**`GoogleSignInDataSource`** (`auth/data/`):

```kotlin
class GoogleSignInDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun obtenerIdToken(): String? {
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(context).getCredential(context, request)
        val google = credential.credential as? GoogleIdTokenCredential ?: return null
        return google.idToken
            ?: GoogleIdTokenCredential.createFrom(google.data).idToken
    }
}
```

**`AuthApi`** (`auth/data/remote/`):

```kotlin
interface AuthApi {
    @POST("api/v1/auth/google")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @GET("api/v1/auth/me")
    suspend fun me(): UsuarioEnvelope
}

@Serializable data class LoginRequest(@SerialName("idToken") val idToken: String)
@Serializable data class LoginResponse(val usuario: UsuarioDto)
@Serializable data class UsuarioEnvelope(val usuario: UsuarioDto)
```

**`LoginViewModel`** (`auth/ui/`):

```kotlin
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun loginConGoogle() = viewModelScope.launch {
        _state.update { it.copy(cargando = true, error = null) }
        when (val r = loginUseCase()) {
            is ApiResult.Success -> {
                sessionManager.guardar(r.data)
                _state.update { it.copy(cargando = false, sesion = r.data) }
            }
            is ApiResult.Error ->
                _state.update { it.copy(cargando = false, error = r.message) }
        }
    }
}
```

**Logout:** `FirebaseAuth.signOut()` + `sessionManager.limpiar()` + navegar a `login`. Se expone
desde `perfil`/menú y desde la pantalla de inicio.

**Verificación WP12:** en un dispositivo/emulador con Play Services, login real contra Render;
`/auth/me` debe devolver el mismo `rol` que Firestore (`operador` o `gerente`). Captura de pantalla
para `docs/evidencias/fase-3/`.

**Estado de entrega (2026-12-01):** el código de WP12 está completo y verificado en runtime en el
emulador `Pixel_10` (API 37):

| Elemento | Estado | Evidencia |
|---|---|---|
| Login real con Google (`POST /auth/google` `200`, `rol: gerente`) | ✅ | `evidencias/fase-3/login-real-google.txt` |
| Sesión restaurada tras cerrar y reabrir (`GET /auth/me` `200`) | ✅ | `evidencias/fase-3/sesion-restaurada.png` |
| Logout explícito (DataStore 1328 → 0 B, vuelta a login, no auto-entra) | ✅ | `evidencias/fase-3/logout.txt` |
| `401` del backend (sesión borrada, vuelta a login sin crash) | ✅ | `evidencias/fase-3/401.txt` + `401-pantalla.png` |
| Navegación por rol tras el login | ⏳ pasa a WP13 | `navigation/SagoNavHost.kt` manda a todos a `Route.MINUTA` |

El objetivo "navegar según el rol" no se implementa aquí: llega con las pantallas de WP13
(historial del operador y bandeja `Pendiente` del gerente), que son las primeras que necesitan el
rol de la sesión.

---

### WP13 — `minutas` + `clientes`

**Objetivo:** formulario, historial, detalle y bandeja del gerente contra la API, sin Firestore.

**DTOs** (`minutas/data/remote/dto/`), alineados con `openapi.yaml`:

```kotlin
@Serializable
data class MinutaDto(
    val id: String,
    val cliente: String,
    val vendedor: String,
    val clienteId: String? = null,
    val clienteNombre: String? = null,
    val vendedorId: String? = null,
    val vendedorNombre: String? = null,
    val fecha: String,          // dd/MM/yyyy
    val fechaISO: String,       // yyyy-MM-dd
    val hora: String,           // HH:mm:ss
    val detalles: String = "",
    val actividades: ActividadesDto = ActividadesDto(),
    val estatus: String,        // Pendiente | Autorizado | Rechazado
    val fotoUrl: String? = null,
    val ubicacion: UbicacionDto? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class ActividadesDto(
    val talachear: Boolean = false,
    val semaforear: Boolean = false,
    val recolectarDesecho: Boolean = false,
    val recolectarRenovado: Boolean = false
)

@Serializable data class ListaMinutasDto(val items: List<MinutaDto>, val meta: MetaDto)
@Serializable data class MetaDto(val page: Int, val limit: Int, val total: Int, val totalPages: Int)
@Serializable data class MinutaEnvelope(val minuta: MinutaDto)
```

**`MinutaApi`** (`minutas/data/remote/`):

```kotlin
interface MinutaApi {
    @GET("api/v1/minutas")
    suspend fun listar(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("estatus") estatus: String? = null,
        @Query("vendedor") vendedor: String? = null,
        @Query("fechaDesde") fechaDesde: String? = null,
        @Query("fechaHasta") fechaHasta: String? = null,
        @Query("orderBy") orderBy: String = "fecha",
        @Query("order") order: String = "desc"
    ): ListaMinutasDto

    @GET("api/v1/minutas/{id}")
    suspend fun detalle(@Path("id") id: String): MinutaEnvelope

    @POST("api/v1/minutas")
    suspend fun crear(@Body body: NuevaMinutaDto): MinutaEnvelope

    @PATCH("api/v1/minutas/{id}/estatus")
    suspend fun cambiarEstatus(
        @Path("id") id: String,
        @Body body: CambioEstatusDto
    ): MinutaEnvelope
}
```

`NuevaMinutaDto` exige `cliente`, `vendedor`, `fecha`, `hora` y acepta `clienteId`,
`vendedorId`, `detalles`, `actividades`, `latitud`, `longitud` y `ubicacionTexto`. `fecha` se envía
en `yyyy-MM-dd` (la API acepta ambos formatos).

**Mapper** (`minutas/data/remote/MinutaMapper.kt`): `MinutaDto → Minuta` (dominio) parseando
`fechaISO` con `LocalDate.parse` y `hora` con `LocalTime.parse`; `Minuta → MinutaEntity` para Room.
El sentido API se arma desde el formulario, no desde el dominio ya mapeado.

**`MinutaRepository`** (dominio) + **`MinutaRepositoryImpl`** (data): envuelven `safeApiCall` y
devuelven `ApiResult`. En Fase 3 **la API es la fuente de verdad**; Room solo se escribe como caché
mínima (se activa de verdad en Fase 4).

**Casos de uso:** `CrearMinutaUseCase`, `GetMinutasUseCase`, `GetMinutaUseCase`,
`CambiarEstatusUseCase`, `GetClientesUseCase`, `LoginUseCase`.

**ViewModels y pantallas:**

| Pantalla | ViewModel | Estado |
|---|---|---|
| `MinutaFormScreen` | `MinutaFormViewModel` | `cargando`, `guardando`, `error`, `exito`; validación de cliente, fecha, hora y actividades |
| `MinutaListScreen` | `MinutaListViewModel` | `cargando`, `minutas`, `error`, `pagina`, `hayMas` |
| `MinutaDetailScreen` | `MinutaDetailViewModel` | `minuta`, `error`, `fotoError`; muestra la foto y permite subir una nueva (Autorizar/Rechazar viven en la bandeja del gerente) |
| `ClienteDropdown` | — | consume `GetClientesUseCase`; reemplaza la lista hardcodeada |

**Reglas de rol en la app:**

- `operador`: historial filtrado con `vendedor=<su nombre>`; puede crear.
- `gerente`: bandeja con `estatus=Pendiente`; puede crear y cambiar estatus.
- La UI **oculta** “Autorizar/Rechazar” al operador, pero el servidor igual devuelve `403` si se
  intenta: no se confía solo en la UI.

**Verificación WP13:** `grep` sin Firestore (§8), build y prueba manual de crear/listar contra
Render con los dos roles.

**Estado real (2026-12-02).** WP13 llegó de otro integrante como fast-forward a `CopiaHugo`
(`sagochapu`, tip `014f1`) y **no compilaba**. Se corrigió aquí:

- `MinutaDetailScreen.kt`: faltaban los imports `LaunchedEffect` y `height`; el último commit los
  había borrado dejando las llamadas. El selector de foto pasó de `registerForActivityResult` con
  `LocalActivity` a `rememberLauncherForActivityResult`, que es lo idiomático y no necesita el
  `Activity` a mano.
- `SagoNavHost.kt`: el import era `androidx.activity.LocalActivity`; se eliminó al no ser necesario.
- `MinutaDetailViewModel.kt`: `RequestBody.create(bytes, MediaType.parse(...))` (orden inválido en
  OkHttp 4) → `bytes.toRequestBody("image/*".toMediaType())`. El error de subida ahora se guarda en
  `fotoError` y se muestra con `error_al_subir_foto`, separado del error de carga.
- `MinutaFormScreenTest.kt`: el fake del repositorio no implementaba `subirFoto(id, foto)` (el
  cambio de `014f1`), así que `assembleDebugAndroidTest` fallaba; además el assert de
  `VALIDATION_ERROR` era exacto y no podía pasar. Ambos corregidos.
- `MinutaApi`/textos: `mensajeError()` (`core/ui`) traduce `error_network`, `error_unknown`,
  `error_foto`, `401` y `403`; las claves desconocidas (p. ej. `VALIDATION_ERROR`) se muestran tal
  cual para no ocultar la causa.
- `uisago/screens/minutascreen.kt` (Firestore directo) **eliminado**; su único uso restante era la
  pantalla de carga, sustituida por `navigation/PantallaCargando.kt`.

Verificado en esta máquina el 2026-12-02: `assembleDebug` ✅, `assembleDebugAndroidTest` ✅,
`testDebugUnitTest` (28 tests, 0 fallos) ✅ y `lintDebug` (0 errores, 34 warnings) ✅. Detalle en
`evidencias/fase-3/wp13-build-fix.txt`. Los cuatro
puntos del Checkpoint 3 se cerraron después con las verificaciones de runtime A2 (gerente,
2026-12-02) y A3 (operador + `403`, 2026-12-03); ver «Checkpoint 3» más abajo.

---

### WP14 — `core/ui`, strings, tests y DoD

**Objetivo:** cerrar la fase con calidad verificable.

1. **`core/ui`:** mover `SagoTheme`, colores y tipografía; crear `SagoButton`, `SagoTextField`,
   `Loading`, `ErrorState` y reutilizarlos. Eliminar `Color.kt`/`Theme.kt`/`Type.kt` de `ui/theme`.
2. **`strings.xml`:** mover **todos** los textos visibles. Verificación:

```powershell
# No debe quedar texto literal en los composables (salvo logs/etiquetas técnicas)
Get-ChildItem app\src\main\java\com\sago\minutas -Recurse -Filter *.kt |
  Select-String -Pattern 'Text\("'
```

   Los textos que se muestran al usuario se referencian con `stringResource(R.string....)`.
3. **Tests unitarios** (`app/src/test/`):
   - `safeApiCallTest`: `HttpException` con `ApiErrorEnvelope` → `ApiResult.Error` con código.
   - `SessionManagerTest`: guardar y limpiar sesión con un `DataStore` temporal.
     *(Ya entregado en WP11 como `DataStoreSessionManagerTest` + `DataStoreSessionManagerInstrumentedTest`.)*
   - `MinutaFormViewModelTest`: validación vacía, fecha inválida y `guardando` con repositorio fake.
   - `MinutaListViewModelTest`: `Success` pinta items y `Error` pinta mensaje (usar `turbine`).
4. **Test de UI Compose** (`app/src/androidTest/`): `MinutaFormScreen` muestra error al guardar sin
   cliente y habilita el envío al completar los campos; usa `createComposeRule()`.
5. **Evidencia** en `docs/evidencias/fase-3/`:
   - `README.md` con índice (qué demuestra cada archivo).
   - `build-assemble-debug.txt`, `testDebugUnitTest.txt`, `lintDebug.txt`.
   - `grep-firestore.txt` (salida vacía de `FirebaseFirestore`).
   - capturas del flujo login → crear → listar con operador y bandeja con gerente.
   - **No inventar capturas**: si falta un emulador o Play Services, se anota como pendiente.

---

## 7. Navegación y roles

**`Routes.kt`:**

```kotlin
object Routes {
    const val LOGIN = "login"
    const val MINUTA_FORM = "minutas/form"
    const val MINUTA_LIST = "minutas/list"
    const val MINUTA_DETAIL = "minutas/detail/{id}"
    const val BANDEJA = "minutas/pendientes"
    const val PERFIL = "perfil"
    fun detalle(id: String) = "minutas/detail/$id"
}
```

**`SagoNavHost`:** observa `SessionManager.sesion`; mientras es `null` muestra `login`; con sesión,
`startDestination` depende del rol:

```kotlin
val sesion by sessionManager.sesion.collectAsStateWithLifecycle(null)

NavHost(navController, startDestination = if (sesion == null) Routes.LOGIN else Routes.MINUTA_LIST) {
    composable(Routes.LOGIN) { LoginScreen(onLogin = { rol ->
        navController.navigate(if (rol == Rol.GERENTE) Routes.BANDEJA else Routes.MINUTA_LIST)
    }) }
    // ...
}
```

Al hacer logout se navega a `LOGIN` con `popUpTo(0) { inclusive = true }` para no dejar pantallas
en el back stack.

---

## 8. Checkpoints y verificación global

### Checkpoint 1 — fin de WP10

- [x] `assembleDebug` en verde con Hilt/KSP y el árbol `com.sago.minutas` (2026-12-01;
      `namespace` y `applicationId` ya coinciden en `com.sago.minutas`).
- [x] La app abre con `SagoTheme`; `loginscreen.kt` fue eliminado y sustituido por `auth/ui/`.
- [x] `AndroidManifest` tiene `INTERNET`; `BuildConfig.API_BASE_URL` existe.
- [x] `BuildConfig.GOOGLE_WEB_CLIENT_ID` se llena desde `googleWebClientId` en `gradle.properties`.

### Checkpoint 2 — fin de WP11 + WP12

- [x] Login real con Google contra Render (`200` y `rol` correcto). Verificado el 2026-12-01 con
      `hugoponcegonzalez50@gmail.com`: `POST /auth/google` → `200` y `rol: "gerente"`; evidencia en
      `evidencias/fase-3/login-real-google.txt`.
- [x] `Authorization` presente en las llamadas (verificar con `HttpLoggingInterceptor` en debug).
      Verificado en runtime: `GET /auth/me` → `200` con `Authorization: ██` (redactado) tras
      reiniciar el proceso. Evidencia en `evidencias/fase-3/login-real-google.txt`.
- [x] Logout limpia DataStore y vuelve a login.
      Verificado en runtime el 2026-12-01: al pulsar "Cerrar sesión" el archivo de DataStore pasa de
      1328 a 0 bytes, la UI vuelve a `Iniciar sesión` y, tras `force-stop` + reabrir, la app **no**
      auto-entra (no hay llamada a `GET /auth/me`). Firebase Auth y Credential Manager quedan
      limpiados. Sin crash. Evidencia en `evidencias/fase-3/logout.txt` (la captura de pantalla se
      descartó por salir corrupta y no se commitea).
- [x] Un `401` del backend devuelve a login sin crash.
      Verificado en runtime el 2026-12-01: con la firma del ID token invalidada y el usuario de
      Firebase Auth borrado (para que `refresh()` devuelva `null`), `GET /auth/me` → `401`, la app
      borra DataStore (1328 → 0 bytes) y vuelve a login en una sola petición, sin reintentos ni
      crash. Arranque posterior limpio. Evidencia en `evidencias/fase-3/401.txt` +
      `401-pantalla.png`.

### Checkpoint 3 — fin de WP13

- [x] Crear minuta desde la app y verla en `GET /minutas` (misma `id`). Verificado el 2026-12-02 en
  A2: `POST /minutas` → `201` con `id 8wocAFbxNZbgfgwhen4j`; aparece en la bandeja y su
  `GET /minutas/8wocAFbxNZbgfgwhen4j` → `200` devuelve los mismos datos.
- [x] El operador ve su historial; el gerente ve la bandeja `Pendiente`. Verificado en runtime:
  **gerente** el 2026-12-02 (bandeja con `estatus=Pendiente` y datos reales, A2) y **operador** el
  2026-12-03 («Mis minutas» filtrado por `vendedor=bryan171005`, A3).
- [x] El gerente autoriza y el estatus cambia en la API; el operador recibe `403` si lo intenta.
  Verificado en runtime el 2026-12-02/03: `PATCH /minutas/{id}/estatus` → `200` como gerente (un solo
  envío con doble toque y `409` localizado al forzar el conflicto, A2) y **403 `FORBIDDEN`
  («Rol insuficiente»)** como operador sin cambiar el estatus (A3).
- [x] `ClienteDropdown` sale de `GET /clientes`, no de una lista hardcodeada. Verificado en runtime
  el 2026-12-02: al abrir el campo aparecen los clientes reales (`Fersa`, `Setramex Transportes`).

**Estado 2026-12-02 (superado):** el código de los cuatro puntos existe y compila, y `ClienteDropdown` consume
`ClienteListViewModel` → `GetClientesUseCase` (sin listas hardcodeadas), pero **ninguno se había
verificado en runtime** contra Render con los dos roles: el emulador se apagó y esa sesión solo
cubrió compilación, tests JVM y lint. A2 (gerente, 2026-12-02) y A3 (operador, 2026-12-03) cerraron
los cuatro puntos después; ver «Checkpoint 3».

**Estado 2026-12-03 (A1 de Fase 4):** `connectedDebugAndroidTest` ya se ejecutó completo en
`Pixel_10` (API 37): **9 tests en 3 clases, 0 fallos** (`evidencias/fase-3/androidtest-9-9.txt`). Al
correrlo salieron y se corrigieron dos bugs reales de WP13 que impedían crear minutas: el dropdown
no llamaba a `cargarClientes()` (siempre vacío y botón "Crear minuta" deshabilitado) y le faltaba
`Modifier.menuAnchor()` (el menú no se abría al tocar el campo).

**Estado 2026-12-02 (A2 de Fase 4):** verificación manual del rol **gerente** contra Render, en
`Pixel_10` (API 37) y con `hugoponcegonzalez50@gmail.com`. Se probaron login/sesión, bandeja,
detalle y «Volver», alta de minuta (`POST` 201), foto y autorización. La foto destapó un tercer bug
real de WP13: Android enviaba el MIME comodín y el backend respondía `415`; se corrigió en
`MinutaDetailViewModel` (MIME exacto o detectado por firma) y el reintento dio `200` con URL pública
`200`. La autorización dio `PATCH` `200` con un solo envío en doble toque, y un `409` forzado mostró
«No se pudo cambiar el estatus (El registro ya cambió de estado en el servidor)». Detalle y capturas
en `evidencias/fase-3/a2-gerente-runtime.txt` y `a2-01…a2-12`. Queda para A3 el rol operador y el
`403`.

**Estado 2026-12-03 (A3 de Fase 4):** verificación manual del rol **operador** con
`bryan171005@gmail.com` contra Render, en `Pixel_10` (API 37). «Mis minutas» filtra por
`vendedor=bryan171005`; el alta dio `POST /minutas` → `201` (`id 7lpekfnGmeWUjXSE51Zs`), la minuta
aparece en el histórico (`GET` 200) y su `GET /minutas/{id}` → `200`. El `PATCH /estatus` hecho como
operador (token de la sesión usado solo para una petición externa, nunca impreso) respondió
**403 `FORBIDDEN` («Rol insuficiente»)** y el `GET` posterior confirmó que el estatus seguía
`Pendiente`. Se documentó además que el histórico no muestra las 9 minutas legacy porque están a
nombre de «Bryan hernandez» y el perfil es `bryan171005` (desajuste de datos, no pérdida). Detalle y
capturas en `evidencias/fase-3/a3-operador-runtime.txt` y `a3-01…a3-04`.

### Checkpoint 4 — fin de WP14 (DoD)

Ver §9.

### Comandos de verificación (raíz del repo)

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"

# 1. Compilar
.\gradlew.bat assembleDebug

# 2. Tests unitarios
.\gradlew.bat testDebugUnitTest

# 3. Lint
.\gradlew.bat lintDebug

# 4. Test de UI (requiere emulador o dispositivo)
.\gradlew.bat connectedDebugAndroidTest

# 5. Regla de la rúbrica: Firestore fuera de la app
Get-ChildItem app\src\main -Recurse -Filter *.kt |
  Select-String -Pattern 'FirebaseFirestore'
#    -> sin resultados

# 6. La UI no importa Retrofit/Room/Firebase
Get-ChildItem app\src\main\java\com\sago\minutas -Recurse -Filter *.kt |
  Where-Object { $_.FullName -match '\\ui\\' } |
  Select-String -Pattern 'retrofit2|okhttp3|androidx\.room|com\.google\.firebase'
#    -> sin resultados
```

### Smoke test del contrato (sin la app)

```powershell
# Health
curl.exe -s -o NUL -w "health=%{http_code}`n" https://sago-api.onrender.com/health

# Sin token debe ser 401
curl.exe -s -o NUL -w "minutas_sin_token=%{http_code}`n" https://sago-api.onrender.com/api/v1/minutas
```

El login real se prueba desde la app (o con un ID token de Firebase, como en la corrida newman de
Fase 2); no se guardan tokens en el repo.

---

## 9. Definition of Done (Fase 3)

- [ ] Árbol de paquetes `com.sago.minutas` con `core/`, `navigation/` y features
      `auth/`, `minutas/`, `clientes/`, `perfil/`.
- [ ] `MainActivity` solo es host + tema + `NavHost`.
- [ ] Hilt + KSP, Retrofit/OkHttp/serialización, Room, DataStore, WorkManager, Coil, Credential
      Manager, Firebase Auth/Storage y AppCompat en el catálogo y compilando.
- [ ] `core/network` y `core/session` con tests unitarios.
- [ ] Login con Google + logout funcionando contra la API.
- [ ] Formulario, historial, detalle y bandeja del gerente contra la API.
- [ ] Navegación por rol operador/gerente.
- [ ] `SagoTheme` aplicado; colores/tipografía en `core/ui`.
- [ ] Todos los textos en `strings.xml`.
- [ ] Tests: ViewModel/UseCase + 1 test de UI Compose del formulario.
- [ ] **`grep -r "FirebaseFirestore" app/src/main` no devuelve nada.**
- [ ] La UI no importa Retrofit, Room ni Firebase.
- [ ] `assembleDebug`, `testDebugUnitTest` y `lintDebug` en verde.
- [ ] Flujo **login → crear → listar** verificado contra `https://sago-api.onrender.com`.
- [ ] Los 3 integrantes con commits y al menos un PR revisado por otro.
- [ ] Evidencia en `docs/evidencias/fase-3/` sin capturas inventadas.
- [ ] `AGENTS.md` actualizado (estado de Fase 3, paquete y pendientes de Fase 4).

---

## 10. Riesgos y mitigación

| Riesgo | Prob. | Impacto | Mitigación |
|---|---|---|---|
| Hilt/KSP no compatible con AGP 9.1.1 / Kotlin 2.2.10 | Media | Alto | fijar KSP con la misma base que Kotlin; probar `assembleDebug` en WP10 antes de escribir features |
| `java.time` con `minSdk 24` | Alta | Medio | activar `coreLibraryDesugaring` desde WP10 |
| `applicationId` vs `namespace` | Media | Alto | mantener ambos iguales; el renombre ya se hizo con app registrada en Firebase y `google-services.json` regenerado (§1.5) |
| Credential Manager sin Web client ID o SHA-1 | Alta | Alto | prerrequisitos de WP12; bloquear el WP hasta tenerlos |
| Token expirado / `401` | Media | Medio | `getIdToken(false)` refresca; `AuthRepository` limpia sesión ante `401` |
| Cleartext contra API local (`http://10.0.2.2:3000`) | Media | Bajo | `networkSecurityConfig` solo en debug; producción siempre HTTPS |
| Cambios de rol a mitad de sesión | Baja | Medio | refrescar `/auth/me` al abrir y al volver de background |
| Room se adelanta a Fase 4 | Media | Medio | en Fase 3 solo entity/dao/database compilando; sin `SyncWorker` ni conflictos |
| Textos hardcodeados | Alta | Bajo | WP14 con `grep` de `Text("` como puerta de merge |
| Emulador sin Play Services | Media | Medio | usar dispositivo físico para el login; documentar si no hay |
| `menuAnchor()`/`Divider` deprecados | Baja | Bajo | migrar a `MenuAnchorType` y `HorizontalDivider` si se tocan esas pantallas |

---

## 11. Primeros comandos para arrancar

```powershell
# Desde la raíz del repo, sobre la punta de Fase 2
git checkout CopiaHugo
git pull --ff-only origin CopiaHugo
git checkout -b feature/android-architecture

$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"

# Línea base: debe compilar antes de tocar nada
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest

# Al terminar WP10
git add app gradle
git commit -m "chore(android): prepara Hilt, KSP y arbol de paquetes (WP10)"
git push -u origin feature/android-architecture
```

Ramas de apoyo (crear después de mergear WP10):

```powershell
git checkout feature/android-architecture
git checkout -b feature/android-network     # WP11
git checkout -b feature/android-auth        # WP12, después de WP11
git checkout -b feature/android-minutas     # WP13, después de WP11
git checkout -b feature/android-qa          # WP14, al final
```

---

## 12. Qué NO se hace en esta fase

- No se implementa offline real ni `SyncPendientesWorker` (Fase 4).
- No se sube la foto a Storage ni se muestra con Coil (Fase 4); la captura visual se conserva.
- No se implementa Gemini ni RabbitMQ (Fase 5).
- No se toca el panel web (Fase 6).
- El `applicationId` ya se renombró a `com.sago.minutas` (2026-12-01, §1.5); no se vuelve a tocar en esta fase.
- No se agregan endpoints al backend: el contrato de Fase 2 es suficiente.
- No se inventan capturas ni salidas de consola: lo que no se pueda verificar se marca pendiente.
