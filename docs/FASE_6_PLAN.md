# FASE 6 — Panel web contra la API, CI/CD y traducciones

**Objetivo de la fase:** cerrar el criterio **Panel web gerencial** y ganar el extra **GitHub Actions
+ español/inglés (+3)** de la rúbrica (`docs/PLAN_CUMPLIMIENTO_RUBRICA.md` §Fase 6 y checklist §9).
En concreto: el dashboard React deja de leer Firestore directo y pasa a usar la **API REST** con
Google Sign-In real, se crean **tres workflows de GitHub Actions** verdes (`android-ci`,
`backend-ci`, `web-ci`) y la app Android se traduce a **español/inglés con selector**.

> El extra de la rúbrica exige **las dos cosas a la vez**: tres workflows verdes **y** app en
> español/inglés con selector. Si falta una, el extra no cuenta. Por eso WP29 y WP30 son
> interdependientes para el cierre, no alternativos.

**Duración de la rúbrica:** 2 días · **Estimación real de este plan:** 2.5–3 días.

**Estado al escribir este plan (2026-12-04):** Fase 5 **cerrada y verificada en vivo** (tag
`v0.5.0-fase5` sobre `a708b`; Render `0.5.0-fase5`, newman 29/29). Rama de trabajo `CopiaHugo` en
`507cf`; el único cambio local es `.idea/misc.xml`, que **nunca** se commitea. Este plan no reabre
nada de Fases 1–5.

---

> **Estado (2026-12-05):** en eature/fase6-panel-gps, commit 32bc6, subido a origin. Hecho y verificado: panel web contra la API, GPS, idioma es/en y CI escrito. Pendiente: ejecutar CI en GitHub, PR y protección de ramas (WP31), dominio del panel y CORS, verificar minuta aprobada en la app, rotar la API key web. Detalle en docs/PLAN_CUMPLIMIENTO_RUBRICA.md §13.

## 0. Estado real de partida (verificado hoy, no supuesto)

### 0.1 Panel web (`app/web/`, Vite independiente)

| Aspecto | Lo que hay hoy | Referencia |
|---|---|---|
| Stack | Vite 8 + React 19.2 + Tailwind 4 + oxlint; JavaScript, sin TypeScript ni router | `app/web/package.json` |
| Datos | **Firestore directo**: `onSnapshot` de `minutas` y `usuarios`, `updateDoc` del estatus, `addDoc` de usuarios, `deleteDoc` | `app/web/src/Dashboard.jsx` (18.4 KB) |
| Login | **Falso**: un botón hace `setLogeado(true)`; no pide credenciales | `app/web/src/App.jsx` |
| Config | `firebase.js` con la config hardcodeada (incluida la API key `AIza…`) y `firebase` 12.15.0 como dependencia | `app/web/src/firebase.js` |
| Env | No hay `.env`, ni `.env.example`, ni ninguna variable `VITE_*` | `app/web/` |
| Pantallas | Todas las minutas, Pendientes de Revisión, Historial Autorizado, Control de Usuarios (con contraseña en texto plano) y un modal de detalle | `Dashboard.jsx` |
| Deploy | `Dockerfile` (node:20 build → nginx) y `nginx.conf` listos, pero **no hay hosting configurado** | `app/web/Dockerfile` |
| `firebase.json` | Solo `firestore` + `storage` en `backend/`; **no existe bloque `hosting`** | `backend/firebase.json` |

### 0.2 API REST (ya lista para el panel)

`backend/openapi.yaml` está en `0.5.0-fase5` con **14 paths**. Lo que el panel necesita ya existe:

| Necesidad del panel | Endpoint | Rol |
|---|---|---|
| Login con Google | `POST /api/v1/auth/google` (`{idToken}` → `{usuario}`) | público |
| Perfil y rol de la sesión | `GET /api/v1/auth/me` | autenticado |
| Listar/filtrar/paginar | `GET /api/v1/minutas?page&limit&estatus&cliente&vendedor&fechaDesde&fechaHasta&orderBy&order` → `{items, meta{page,limit,total,totalPages}}` | autenticado |
| Detalle | `GET /api/v1/minutas/{id}` → `{minuta}` | autenticado |
| Autorizar / rechazar | `PATCH /api/v1/minutas/{id}/estatus` `{estatus}` | gerente |
| Foto | `POST /api/v1/minutas/{id}/foto` (multipart `foto`) | operador/gerente |
| Resumen IA | `POST /api/v1/minutas/{id}/resumen` `{forzar?}` → `{minuta}` | autenticado |
| Catálogo de clientes | `GET /api/v1/clientes` | autenticado |
| Usuarios | `GET/POST /api/v1/usuarios`, `DELETE /api/v1/usuarios/{uid}` (baja **lógica**) | gerente |
| Métricas | `GET /api/v1/metricas/resumen` → `total`, `porEstatus`, `porCliente`, `porDia` | gerente |
| Eventos | `GET /api/v1/eventos` | gerente |

Esquemas confirmados: `Minuta` trae `clienteNombre`, `vendedorNombre`, `fecha` (`dd/mm/yyyy`),
`fechaISO`, `hora` (`HH:mm:ss`), `actividades`, `estatus`, `fotoUrl`, `resumenIA`,
`resumenIAAt`, `resumenIAModelo`. `UsuarioListado` trae `uid, nombre, email, rol, activo,
proveedor, fechaAlta`. `NuevoUsuario` exige `nombre, email, rol` (**no** contraseña).

### 0.3 CORS (bloqueante si no se toca)

`backend/src/config/cors.ts` solo autoriza los orígenes de `CORS_ORIGINS`, cuyo default es
`http://localhost:5173,http://localhost:3000`. En `backend/render.yaml` el valor está fijado a
**solo** `http://localhost:5173`, así que hoy el panel desplegado recibiría la respuesta **sin
cabeceras CORS** y el navegador la bloquearía. **Hay que añadir el dominio real del panel en Render
y en `render.yaml`** antes de dar la fase por buena.

### 0.4 Traducciones Android

| Aspecto | Estado | Referencia |
|---|---|---|
| Strings | **84** en `values/strings.xml` (español), varios con `%s` (`error_al_crear_minuta`, `minuta_detalle_titulo`, …) | `app/src/main/res/values/strings.xml` |
| Inglés | **No existe** `values-en/` | — |
| Config de locales | **No existe** `res/xml/locales_config.xml` | — |
| Manifest | Sin `android:localeConfig`; ya tiene `supportsRtl` y el `FileProvider` | `app/src/main/AndroidManifest.xml` |
| AppCompat | **No está** en dependencias; el tema es `android:Theme.Material.Light.NoActionBar` y `MainActivity` es `ComponentActivity` | `gradle/libs.versions.toml`, `res/values/themes.xml`, `MainActivity.kt` |
| Pantalla de perfil | **No existe** el paquete `perfil/` ni la ruta; `Route` solo tiene login, lista, formulario, bandeja y detalle | `navigation/Routes.kt` |

> `AppCompatDelegate.setApplicationLocales` es la vía soportada con `minSdk 24` (`LocaleManager` es
> API 33+). Requiere añadir `androidx.appcompat` y que la actividad sea `AppCompatActivity`.

### 0.5 CI/CD

| Aspecto | Estado |
|---|---|
| Workflows | **Ninguno**: `.github/` solo tiene plantillas de PR e issues |
| Lint Kotlin | **No hay** `ktlint`, `detekt` ni `spotless`; el workflow Android de la rúbrica pide `ktlintCheck` |
| Locks | `backend/package-lock.json` y `app/web/package-lock.json` existen → `npm ci` es viable |
| Toolchain | Gradle 9.3.1, AGP 9.1.1, Kotlin 2.2.10, compileSdk **36.1** (`minorApiLevel = 1`), Java 11 bytecode |
| JDK local | Android Studio JBR **25.0.2**; la rúbrica pide JDK 17 en CI |
| Ramas | Default remota **`master`** (en `7dfe0`); el trabajo real vive en `CopiaHugo`; Render sigue `CopiaHugo` |
| Baseline QA | 68 unit Android, 32 instrumentados, 138 backend, `lintDebug` 0 errores, web lint/build verdes |

### 0.6 Lo que la rúbrica pide y hoy falta

| Ítem de la rúbrica | Hoy | Brecha |
|---|---|---|
| Dashboard contra la API REST | Firestore directo | WP27 + WP28 |
| Login real con Google | Botón falso | WP27 |
| `VITE_API_URL`, `VITE_FIREBASE_*` y rotar/restringir la API key | Hardcodeada | WP27 |
| Pantallas: bandeja, historial, detalle con foto, métricas, usuarios | Datos Firestore y sin métricas | WP28 |
| `android.yml`, `backend.yml`, `web.yml` | No existen | WP29 |
| `values-en/`, `locales_config.xml`, `android:localeConfig`, selector en `perfil` | No existen | WP30 |
| Checks obligatorios en la protección de ramas | No configurados | WP31 |

---

## 1. Alcance

### Incluido

- Migrar el panel a la API con sesión real de Google y rol **gerente**.
- Las cinco pantallas de la rúbrica (bandeja, historial, detalle con foto, métricas, usuarios) sobre
  la API, con paginación y filtros.
- Variables de entorno web, `.env.example`, rotación/restringido de la API key y CORS de producción.
- Tres workflows de GitHub Actions con artefactos y `ktlintCheck`.
- Traducción completa `es`/`en`, `locales_config.xml`, `localeConfig` y selector de idioma en una
  pantalla `perfil` nueva.
- Protección de ramas con los 3 checks y evidencia.

### Fuera de alcance (y a qué fase pertenece)

| Tema | Fase |
|---|---|
| README con diagramas Mermaid, `docs/API.md`, datos de demo, ensayo y video | Fase 7 |
| Tests de UI del panel y E2E con Playwright | Fase 7 (si sobra tiempo) |
| Deploy del panel a un dominio propio con TLS | Fase 7 / infraestructura |
| Publicación en Firebase App Distribution | Opcional, requiere cuenta; no bloquea |
| Refactor de capas Android o cambios de Room | Cerrado en Fases 3–5 |
| Pub/Sub, FCM, notificaciones | No está en la rúbrica |

---

## 2. Decisiones de diseño (cerradas antes de codificar)

### 2.1 El panel habla **solo** con la API REST

- Se elimina todo import de `firebase/firestore` en `app/web/src`. El SDK de Firebase queda
  **únicamente** para Auth (`firebase/auth`), porque el navegador necesita
  `signInWithPopup(auth, new GoogleAuthProvider())` para obtener el **ID token**. Sin SDK de Auth no
  hay Google Sign-In en web.
- `firebase.js` se reduce a `initializeApp` + `getAuth` leyendo `import.meta.env.VITE_FIREBASE_*`.
- Regla verificable en el DoD: `grep` de `firebase/firestore` y de `collection(`/`onSnapshot(` en
  `app/web/src` **sin resultados**.

### 2.2 La API key web se rota y se restringe (no es un secreto, pero está mal expuesta)

La API key de Firebase es pública por diseño, pero **hoy está hardcodeada en `firebase.js` y en el
historial de Git**, y el repo no declara ninguna restricción por dominio: hay que verificarla en la
consola. Medidas, en este orden:

1. Crear una key nueva en Google Cloud Console → *APIs & Services → Credentials*.
2. Restringirla por **HTTP referrers**: `http://localhost:5173/*`, `https://<dominio-del-panel>/*` y
   los dominios de Firebase Hosting que se usen.
3. Añadir el dominio del panel a *Firebase Auth → Settings → Authorized domains*.
4. Poner la key nueva **solo** en `app/web/.env` (ignorado) y en las variables del hosting.
5. Borrar la key vieja cuando el panel nuevo esté verificado.
6. `app/web/.env.example` documenta las claves **sin valores reales**.

> Requiere acceso a la consola con la cuenta dueña del proyecto `sago-minutas`. Si no se consigue en
> la fase, se documenta como pendiente con captura; **no** se inventa que se rotó.

### 2.3 Sesión y autorización en el navegador

- Firebase Auth mantiene la sesión (persistencia por defecto). Antes de cada request se pide
  `await user.getIdToken()`; en un `401` se reintenta **una** vez con `getIdToken(true)` y, si vuelve
  a fallar, se cierra sesión y se vuelve al login.
- Tras el login, `POST /auth/google` devuelve `{usuario}` y el panel exige `rol === "gerente"`. Un
  operador ve una pantalla «Acceso solo para gerentes» y se le cierra la sesión: la API ya le daría
  `403`, pero no se le deja navegar a medias.
- El token **nunca** se escribe en `localStorage` a mano ni en logs; se obtiene del SDK en memoria.

### 2.4 Cliente API propio, sin axios

`app/web/src/api/` con un `cliente.js` (~80 líneas) sobre `fetch`:

- `VITE_API_URL` (por defecto `https://sago-api.onrender.com/api/v1`), sin barra final.
- `Authorization: Bearer <idToken>`, `Content-Type: application/json` salvo en `FormData`.
- Errores normalizados `{ status, code, message }` leyendo el cuerpo de la API (`CODIGO`,
  `mensaje`), con mensajes en español equivalentes a los de Android (`AI_UNAVAILABLE`, `409`, `403`…).
- Un módulo por recurso: `minutas.js`, `usuarios.js`, `metricas.js`, `auth.js`.

Menos dependencias, mismo resultado, y `npm ci` sigue siendo rápido.

### 2.5 Pantallas y paridad con Android

No se añade router: se conserva el patrón actual de `seccionActiva` (estado de React) y se separan
componentes. Mapa de datos:

| Vista | Llamada | Notas |
|---|---|---|
| Login | `signInWithPopup` → `POST /auth/google` | botón real; sin formulario de contraseña |
| Bandeja | `GET /minutas?estatus=Pendiente&orderBy=fecha&order=desc` | aprobar/rechazar con `PATCH` |
| Historial | `GET /minutas?estatus=Autorizado` y `?estatus=Rechazado` | dos pestañas, no dos listas |
| Todas | `GET /minutas` con filtros `cliente`, `vendedor`, `fechaDesde`, `fechaHasta` | paginación `page`/`limit=20` |
| Detalle | `GET /minutas/{id}` | `fotoUrl` con `<img>`, actividades, resumen IA, «Generar/Regenerar» |
| Métricas | `GET /metricas/resumen` | tarjetas + tablas por estatus, cliente y día |
| Usuarios | `GET/POST /usuarios`, `DELETE /usuarios/{uid}` | **se elimina el campo contraseña**; «Desactivar» = baja lógica |

**Corrección de seguridad obligatoria:** el formulario actual pide una contraseña en texto plano y la
guarda en Firestore. La API no acepta contraseñas; el alta pide `nombre`, `email` y `rol`, y el
acceso real es Google. El botón «Eliminar» pasa a «Desactivar» (la API no borra el documento).

### 2.6 Traducciones con AppCompat (no con `LocaleManager`)

- Añadir `androidx.appcompat:appcompat` (última estable compatible con `compileSdk 36.1`).
- `Theme.SGOMINUTAS` pasa a parent `Theme.AppCompat.DayNight.NoActionBar`; `MainActivity` pasa a
  `AppCompatActivity` (sigue siendo `ComponentActivity`, así que `setContent` de Compose funciona).
- `res/xml/locales_config.xml` con `es` y `en`; `android:localeConfig="@xml/locales_config"` en
  `<application>`.
- Para persistir el idioma en API < 33, declarar el servicio de AppCompat:
  ```xml
  <service
      android:name="androidx.appcompat.app.AppLocalesMetadataHolderService"
      android:enabled="false"
      android:exported="false">
      <meta-data
          android:name="autoStoreLocales"
          android:value="true" />
  </service>
  ```
- Selector en `perfil/` con tres opciones: **Sistema**, **Español**, **English**. Las dos primeras
  usan `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("es"))` /
  `forLanguageTags("en")`; «Sistema» usa `LocaleListCompat.getEmptyLocaleList()`.
- La traducción es **de textos de UI**, no de datos: `clienteNombre`, `detalles`, estatus y resumen
  IA siguen viniendo de la API tal cual. `Pendiente/Autorizado/Rechazado` son valores de contrato:
  se traducen solo para mostrarlos, con un mapa en la UI.
- `lintDebug` con `MissingTranslation` debe dar **0 errores**: es la verificación real de que no
  falta ninguna clave.

### 2.7 CI: tres workflows, ramas reales

- Los workflows corren en `push` y `pull_request` sobre `CopiaHugo` y `master`. La rúbrica habla de
  `main`; aquí la rama por defecto es `master` y el trabajo vive en `CopiaHugo`. Se documenta la
  desviación y **no** se renombra la rama sin confirmación del usuario.
- **Deploy:** el hook de Render solo se dispara desde la rama que Render despliega (`CopiaHugo`), y
  solo si existe el secreto `RENDER_DEPLOY_HOOK_URL`. Nunca en PRs.
- **Sin secretos en los workflows:** `google-services.json` está versionado, así que el build Android
  no necesita secretos. Los tokens (`RENDER_DEPLOY_HOOK_URL`, `FIREBASE_TOKEN` si se usa Hosting) van
  en *Settings → Secrets*, jamás en el YAML.
- `concurrency` por rama para cancelar runs viejos y `timeout-minutes` para no colgar la cola.

### 2.8 Ramas, PRs y reparto

Se trabaja desde `CopiaHugo` con ramas `feature/*` cortas y PR a `CopiaHugo`; **nunca** push directo
a `master`. El tag de cierre se crea **solo con confirmación del usuario**. Reparto (seudónimos de la
rúbrica §6.4; los nombres reales de GitHub se ponen al abrir los PRs):

| Integrante | Rol principal | Work packages | Ramas | PRs | Revisa |
|---|---|---|---|---|---|
| **A** | Backend/infra, CI | WP29 (+ apoyo en WP27) | `ci/workflows`, `ci/backend-deploy` | 2 | PRs de C |
| **B** | Android | WP30 | `feature/i18n-es-en`, `feature/perfil-idioma` | 2 | PRs de A |
| **C** | Web, QA, evidencias | WP27, WP28, WP31 | `feature/web-api-auth`, `feature/web-pantallas`, `feature/qa-fase6` | 3 | PRs de B |

Carga estimada: C ≈ 1.5 días (web), B ≈ 1 día (i18n), A ≈ 1 día (CI + deploy). A y C comparten la
prueba del panel contra Render; B y C comparten la captura bilingüe.

---

## 3. Work packages

### F6.0 — Arranque y baseline (30 min, los 3)

1. `git checkout CopiaHugo && git pull` y confirmar `git log -1` = `507cf` (o el HEAD del día) y
   `git status` con solo `.idea/misc.xml`.
2. Repetir el baseline de §0: `grep -r "firebase/firestore" app/web/src`, comprobar que no hay
   `.github/workflows/`, que no existe `values-en/` y que `openapi.yaml` dice `0.5.0-fase5`.
3. Crear las ramas de §2.8 y una issue por WP.
4. Decidir con el usuario **quién tiene acceso** a Google Cloud (rotar la key) y a GitHub Settings
   (protección de ramas). Sin esos accesos, WP27.4 y WP31 quedan documentados como pendientes.
5. **No** pedir tokens por el chat ni commitear `.env`. La API key nueva se carga en `app/web/.env`
   local y en el hosting.

---

### WP27 — Panel: Auth real + cliente API + entorno (1 día) · **C** · revisor **A**

**Objetivo:** que el panel arranque, haga login con Google, obtenga el rol y hable con la API con un
cliente único. Sin tocar todavía las pantallas.

**Tareas**

1. `app/web/.env.example` con `VITE_API_URL`, `VITE_FIREBASE_API_KEY`, `VITE_FIREBASE_AUTH_DOMAIN`,
   `VITE_FIREBASE_PROJECT_ID`, `VITE_FIREBASE_APP_ID` (sin valores reales) y `.env` en `.gitignore`
   (ya está cubierto por la regla raíz `.env`, verificar que aplica a `app/web/.env`).
2. `app/web/src/firebase.js`: `initializeApp` con `import.meta.env` y `getAuth`; **cero** Firestore.
3. `app/web/src/api/cliente.js` + `auth.js`: `fetch` con Bearer, reintento único en `401`, errores
   normalizados y timeout con `AbortController` (~20 s, Render free duerme).
4. Rotar/restringir la API key de §2.2 y dejar el dominio del panel en `CORS_ORIGINS`
   (`backend/render.yaml` + variable en Render). **Prueba real:** un `fetch` desde el navegador al
   panel contra Render no debe dar error de CORS.
5. `App.jsx`: pantalla de login real (botón «Continuar con Google»), estado
   `cargando/error/autenticado`, y pantalla de «solo gerentes» si el rol no es `gerente`.
6. Reemplazar el `setLogeado(true)` y borrar cualquier ruta que permita entrar sin token.

**Criterio de aceptación**

- Con la cuenta gerente (`hugoponcegonzalez50@gmail.com`) el panel entra y `GET /auth/me` responde
  `200` con `rol: "gerente"`.
- Con un token inválido o caducado, el panel vuelve al login sin pantalla en blanco.
- `grep -r "firebase/firestore" app/web/src` → **sin resultados**; `grep -r "AIza" app/web/src` →
  sin resultados.
- `npm run lint` y `npm run build` verdes.

**Evidencia:** `docs/evidencias/fase-6/wp27-login.md` + `wp27-login.png` (sin tokens ni la key a la
vista), salida de `grep` y del build.

---

### WP28 — Panel: las cinco pantallas contra la API (1 día) · **C** · revisor **B**

**Objetivo:** paridad funcional con el panel actual (y con Android) leyendo **solo** la API.

**Tareas**

1. `api/minutas.js`: listar (filtros + paginación), obtener, cambiar estatus, resumen.
2. `api/usuarios.js` y `api/metricas.js`.
3. Componentes: `Bandeja`, `Historial`, `Todas`, `Detalle`, `Metricas`, `Usuarios`, reutilizando el
   CSS actual (`Dashboard.css`) para no rehacer el diseño.
4. Bandeja: aprobar/rechazar con `PATCH /estatus`; refrescar la fila con la `minuta` devuelta.
5. Detalle: `fotoUrl` con `<img>`, actividades, datos de la minuta y tarjeta «Resumen IA» con
   Generar/Regenerar (`forzar: false/true`) mostrando `resumenIAAt`.
6. Usuarios: alta con `nombre/email/rol` (sin contraseña) y baja **lógica** con etiqueta
   «Desactivar»; mostrar `activo` y `proveedor`.
7. Métricas: `total`, `porEstatus`, `porCliente`, `porDia` en tarjetas y tablas; estado vacío claro.
8. Paginación visible (`page`, `totalPages`) y estados de carga/error/vacío en cada vista. Fechas:
   mostrar `fecha` (`dd/mm/yyyy`) y no re-formatear a ciegas.
9. Accesibilidad mínima: `alt` en la foto, botones con texto, foco visible.

**Criterio de aceptación**

- Las cinco vistas pintan datos reales de Render con la cuenta gerente.
- Aprobar una minuta en el panel se refleja en `GET /minutas` y en la app Android (misma API).
- Un `403`/`409` se muestra como mensaje en español, no como error de consola.
- `npm run lint` y `npm run build` verdes.

**Evidencia:** `wp28-panel.md`, `wp28-bandeja.png`, `wp28-detalle.png`, `wp28-metricas.png`,
`wp28-usuarios.png` (datos de demo o reales ya existentes; sin tokens).

---

### WP29 — GitHub Actions: `android-ci`, `backend-ci`, `web-ci` (0.5 día) · **A** · revisor **C**

**Objetivo:** tres checks verdes y reproducibles, con caché y artefactos.

**Tareas**

1. **ktlint (prerrequisito):** añadir el plugin `org.jlleitschuh.gradle.ktlint` en
   `gradle/libs.versions.toml` + `build.gradle.kts` y ejecutar `ktlintFormat` **una vez** como commit
   de baseline (`style(android): aplica ktlint`). Después, `ktlintCheck` debe pasar.
   *Riesgo:* el plugin puede no soportar Gradle 9.3.1; si falla, alternativa documentada: paso de CI
   que descarga el CLI de ktlint y ejecuta `ktlint "app/src/**/*.kt"`.
2. `.github/workflows/android.yml`:
   - `runs-on: ubuntu-latest`, `timeout-minutes: 30`, `concurrency` por rama.
   - `actions/checkout@v4`, `actions/setup-java@v4` (**JDK 17 temurin**, como pide la rúbrica),
     `gradle/actions/setup-gradle@v4` (caché), `chmod +x gradlew`.
   - SDK: el runner trae Android SDK; instalar `platforms;android-36.1` y `build-tools;36.0.0` con
     `android-actions/setup-android@v3` + `sdkmanager` (verificar el nombre exacto del paquete en el
     runner; si `android-36.1` no existe, documentar y compilar con `compileSdk 36` solo en CI).
   - Pasos: `./gradlew ktlintCheck testDebugUnitTest lintDebug assembleDebug --stacktrace`.
   - `actions/upload-artifact@v4` con `app/build/outputs/apk/debug/app-debug.apk`.
   - Nombre del job: **`android-ci`** (es el que se exige en la protección de ramas).
3. `.github/workflows/backend.yml`:
   - `actions/setup-node@v4` con Node **22** y `cache: npm`, `cache-dependency-path:
     backend/package-lock.json`, `working-directory: backend`.
   - `npm ci` → `npm run typecheck` → `npm run typecheck:scripts` → `npm run build` → `npm test`.
   - Deploy: paso condicional `if: github.ref == 'refs/heads/CopiaHugo' && github.event_name ==
     'push'` que hace `curl -fsS -X POST "$RENDER_DEPLOY_HOOK_URL"` con el secreto. Si el secreto no
     existe, el paso se salta (no rompe el check).
   - Nombre del job: **`backend-ci`**.
4. `.github/workflows/web.yml`:
   - Node 22, `cache: npm`, `cache-dependency-path: app/web/package-lock.json`,
     `working-directory: app/web`.
   - `npm ci` → `npm run lint` → `npm run build`; artefacto `app/web/dist`.
   - Hosting **opcional**: si se decide publicar, añadir bloque `hosting` en `backend/firebase.json`
     (`"public": "../app/web/dist"`) y un paso con `FirebaseExtended/action-hosting-deploy@v0` usando
     `FIREBASE_SERVICE_ACCOUNT` o `FIREBASE_TOKEN`. Si no hay cuenta/credenciales, se deja el build
     como artefacto y se documenta la desviación.
   - Nombre del job: **`web-ci`**.
5. Verificar en un PR de prueba que los **3 checks aparecen y pasan**, y guardar la captura.

**Criterio de aceptación**

- Un PR muestra `android-ci`, `backend-ci` y `web-ci` en verde.
- Un push a `CopiaHugo` en `backend/` dispara el deploy (o se salta limpio si no hay secreto).
- El APK queda como artefacto descargable.
- Los workflows no contienen tokens ni claves; solo referencias a `secrets.*`.

**Evidencia:** `wp29-ci.md`, `wp29-pr-checks.png` (3 checks verdes), `wp29-artefacto.png`, YAML
versionado.

---

### WP30 — Android: español/inglés + selector de idioma (0.75 día) · **B** · revisor **A**

**Objetivo:** cumplir la mitad i18n del extra, sin reiniciar la app.

**Tareas**

1. Añadir `androidx.appcompat:appcompat` y ajustar `Theme.SGOMINUTAS` +
   `MainActivity : AppCompatActivity()` (verificar que Compose sigue arrancando).
2. `res/values-en/strings.xml` con las **84** claves traducidas, conservando `%s` y el sentido. No
   traducir valores de contrato (`Pendiente`, `Autorizado`, `Rechazado`) en los datos; mapearlos en
   la UI.
3. `res/xml/locales_config.xml` (`es`, `en`), `android:localeConfig` en el manifest y el servicio
   `AppLocalesMetadataHolderService` con `autoStoreLocales=true`.
4. Nuevo paquete `perfil/` con `PerfilScreen`: nombre, correo, rol, y selector **Sistema / Español /
   English** con `AppCompatDelegate.setApplicationLocales`; mostrar el idioma activo.
5. Ruta `Route.PERFIL` y entrada desde la barra superior de la lista y de la bandeja (icono de
   persona), sin romper el logout existente.
6. Revisar que ningún texto nuevo quede hardcodeado y que los `contentDescription` también se
   traduzcan.
7. `lintDebug` debe pasar con `MissingTranslation` en **0**.

**Criterio de aceptación**

- Al elegir «English», toda la app cambia **sin reiniciar**; al volver a «Español», también.
- Tras `am force-stop` y reabrir, el idioma elegido se mantiene (API 37 y, si se puede, un AVD API
  24–32 para el guardado de AppCompat).
- «Sistema» vuelve al idioma del dispositivo.
- `values-en/strings.xml` tiene exactamente las mismas claves que `values/strings.xml`.
- `assembleDebug`, `testDebugUnitTest`, `lintDebug` verdes.

**Evidencia:** `wp30-i18n.md`, `wp30-es.png` y `wp30-en.png` (misma pantalla, dos idiomas),
`wp30-persistencia.txt` (idioma tras `force-stop`), salida de `lintDebug`.

---

### WP31 — Protección de ramas, QA y cierre (0.5 día) · **C** · revisor **B**

**Objetivo:** que los checks sean obligatorios, que todo esté verde y que la fase quede documentada
con evidencia real.

**Tareas**

1. **Protección de ramas** (Settings → Branches o Rulesets) sobre `CopiaHugo` y `master`:
   - *Require a pull request before merging* con **1 aprobación**.
   - *Require status checks to pass*: `android-ci`, `backend-ci`, `web-ci`.
   - *Require branches to be up to date* y *Do not allow bypassing* (si el plan lo permite).
   - **Si el plan gratuito o el repo privado no lo permite**, capturar el aviso y documentar la
     limitación (la rúbrica admite documentarlo; la Fase 0 ya lo preveía).
2. QA completo de §5 y `git diff --check`.
3. `docs/evidencias/fase-6/README.md` con el índice y las desviaciones.
4. Actualizar `AGENTS.md`, `docs/PLAN_CUMPLIMIENTO_RUBRICA.md` (estado de Fase 6 y checklist de §9),
   `docs/FASE_0_PLAN.md` (F6-01…F6-05), `README.md` (sección del panel web) y
   `docs/FASE_6_PLAN.md` con lo **verificado**.
5. Tag `v0.6.0-fase6` **solo** tras confirmación explícita del usuario.

**Criterio de aceptación**

- Captura de la protección con los 3 checks obligatorios (o del bloqueo, si no se puede).
- Un PR de prueba no se puede fusionar con un check en rojo (o queda documentado).
- Índice de evidencias completo y enlazado.
- Cero secretos en el diff.

---

## 4. Orden, dependencias y calendario

```
F6.0 ──► WP27 ──► WP28 ──► WP31 ──► tag (con confirmación)
           │        │        ▲
           └──► WP29 ────────┤
                    │        │
           WP30 ────┴────────┘
```

| WP | Autor | Depende de | Bloquea a | Día |
|---|---|---|---|---|
| F6.0 | A+B+C | — | todo | 0.5 h |
| WP27 | C | F6.0, acceso a Google Cloud | WP28, WP29 (web) | 1 |
| WP28 | C | WP27 | WP31 | 1 |
| WP29 | A | F6.0 (ktlint baseline) | WP31 | 0.5 |
| WP30 | B | F6.0 | WP31 | 0.75 |
| WP31 | C | WP28, WP29, WP30 | tag | 0.5 |

**Calendario sugerido (3 integrantes en paralelo):**

| Día | A | B | C |
|---|---|---|---|
| 1 (mañana) | ktlint baseline + `android.yml` | AppCompat + `values-en` | WP27 (auth + cliente API) |
| 1 (tarde) | `backend.yml` + `web.yml` | `perfil` + selector + lint | WP28 (bandeja + detalle) |
| 2 (mañana) | PR de prueba y captura de checks | Prueba bilingüe + persistencia | WP28 (métricas + usuarios) |
| 2 (tarde) | Apoyo a CORS/deploy | Apoyo a lint i18n | WP31 (protección + QA) |
| 3 | — | — | Cierre, evidencias y tag |

---

## 5. Checkpoint 6 — fin de Fase 6

- [ ] El panel entra con Google real, exige rol gerente y `GET /auth/me` responde `200`.
- [ ] No queda ningún import de `firebase/firestore` ni la API key hardcodeada en `app/web/src`.
- [ ] Las cinco pantallas (bandeja, historial, detalle con foto, métricas, usuarios) leen de la API
      pública; aprobar/rechazar desde el panel se ve en Android.
- [ ] El alta de usuarios ya no pide contraseña y la baja es lógica.
- [ ] `CORS_ORIGINS` incluye el dominio real del panel en Render y en `render.yaml`.
- [ ] `android-ci`, `backend-ci` y `web-ci` verdes en un PR, con APK como artefacto.
- [ ] `ktlintCheck` pasa (plugin o CLI; documentado cuál).
- [ ] La app cambia es↔en **sin reiniciar**, persiste tras `force-stop` y `lintDebug` da 0
      `MissingTranslation`.
- [ ] `values-en/strings.xml` tiene las 84 claves y los `%s` intactos.
- [ ] Protección de ramas con 1 aprobación y los 3 checks (o limitación documentada con captura).
- [ ] `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `assembleDebugAndroidTest`, backend
      (`typecheck`, `typecheck:scripts`, `build`, `test`), web (`lint`, `build`) y
      `git diff --check` en verde.
- [ ] `docs/evidencias/fase-6/README.md` completo; `AGENTS.md`, rúbrica, `FASE_0_PLAN.md` y este
      plan actualizados con lo verificado.
- [ ] Tag `v0.6.0-fase6` creado y publicado **solo con confirmación del usuario**.

---

## 6. Riesgos y mitigaciones

| Riesgo | Nivel | Mitigación |
|---|---|---|
| CORS bloquea el panel en producción | **Alto** | añadir el dominio a `CORS_ORIGINS` en Render **y** `render.yaml`; probar desde el navegador antes de cerrar |
| La API key web queda sin restringir | **Alto** | rotar, restringir por HTTP referrer y dominio autorizado; si no hay acceso a la consola, documentarlo como pendiente |
| El botón «Eliminar» de usuarios parece borrar y solo desactiva | Medio | renombrar a «Desactivar», mostrar `activo` y explicar la baja lógica en la UI |
| `ktlint` no soporta Gradle 9.3.1 | Medio | baseline con `ktlintFormat`; si el plugin falla, CLI de ktlint en el workflow |
| `platforms;android-36.1` no existe en el runner | Medio | instalar con `sdkmanager`; si no está, compilar en CI con `compileSdk 36` y documentar la diferencia |
| AppCompat rompe el tema o el arranque de Compose | Medio | cambiar tema y actividad en un commit aislado; `assembleDebug` + prueba en `Pixel_10` antes de seguir |
| El idioma no persiste en API < 33 | Medio | `autoStoreLocales=true` + prueba en un AVD viejo si hay tiempo; si no, documentar que solo se probó API 37 |
| Render free duerme y el panel parece roto | Medio | timeout + mensaje «despertando servicio» + reintento; calentar antes de la demo |
| El plan gratuito no permite protección de ramas | Medio | usar Rulesets si están disponibles; si no, captura del bloqueo y nota en evidencias |
| Un integrante concentra los commits | Alto | reparto de §2.8, 2–3 PRs por integrante y revisión cruzada |
| Se commitea `.env` o la key en el historial | Alto | `.gitignore` raíz ya cubre `.env*`; `grep` de `AIza`/`eyJ`/`Bearer` en el diff antes de cada commit |
| El panel duplica lógica de negocio y se desincroniza | Medio | toda decisión (estatus, rol, resumen) la valida la API; el panel solo pinta y envía |

---

## 7. Comandos de verificación (raíz del repo)

Android:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"

.\gradlew.bat assembleDebug
.\gradlew.bat assembleDebugAndroidTest
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat ktlintCheck
.\gradlew.bat connectedDebugAndroidTest        # requiere emulador
```

Backend:

```powershell
cd backend
npm.cmd ci
npm.cmd run typecheck
npm.cmd run typecheck:scripts
npm.cmd run build
npm.cmd test
```

Web:

```powershell
cd app\web
npm.cmd ci
npm.cmd run lint
npm.cmd run build
```

Comprobaciones de seguridad y de contrato:

```powershell
# El panel no debe tocar Firestore ni llevar la key hardcodeada
Get-ChildItem app\web\src -Recurse -File | Select-String -Pattern "firebase/firestore|onSnapshot|collection\(|AIza"
# No debe haber secretos ni tokens en el diff
git diff --cached | Select-String -Pattern "AIza|eyJ|Bearer |RENDER_DEPLOY_HOOK_URL=|amqps://"
# La UI Android no debe tocar Firebase directo
Get-ChildItem app\src\main -Recurse -Filter *.kt | Select-String "FirebaseFirestore"
# Mismas claves en los dos idiomas
(Select-String -Path app\src\main\res\values\strings.xml -Pattern '<string name="([^"]+)"').Matches.Count
(Select-String -Path app\src\main\res\values-en\strings.xml -Pattern '<string name="([^"]+)"').Matches.Count
```

---

## 8. Evidencias de la fase (`docs/evidencias/fase-6/`)

| Archivo | Qué demuestra |
|---|---|
| `README.md` | Índice de la fase, comandos de reproducción y desviaciones |
| `wp27-login.md` / `wp27-login.png` | Login real con Google, rol gerente y `GET /auth/me` `200` |
| `wp27-grep.txt` | Sin `firebase/firestore`, sin `AIza` y build/lint verdes |
| `wp28-panel.md` | Mapa pantalla → endpoint y estados de error |
| `wp28-bandeja.png`, `wp28-detalle.png`, `wp28-metricas.png`, `wp28-usuarios.png` | Las cinco vistas contra la API pública |
| `wp28-aprobar.md` | Aprobar en el panel y verlo en Android vía la API |
| `wp29-ci.md` | Triggers, JDK, caché, artefactos y decisión ktlint |
| `wp29-pr-checks.png` | Los 3 checks verdes en un PR |
| `wp29-artefacto.png` / `wp29-artefacto.txt` | APK descargable del run |
| `wp30-i18n.md` | Claves, selector y persistencia |
| `wp30-es.png`, `wp30-en.png` | La misma pantalla en español e inglés |
| `wp30-persistencia.txt` | Idioma tras `force-stop` |
| `wp31-ramas.md` / `wp31-ramas.png` | Protección con 1 aprobación y los 3 checks (o bloqueo documentado) |
| `tests.txt` | Salida de Android, backend y web del cierre |
| `deploy-verificacion.txt` | Versión de la API, `CORS` con el dominio del panel y `200` desde el navegador |

> Nada de capturas inventadas ni de `logcat` crudo con tokens. Si algo no se puede probar (por
> ejemplo, la rotación de la key sin acceso a la consola), se marca como pendiente con la razón.

---

## 9. Definición de terminado (DoD de la fase)

1. Checkpoint 6 completo, con evidencia real y fechada; nada inventado.
2. El panel funciona contra la URL pública con Google real y rol gerente; sin Firestore ni key
   hardcodeada.
3. `android-ci`, `backend-ci` y `web-ci` verdes y obligatorios (o limitación documentada).
4. App en español e inglés con selector y persistencia, sin reiniciar.
5. `AGENTS.md`, `PLAN_CUMPLIMIENTO_RUBRICA.md`, `FASE_0_PLAN.md`, `README.md` y este plan
   actualizados con el estado **verificado**.
6. PRs revisados por otro integrante (autor + revisor reales en GitHub), sin push directo a
   `master`.
7. Sin secretos, `.env`, tokens, `logcat` crudo ni `.idea/misc.xml` en los commits.
8. Tag `v0.6.0-fase6` creado y publicado solo con confirmación del usuario.
