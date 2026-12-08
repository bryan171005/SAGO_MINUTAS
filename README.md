# SAGO Minutas

Sistema para que operadores de una empresa de llantas registren **minutas de visitas a clientes**
desde el celular, y para que el gerente las valide desde un panel web.

- **App Android** (Kotlin + Jetpack Compose): registro en campo, foto, GPS, funcionamiento sin red y
  resumen con IA.
- **API REST** (Node.js + Express + Firestore): única fuente de verdad de los datos y del contrato
  Swagger.
- **Panel web** (React + Vite): bandeja del gerente, validación/rechazo, reporte PDF/CSV e
  indicadores.

## El problema

Las visitas de servicio (talachear, semaforear, recolección de desecho y de renovado) se reportaban
por WhatsApp o en papel: sin evidencia fotográfica, sin ubicación y sin una forma rápida de
autorizarlas. SAGO centraliza el registro en campo, la evidencia y la validación gerencial.

## Arquitectura

```mermaid
flowchart LR
    subgraph Campo
        A[App Android<br/>Kotlin + Compose]
    end
    subgraph Oficina
        W[Panel web<br/>React + Vite]
    end
    subgraph Nube
        API[API REST<br/>Node + Express]
        DB[(Firestore)]
        ST[(Firebase Storage)]
        Q[(RabbitMQ)]
        AI[Gemini]
    end
    A -- REST + Firebase ID token --> API
    W -- REST + Firebase ID token --> API
    API --> DB
    API --> ST
    API -- resumen IA --> AI
    API -- eventos --> Q
```

- **Autenticación**: el cliente obtiene un ID token con Google Sign-In (Firebase Auth) y lo envía en
  `Authorization: Bearer`. La API lo verifica y decide el rol (`operador` o `gerente`).
- **Firestore y Storage no se tocan desde los clientes**: las reglas están cerradas y todo pasa por
  la API (`403` para acceso directo).
- **Contrato**: `backend/openapi.yaml` es la fuente de verdad; `/docs/` y `/openapi.json` se generan
  de ahí.

## Flujo offline (Android)

```mermaid
flowchart TD
    F[Formulario] --> R{¿Hay red?}
    R -- sí --> P[POST /minutas]
    P --> OK[Minuta sincronizada]
    R -- no --> L[Room: pendienteSync = true]
    L --> U[La lista la muestra con badge]
    U --> W[WorkManager espera red]
    W --> S[Sincronizar: minuta + foto]
    S --> OK
```

Room guarda la minuta y la foto local; `WorkManager` sube lo pendiente cuando vuelve la red. El
`idLocal` hace que el `POST` sea idempotente (un reintento responde `200`, no duplica).

Para que lo anterior funcione sin red:

- **Sesión:** la sesión guardada en DataStore se restaura aunque no haya internet; solo un `401`
  del servidor cierra la sesión. El **primer** inicio de sesión sí necesita internet (Google), y
  la pantalla de login lo indica.
- **Clientes:** el catálogo de `GET /clientes` se guarda en un DataStore propio (`sago_clientes`)
  y se sirve desde ahí cuando falla la red. La app lo descarga al arrancar en cuanto hay sesión,
  así que basta con haber abierto la app una vez conectado; no hace falta abrir el formulario en
  línea antes.

## Estructura del repositorio

```
app/                      App Android (Gradle)
  src/main/java/com/sago/minutas/
    auth/                 Login Google, sesión, roles
    minutas/              data (Room + Retrofit), domain, ui
    clientes/             catálogo de clientes
    core/                 red, sesión, ubicación, DI
  src/test/               Pruebas unitarias (JVM)
  src/androidTest/        Pruebas instrumentadas (Room, sync, UI Compose, GPS)
backend/                  API REST (Node + TypeScript)
  src/                    auth, minutas, clientes, usuarios, metricas, eventos
  tests/                  Vitest con repositorios y generadores falsos
  openapi.yaml            Contrato OpenAPI 3
app/web/                  Panel web (React + Vite)
docs/                     Planes, contrato, modelo de datos y evidencias
```

## Cómo ejecutar

### Android

Requisitos: Android Studio (JDK 21 incluido), SDK con `local.properties`.

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug          # APK en app/build/outputs/apk/debug/
.\gradlew.bat testDebugUnitTest      # pruebas unitarias
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest   # requiere emulador o teléfono
```

La app apunta por defecto a `https://sago-api.onrender.com/api/v1/` (`BuildConfig.API_BASE_URL`).
Para usar un backend local: `-PapiBaseUrl=http://10.0.2.2:3000/api/v1/` (emulador). El inicio de
sesión con Google requiere que la huella SHA-1 de tu equipo esté registrada en el proyecto Firebase
`sago-minutas`; cada integrante registra la suya.

### Backend

```powershell
cd backend
npm install
npm run dev            # tsx watch en http://localhost:3000
npm run typecheck
npm run typecheck:scripts
npm run build
npm test
```

Las credenciales van **solo** por variables de entorno (cuenta de servicio de Firebase en base64).
`backend/.env.example` lista las variables no secretas; copiarlo a `.env` y completarlo. Nunca se
versiona `.env`.

### Panel web

```powershell
cd app\web
npm install
npm run dev            # http://localhost:5173
npm run lint
npm run build
```

El panel usa Firebase solo para el popup de Google; los datos los pide a la API. Configura
`VITE_FIREBASE_API_KEY` en `.env.local` (ver `.env.example`). El backend solo acepta el origen
declarado en `CORS_ORIGINS`.

### Todo junto con Docker

Requisitos: Docker Desktop con Compose v2 o superior.

```powershell
Copy-Item backend\.env.example backend\.env          # completar secretos
Copy-Item app\web\.env.example app\web\.env.local    # completar datos de Firebase
docker compose --env-file app\web\.env.local up --build
```

- API → <http://localhost:3000> (Swagger en `/docs/`).
- Panel web → <http://localhost:8080>.
- RabbitMQ → <http://localhost:15672> (usuario y clave `sago`; se cambian con `RABBITMQ_USER` y
  `RABBITMQ_PASS`).

El compose levanta los tres servicios, pero el backend sigue leyendo su configuración de
`backend/.env`. Para usar la cola local, pon `EVENTOS_MODO=rabbitmq` y
`RABBITMQ_URL=amqp://sago:sago@rabbitmq:5672`. Render no usa `docker-compose.yml`: despliega
`backend/` con su Dockerfile y `render.yaml`.

## Roles

| Rol | App Android | Panel web |
|---|---|---|
| `operador` | Crea minutas, adjunta foto y GPS, pide resumen IA | No entra |
| `gerente` | Bandeja de autorización | Valida/rechaza, usuarios, clientes, métricas, reporte PDF/CSV |

El rol lo decide la API: un perfil existente en Firestore manda; si no, un correo en `ADMIN_EMAILS`
entra como `gerente`. Cualquier otro correo recibe `403 USUARIO_NO_REGISTRADO`: no hay
auto-registro, el gerente debe dar de alta el correo antes (`POST /api/v1/usuarios`).

## Pruebas

| Suite | Comando | Estado |
|---|---|---|
| Android unitarias | `.\gradlew.bat testDebugUnitTest` | 73 pruebas, 0 fallos |
| Android instrumentadas | `.\gradlew.bat connectedDebugAndroidTest` | 9 clases (Room, sync, UI Compose, GPS) |
| Backend | `cd backend; npm test` | 152 pruebas, 0 fallos |
| Panel web | `cd app\web; npm run lint; npm run build` | lint y build en verde |

## Estado por fases

| Fase | Contenido | Estado |
|---|---|---|
| 1 | API base, Google Sign-In, Swagger, deploy | Cerrada (`v0.2.0-fase1`) |
| 2 | API de negocio, Firestore seguro, migración | Cerrada (`v0.3.0-fase2`) |
| 3 | Refactor Android a la API (Hilt, Retrofit, DataStore) | Cerrada |
| 4 | Room, offline, `idLocal`, foto local | Cerrada (`v0.4.0-fase4`) |
| 5 | Gemini, RabbitMQ, resumen IA en la app | Cerrada (`v0.5.0-fase5`) |
| 6 | Panel contra la API, GPS, idioma es/en, CI | En cierre: falta PR, protección de ramas y CORS del dominio |

## Documentación

- [`docs/API_CONTRACT.md`](docs/API_CONTRACT.md) — contrato en prosa (el YAML siempre gana).
- [`docs/MODELO_DATOS.md`](docs/MODELO_DATOS.md) — colecciones, reglas e índices.
- [`docs/PLAN_CUMPLIMIENTO_RUBRICA.md`](docs/PLAN_CUMPLIMIENTO_RUBRICA.md) — matriz de la rúbrica.
- [`docs/EVIDENCIAS.md`](docs/EVIDENCIAS.md) — índice de evidencias por fase.
- [`docs/AI_USAGE.md`](docs/AI_USAGE.md) — uso de IA en el proyecto y en el producto.
- [`AGENTS.md`](AGENTS.md) — estado verificado del repo y convenciones de trabajo.
