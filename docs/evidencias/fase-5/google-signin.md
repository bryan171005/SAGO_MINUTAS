# Fase 5 — Google Sign-In (WP24)

**Fecha de esta verificación:** 2026-12-04 (hora local de la máquina).
**Dispositivo:** emulador `Pixel_10` (API 37, `emulator-5554`).
**App:** `com.sago.minutas` debug (`app-debug.apk`, HEAD `fb320`).
**API:** `https://sago-api.onrender.com/api/v1/`, que sigue en `0.3.0-fase2` (Fase 4).
**Rama:** `CopiaHugo`.

Objetivo: cerrar la parte de **Google Sign-In** del criterio *Servicios 3rd Party* con evidencia
fechada y repetible, sin rehacer el desarrollo (ya existía desde Fase 3).

---

## 1. Registro del SHA-1 de debug (procedimiento)

Cada integrante registra **su** SHA-1 de debug en la app Android de Firebase; sin eso Credential
Manager no entrega el ID token en ese equipo.

```powershell
keytool -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" `
  -alias androiddebugkey -storepass android -keypass android
```

En Firebase → *Configuración del proyecto* → *Tus apps* → app Android
`com.sago.minutas` (`1:672807690917:android:d3ca2ef77f4cd0f38c234c`) → *Agregar huella digital*.
Se pega el **SHA-1** (y opcionalmente el SHA-256) y se descarga de nuevo `google-services.json`.

- SHA-1 de esta máquina: `371bd227…` (registrado el 2026-12-01).
- SHA-256 de esta máquina: `ac25cfe0…`.
- El `googleWebClientId` sigue siendo configurable por Gradle (`-PgoogleWebClientId=...`); el valor
  real está en `gradle.properties` porque un OAuth Web Client ID es un identificador público, no un
  secreto.

`app/google-services.json` no contiene claves privadas: solo `project_id`, `api_key` pública de
Firebase, IDs de app y clientes OAuth. No hay service accounts ni tokens en el repo.

---

## 2. Flujo verificado en runtime

### 2.1 Login real → `POST /auth/google` `200`

Se instaló el APK (`adb install -r`), se abrió la app y se pulsó **Continuar con Google**; el
selector de Credential Manager mostró la cuenta `hugoponcegonzalez50@gmail.com`. Tras **Continue**,
el interceptor de OkHttp registró (filtrado, sin cabeceras ni tokens):

```
--> POST https://sago-api.onrender.com/api/v1/auth/google
<-- 200 https://sago-api.onrender.com/api/v1/auth/google (3227ms)
<-- END HTTP (253-byte body)
--> GET  https://sago-api.onrender.com/api/v1/minutas?page=1&limit=20&estatus=Pendiente
<-- 200  https://sago-api.onrender.com/api/v1/minutas?... (594ms)
<-- END HTTP (9388-byte body)
```

La app entró como **gerente** en la bandeja «Bandeja de autorización» (captura
`wp24-02-bandeja-gerente.png`). Sesión guardada: `files/datastore/sago_session.preferences_pb`,
**1328 bytes**.

### 2.2 Sesión restaurada → `GET /auth/me` `200`

`am force-stop` + reapertura, sin volver a elegir cuenta:

```
--> GET https://sago-api.onrender.com/api/v1/auth/me
<-- 200 https://sago-api.onrender.com/api/v1/auth/me (1168ms)
<-- END HTTP (253-byte body)
```

La app abrió directo en la bandeja (`wp24-03-sesion-restaurada.png`). El token viaja en
`Authorization`, que se mantiene **redactado** en estas evidencias.

### 2.3 Token inválido → `401` y sesión limpiada

Con la app detenida se invalidó la firma del ID token dentro de DataStore (se sobrescribieron los
342 bytes de la firma con `A`, conservando tamaño y estructura) y se borró el usuario persistido de
Firebase Auth (`shared_prefs/com.google.firebase.auth.api.Store.…xml`). Sin `currentUser`,
`refresh()` devuelve `null` y no hay reintento posible.

```
--> GET https://sago-api.onrender.com/api/v1/auth/me
<-- 401 https://sago-api.onrender.com/api/v1/auth/me (1344ms)
<-- END HTTP (71-byte body)
```

Una sola petición, sin bucle ni crash: la app limpió la sesión y volvió al login
(`wp24-04-401-pantalla.png`). DataStore pasó de **1328 a 0 bytes**.

### 2.4 Logout → DataStore vacío y vuelta al login

Se inició sesión de nuevo (`POST /auth/google` `200`, 678 ms), se bajó hasta el final de la bandeja,
se pulsó **Cerrar sesión** y se comprobó:

```
$ adb shell run-as com.sago.minutas ls -l files/datastore
-rw------- 1 u0_a234 u0_a234 0 2026-12-04 14:37 sago_session.preferences_pb
```

No se registró ninguna petición al backend y la app volvió al login
(`wp24-05-logout.png`). El estado final del emulador es **sin sesión**, con la app instalada.

---

## 3. Capturas

| Archivo | Qué muestra |
|---|---|
| `wp24-01-login.png` | Pantalla de login con «Continuar con Google» |
| `wp24-02-bandeja-gerente.png` | Bandeja de autorización tras el `200` de `/auth/google` |
| `wp24-03-sesion-restaurada.png` | Reapertura sin elegir cuenta (`/auth/me` `200`) |
| `wp24-04-401-pantalla.png` | Vuelta al login tras el `401`, sin crash |
| `wp24-05-logout.png` | Vuelta al login tras «Cerrar sesión» |

Los logs filtrados usados como evidencia están en `wp24-logcat.txt`. No contienen `Authorization`,
`eyJ…`, cuerpos con tokens ni `logcat` crudo.

---

## 4. Lo que **no** se repitió (y por qué)

| Punto del plan | Estado | Motivo |
|---|---|---|
| `403` de usuario `activo: false` | **No repetido en runtime** | Requiere editar `usuarios/{uid}.activo` en Firestore y **no existe endpoint para reactivar**; desactivar la única cuenta real de pruebas dejaría el entorno inservible. Está cubierto por `backend/tests/auth.test.ts` (login, `/auth/me` y rol gerente inactivo, 403 `Usuario inactivo`) y el cliente traduce `403` en `core/ui/MensajeError.kt`. |
| `403` de rol insuficiente (operador) | **Ya verificado en Fase 3** | `docs/evidencias/fase-3/a3-operador-runtime.txt`: `PATCH /estatus` con token de operador → `403 FORBIDDEN` y estatus sin cambios. |
| Login con otra cuenta | No aplica | El emulador solo tiene la cuenta `hugoponcegonzalez50@gmail.com`. |

> **Desviación anotada:** `connectedDebugAndroidTest` desinstala la app al terminar. Eso borró la
> base Room del emulador (incluida la fila sembrada de WP23) y obligó a reinstalar el APK. No se
> usó la app como almacén de evidencias: las capturas y los logs se copiaron fuera antes.

---

## 5. Evidencia previa de Fase 3

- `docs/evidencias/fase-3/login-real-google.txt`: login real, sesión en DataStore (1328 bytes),
  `/auth/me` `200` tras `force-stop`.
- `docs/evidencias/fase-3/logout.txt`: logout y DataStore de 1328 a 0 bytes.
- `docs/evidencias/fase-3/401.txt`: token invalidado → `401`, sesión limpiada, sin crash.
- `docs/evidencias/fase-3/a3-operador-runtime.txt`: operador y `403` por rol.

WP24 no repite el desarrollo: repite el flujo en runtime, lo fecha y lo deja reproducible.
