# FASE 6 — Panel web, CI/CD y traducciones

**Objetivo de la fase:** cerrar la parte pendiente de la rubrica en producto y calidad de entrega:
migrar el panel web de Firestore directo a la **API REST** de SAGO, agregar **CI/CD** con GitHub
Actions y completar las **traducciones** de Android (es/en) con selector de idioma. Con esto se
cubren los pendientes de `docs/PLAN_CUMPLIMIENTO_RUBRICA.md` §4.2/§5 (Fase 6) y se deja listo el
cierre documental de Fase 7.

**Duracion de la rubrica:** 2 dias — **Estimacion real de este plan:** 2 a 2.5 dias.

**Estado al escribir este plan (2026-12-05):** Fase 5 esta **cerrada y verificada en vivo** (tag
`v0.5.0-fase5` sobre `a708b`, Render `0.5.0-fase5`, Gemini/RabbitMQ/newman verificados). Este plan
no reabre Fase 5; solo arrastra un pendiente menor de evidencia: Jonathan y Bryan deben agregar 2
prompts propios en `docs/AI_USAGE.md` antes de la entrega final.

---

## 1. Punto de partida real (verificado, no supuesto)

| Pieza | Estado real | Como se comprobo |
|---|---|---|
| Panel web | **Sigue usando Firestore directo** (`firebase/firestore` + `db`); el "login" solo hace `setLogeado(true)`; crea usuarios con `contrasena` en texto plano y borra documentos directo | `app/web/src/firebase.js`, `App.jsx`, `Dashboard.jsx` |
| API backend | Ya expone todo lo que el web necesita: `POST /auth/google`, `GET /auth/me`, `GET/PATCH /minutas`, `GET /clientes`, `GET/POST/DELETE /usuarios`, `GET /metricas/resumen`, `GET /eventos` (14 paths, OpenAPI `0.5.0-fase5`) | `backend/openapi.yaml`, rutas en `backend/src/*/*.routes.ts` |
| Auth del backend | Valida Firebase ID token y devuelve rol/perfil; CORS configurable por `CORS_ORIGINS` | `backend/src/config/env.ts`, `config/cors.ts`, `auth/*` |
| Despliegue API | Render sirve `sago-api` en `https://sago-api.onrender.com` (Docker, `render.yaml`) | `render.yaml`, verificacion en vivo de Fase 5 |
| CI/CD | **No existe**: no hay `.github/workflows/` | listado de `.github/` |
| Traducciones Android | Solo `app/src/main/res/values/strings.xml` (es); no hay `values-en/`, no hay `locales_config.xml`, no hay selector de idioma, no hay `AppCompatDelegate`/locale config en manifest | listado de `app/src/main/res/`, `AndroidManifest.xml`, `app/build.gradle.kts` |
| Textos hardcodeados Android | Quedan algunos literales en Kotlin (`text/label/contentDescription = "..."`) que no pasan por `strings.xml` | busqueda en `app/src/main/java` |
| Web build/lint | Vite + React + oxlint; `npm run lint` y `npm run build` pasan (verificado antes) | `app/web/package.json` |
| Credenciales web | `app/web/src/firebase.js` tiene la config publica de Firebase hardcodeada; la key web es publica pero debe quedar restringida por dominio y movida a `VITE_*` | `app/web/src/firebase.js` |

**Consecuencia:** la Fase 6 es principalmente integracion (web -> API), automatizacion (Actions) y
pulido de i18n Android. No requiere cambios de modelo de negocio grandes; los endpoints ya existen.

---

## 2. Alcance

### Incluido

- Migrar `app/web` para consumir la **API REST** (`fetch`/axios) con token Bearer.
- Login real del panel con **Google Sign-In** (Firebase Auth web) y validacion de rol `gerente` via
  `POST /api/v1/auth/google` / `GET /api/v1/auth/me`.
- Pantallas web minimas de gerente: bandeja pendientes, historial/autorizadas, detalle con foto,
  metricas/resumen y gestion de usuarios (listar, crear, desactivar).
- Eliminar el uso de Firestore directo para datos de negocio del dashboard (`minutas`/`usuarios`).
  Mantener Firebase solo para autenticacion web si se usa el SDK web de Auth.
- Variables de entorno web: `VITE_API_URL`, `VITE_FIREBASE_*`; no commitear secretos.
- CORS/backend listo para el origen real del panel desplegado.
- GitHub Actions: `android.yml`, `backend.yml`, `web.yml` con checks utiles y artefacto APK.
- Traducciones Android: `values-en/strings.xml`, `locales_config.xml`, manifest y selector de idioma
  (AppCompat per-app language).
- Evidencias: checks verdes en PR, captura de Render/Vercel, captura de cambio de idioma.

### Fuera de alcance (y a que fase pertenece)

| Tema | Fase / nota |
|---|---|
| Nuevas funciones de negocio (nuevos endpoints no previstos) | solo si un gap bloquea el web; debe ser minimo y documentado |
| Notificaciones push / worker separado | no requerido por la rubrica |
| Reescritura visual completa del web | no requerida; basta que sea claro y funcione contra la API |
| Documentacion final, video, ensayo y freeze | Fase 7 |
| Publicacion en Play Store | no requerida |

---

## 3. Decisiones de diseno (cerradas antes de codificar)

### 3.1 El web no toca Firestore para datos

Despues de la migracion, el web lee/escribe minutas, usuarios y metricas **solo** por la API. La
unica excepcion aceptable es Firebase Auth web para obtener el ID token de Google; ese token se envia
a `POST /api/v1/auth/google` y luego como `Authorization: Bearer <idToken>`.

### 3.2 Un cliente HTTP pequeno y unico

Crear `app/web/src/api/` (o equivalente) con:
- `client.js`: base URL (`import.meta.env.VITE_API_URL`), inyeccion de Bearer token, parseo de JSON
  y manejo de `401/403`.
- `auth.js`, `minutas.js`, `usuarios.js`, `metricas.js`: funciones por recurso.
No duplicar `fetch` con headers en cada componente.

### 3.3 Sesion web = token + perfil

- Login: Google popup/redirect -> ID token -> `POST /api/v1/auth/google`.
- Guardar sesion en memoria; opcionalmente persistir solo lo necesario y siempre poder recuperar con
  `GET /api/v1/auth/me`.
- Si rol != `gerente`, mostrar "sin permiso" y no cargar el panel.
- Logout: cerrar sesion Firebase web y limpiar estado local.

### 3.4 CORS y despliegue

`CORS_ORIGINS` en Render debe incluir el origen real del web (Vercel/Firebase Hosting/local). No usar
`*` con credenciales; mantener la lista explicita. El cambio de CORS es config/infra, no una excusa
para abrir la API.

### 3.5 CI pragmatica (verde y util)

Los workflows deben correr en `pull_request` y en `push` a ramas de trabajo/main segun convenga, pero
sin depender de secretos para compilar/pruebas basicas:

- Android: JDK 17, cache Gradle, `assembleDebug`, `testDebugUnitTest`, `lintDebug`, subir APK debug.
- Backend: Node 22, `npm ci`, `typecheck`, `typecheck:scripts`, `build`, `test`.
- Web: Node 22, `npm ci`, `lint`, `build`.
- Despliegue automatico: solo si el secreto/hook existe; si no, dejar el job de build verde y
  documentar el deploy manual/hook.

### 3.6 i18n Android por recursos

- Todo texto visible nuevo/modificado debe ir a `strings.xml`.
- Agregar `values-en/strings.xml` con las mismas claves.
- Agregar `res/xml/locales_config.xml` y `android:localeConfig` en el manifest.
- Usar `AppCompatDelegate.setApplicationLocales(...)` para el selector.
- No traducir nombres propios, IDs, marcas ni payloads tecnicos.

---

## 4. Work packages (3 personas)

| WP | Objetivo | Responsable | Revisor |
|---|---|---|---|
| F6.0 | Base y reparto | A+B+C | todos |
| WP27 | Contrato de consumo web + CORS/config | A | C |
| WP28 | Cliente API y auth Google en web | C | A |
| WP29 | Migracion del dashboard a la API | C | B |
| WP30 | Deploy del web y smoke test end-to-end | C | A |
| WP31 | GitHub Actions (Android/backend/web) | A | B |
| WP32 | Traducciones Android + selector de idioma | B | A |
| WP33 | Cierre, evidencias y checklist rubrica | C | A+B |

> Regla: un WP no se da por cerrado sin prueba local/CI, evidencia y commit pequeno.

### F6.0 — Base y reparto (0.5 h) · A+B+C

**Tareas**
1. Crear rama de trabajo (`feature/web-ci-cd` o la que el equipo acuerde) desde `master`/`develop`
   segun la estrategia vigente; no tocar `master` directo.
2. Confirmar que `origin/sagochapu` se actualizara (hoy lleva 10 commits atras respecto a esta rama).
3. Revisar que cada quien tenga Node 22, JDK 17/Android Studio JBR y acceso al repo.
4. Congelar alcance: solo Fase 6 + pendientes menores de evidencia.

**Criterio de salida:** rama creada, responsables asignados, sin cambios fuera de alcance.

---

### WP27 — Contrato de consumo web + CORS/config (0.5 dia) · A · revisor C

**Objetivo:** que el web pueda llamar a la API desplegada/local sin parches.

**Tareas**
1. Revisar `backend/src/config/cors.ts` y `env.ts`: permitir origen local Vite y el origen de
   despliegue del web por `CORS_ORIGINS`.
2. Confirmar que los endpoints que usa el panel existen y tienen el shape esperado por OpenAPI:
   auth, minutas (listar/detalle/cambiar estatus), clientes, usuarios, metricas.
3. Si falta un dato de UI menor, resolverlo sin romper contrato (ej. exponer campo ya existente), no
   inventar endpoints grandes.
4. Documentar variables de Render necesarias para web: `CORS_ORIGINS`, y recordar que no se commitean
   secretos.
5. Agregar `app/web/.env.example` con `VITE_API_URL` y `VITE_FIREBASE_*`.

**Verificacion**
```powershell
cd backend
npm.cmd run typecheck
npm.cmd run build
npm.cmd test
```

**Criterio de salida:** el backend acepta el origen del web y existe `.env.example` del web.

**Evidencia:** diff de CORS/env + nota de configuracion en `docs/evidencias/fase-6/`.

---

### WP28 — Cliente API y auth Google en web (0.5 dia) · C · revisor A

**Objetivo:** reemplazar el login falso por una sesion real de gerente.

**Tareas**
1. Crear cliente HTTP (`app/web/src/api/client.js`) con `VITE_API_URL`, header Bearer y manejo de
   errores.
2. Implementar auth web:
   - iniciar sesion con Google (Firebase Auth web) para obtener ID token;
   - llamar `POST /api/v1/auth/google`;
   - cargar perfil con `GET /api/v1/auth/me` cuando haga falta.
3. Guardar estado de sesion (usuario, rol, token/idToken vigente) y proteger el dashboard.
4. Mostrar error claro si el usuario no es gerente o esta inactivo (`403`).
5. Logout real (Firebase signOut + limpiar estado).
6. Mantener Firebase web **solo** para Auth; no reintroducir lecturas Firestore de negocio.

**Verificacion**
```powershell
cd app/web
npm.cmd run lint
npm.cmd run build
```

**Criterio de salida:** un gerente entra al panel; un no-gerente/no autorizado no ve datos.

**Evidencia:** captura login real + captura de rechazo/403 o usuario no gerente.

---

### WP29 — Migracion del dashboard a la API (1 dia) · C · revisor B

**Objetivo:** que el panel haga su trabajo contra la API, no contra Firestore.

**Tareas**
1. Reemplazar `onSnapshot/getDocs/addDoc/updateDoc/deleteDoc` por llamadas a la API.
2. Minutas:
   - bandeja pendientes: `GET /api/v1/minutas?estatus=Pendiente`
   - historial/autorizadas: filtro por estatus o vista equivalente
   - detalle: `GET /api/v1/minutas/{id}` y mostrar `fotoUrl`
   - autorizar/rechazar: `PATCH /api/v1/minutas/{id}/estatus`
3. Usuarios:
   - listar: `GET /api/v1/usuarios`
   - crear: `POST /api/v1/usuarios` (sin contrasena en texto plano)
   - baja: `DELETE /api/v1/usuarios/{uid}`
4. Metricas: `GET /api/v1/metricas/resumen`.
5. Estados de carga, vacio y error visibles (no solo `alert`).
6. Quitar dependencia funcional de `db`/Firestore para estos datos. Si `firebase.js` queda, reducirlo
   a config de Auth.

**Verificacion**
```powershell
cd app/web
npm.cmd run lint
npm.cmd run build
```
Smoke manual: login gerente, listar pendientes, autorizar una minuta, ver metricas, crear y desactivar usuario de prueba.

**Criterio de salida:** el panel opera contra la API desplegada/local y no escribe Firestore directo.

**Evidencia:** capturas de bandeja, detalle con foto, metricas y usuarios; log de red mostrando `/api/v1/*`.

---

### WP30 — Deploy del web y smoke test end-to-end (0.5 dia) · C · revisor A

**Objetivo:** tener URL publica del panel para la demo.

**Tareas**
1. Desplegar `app/web` en Vercel o Firebase Hosting (una sola opcion, la que el equipo cierre).
2. Configurar `VITE_API_URL=https://sago-api.onrender.com/api/v1` y `VITE_FIREBASE_*` en el hosting.
3. Agregar el origen del deploy a `CORS_ORIGINS` en Render.
4. Revisar que la key web de Firebase quede restringida por dominio (Firebase console) y anotar el
   procedimiento; no pegar secretos en docs.
5. Smoke test productivo: login, listar, autorizar, metricas, logout.

**Criterio de salida:** URL publica del panel funcionando contra Render.

**Evidencia:** `docs/evidencias/fase-6/web-deploy.md` + URL + capturas.

---

### WP31 — GitHub Actions (1 dia) · A · revisor B

**Objetivo:** checks verdes y repetibles en PR.

**Tareas**
1. Crear `.github/workflows/android.yml`:
   - `actions/checkout`, JDK 17, Gradle cache
   - `./gradlew assembleDebug testDebugUnitTest lintDebug`
   - subir `app-debug.apk` como artifact
2. Crear `.github/workflows/backend.yml`:
   - Node 22 + cache npm
   - `npm ci`, `npm run typecheck`, `npm run typecheck:scripts`, `npm run build`, `npm test`
   - working-directory `backend`
3. Crear `.github/workflows/web.yml`:
   - Node 22 + cache npm
   - `npm ci`, `npm run lint`, `npm run build`
   - working-directory `app/web`
4. Disparadores: `pull_request` y `push` a ramas relevantes; evitar duplicar trabajo innecesario.
5. No meter secretos en YAML. Los deploy hooks son opcionales y solo si existen secretos.
6. Documentar como activar branch protection / required checks (captura si hay permisos).

**Verificacion local previa**
```powershell
# Android
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug

# Backend
cd backend; npm.cmd run typecheck; npm.cmd run typecheck:scripts; npm.cmd run build; npm.cmd test

# Web
cd app/web; npm.cmd run lint; npm.cmd run build
```

**Criterio de salida:** los 3 workflows existen y pasan en GitHub.

**Evidencia:** captura del PR con checks verdes + enlaces a runs.

---

### WP32 — Traducciones Android + selector de idioma (0.5-1 dia) · B · revisor A

**Objetivo:** ganar el extra de traducciones (parte del +3 CI/CD + traducciones).

**Tareas**
1. Auditar strings visibles hardcodeados en Kotlin/Compose y moverlos a `strings.xml`.
2. Crear `app/src/main/res/values-en/strings.xml` con todas las claves de `values/strings.xml`.
3. Crear `app/src/main/res/xml/locales_config.xml` con `es` y `en`.
4. Habilitar per-app language:
   - agregar dependencia/configuracion necesaria (`AppCompat` si se usa `AppCompatDelegate`);
   - ajustar `AndroidManifest.xml` (`android:localeConfig` y/o `AppLocalesMetadata`);
   - asegurar compatibilidad con el tema actual.
5. Agregar selector de idioma en una pantalla existente (Perfil/ajustes o accion en lista/bandeja):
   opciones Espanol / English; aplicar con `AppCompatDelegate.setApplicationLocales(...)`.
6. Verificar que el cambio se vea sin reinicio completo y que no rompa login/lista/detalle.

**Verificacion**
```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```
Smoke manual en emulador: cambiar ES->EN->ES.

**Criterio de salida:** la app cambia de idioma y no quedan textos clave hardcodeados.

**Evidencia:** `wp32-idioma-es.png`, `wp32-idioma-en.png`, nota de locale config.

---

### WP33 — Cierre, evidencias y checklist rubrica (0.5 dia) · C · revisor A+B

**Objetivo:** dejar Fase 6 demostrable.

**Tareas**
1. Crear `docs/evidencias/fase-6/README.md` con indice.
2. Guardar evidencias: web URL, login, bandeja, detalle foto, metricas, usuarios, workflows verdes,
   selector de idioma.
3. Actualizar `docs/EVIDENCIAS.md`, `docs/PLAN_CUMPLIMIENTO_RUBRICA.md` (estado real) y `AGENTS.md`
   si el estado del repo cambia.
4. Confirmar que no se commitearon `.env`, secretos, `node_modules/`, `dist/`, `build/`.
5. Hacer commit(s) por WP y push. Tag solo si el usuario lo pide.

**Criterio de salida:** Fase 6 trazable con evidencia real y checks verdes.

---

## 5. Orden, dependencias y calendario

```
F6.0 ──┬── WP27 (A) ──┬── WP28 (C) ── WP29 (C) ── WP30 (C) ──┐
       │             │                                        ├── WP33
       ├── WP31 (A) ─┴────────────────────────────────────────┤
       └── WP32 (B) ──────────────────────────────────────────┘
```

| Dia | A | B | C |
|---|---|---|---|
| 1 (manana) | WP27 CORS/env + revisar contrato | WP32 auditoria strings/locales | WP28 cliente API + auth web |
| 1 (tarde) | WP31 workflows backend/web/android | WP32 selector idioma + pruebas | WP29 migracion dashboard |
| 2 (manana) | Ajustes de CI/CORS | QA Android ES/EN + capturas | WP30 deploy web + smoke test |
| 2 (tarde) | Revisiones PR | Revisiones PR | WP33 evidencias/cierre |

Dependencias clave:
- WP28 depende de WP27 (CORS/URL base claras).
- WP29 depende de WP28.
- WP30 depende de WP29 y de CORS en Render.
- WP31 puede avanzar en paralelo desde el dia 1.
- WP32 es independiente del web.

---

## 6. Definition of Done (Fase 6)

Fase 6 se considera cerrada cuando:

- [ ] El web inicia sesion con Google y consume la API (sin Firestore directo para datos).
- [ ] El gerente puede ver pendientes, autorizar/rechazar, ver detalle/foto y consultar metricas.
- [ ] El gerente puede listar/crear/desactivar usuarios desde el web via API.
- [ ] El web esta desplegado en una URL publica y CORS permite ese origen.
- [ ] Existen workflows de Android, backend y web y corren en verde.
- [ ] Android tiene `values-en`, `locales_config.xml` y selector de idioma funcional.
- [ ] No hay secretos, `.env`, service accounts ni artefactos generados en git.
- [ ] `docs/evidencias/fase-6/` tiene capturas/logs reales.
- [ ] `docs/PLAN_CUMPLIMIENTO_RUBRICA.md` y `AGENTS.md` reflejan el estado real.

---

## 7. Riesgos y mitigaciones

| Riesgo | Impacto | Mitigacion |
|---|---|---|
| CORS bloquea el web desplegado | login/listados fallan | probar con origen local y productivo; `CORS_ORIGINS` explicito en Render |
| Token de Firebase web expira y el fetch falla en silencio | UX rota | centralizar refresh/getIdToken en `client.js`; manejar `401` |
| El web sigue usando Firestore por accidente | no cumple la fase | eliminar imports de `firebase/firestore` y buscar `collection(` / `onSnapshot(` antes de cerrar |
| AppCompat/locale rompe tema Compose | regresion Android | introducir AppCompat de forma minima, probar smoke y `lintDebug` |
| Workflows fallan por entorno Windows/Gradle | CI rojo | usar comandos estandar y JDK 17; validar local antes de subir |
| Restriccion de key Firebase web olvidada | riesgo de seguridad | documentar restriccion por dominio y no exponer keys nuevas |
| PRs grandes mezclan web+ci+i18n | revision dificil | un PR por WP, commits pequenos |

---

## 8. Evidencias esperadas

Crear `docs/evidencias/fase-6/` con:

```text
docs/evidencias/fase-6/
  README.md
  web-login.png
  web-bandeja.png
  web-detalle-foto.png
  web-metricas.png
  web-usuarios.png
  web-network-api.png
  web-deploy.md
  ci-android.png
  ci-backend.png
  ci-web.png
  wp32-idioma-es.png
  wp32-idioma-en.png
```

Tambien conservar:
- URL publica del web.
- URL/ID de runs de GitHub Actions.
- nota de `CORS_ORIGINS` y dominios autorizados (sin secretos).

---

## 9. Checklist de cierre rapido

Antes de dar Fase 6 por terminada:

```powershell
# Android
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug

# Backend
cd backend
npm.cmd run typecheck
npm.cmd run typecheck:scripts
npm.cmd run build
npm.cmd test

# Web
cd ..\app\web
npm.cmd run lint
npm.cmd run build
```

Y validar manualmente:
- login gerente en web;
- autorizar una minuta desde web;
- ver foto y metricas;
- crear/desactivar usuario de prueba;
- cambiar idioma en Android a ingles y volver a espanol.
