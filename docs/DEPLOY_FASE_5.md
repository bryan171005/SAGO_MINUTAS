# Cómo desplegar y verificar la Fase 5 en Render (guía paso a paso)

**Fecha:** 2026-12-04 (guía escrita antes del deploy; **resultado verificado al final**)
**Rama a desplegar:** `CopiaHugo` (punta `63be3` tras el cambio a `gemini-3.5-flash-lite`)
**Servicio:** `sago-api` en Render (Docker, plan free, `backend/render.yaml`)
**Estado de partida:** Render servía `0.3.0-fase2` y `/api/v1/eventos` respondía `404`.
**Estado actual:** Render sirve `0.5.0-fase5`; Gemini, RabbitMQ y newman verificados el 2026-12-04/05
(ver §11).
**Meta:** servir `0.5.0-fase5`, generar un resumen real con Gemini, ver un evento con
`origen: "rabbitmq"` y ejecutar newman. Al final se crea el tag `v0.5.0-fase5`.

> Regla de oro: **los secretos solo se pegan en Render, CloudAMQP y tu `.env` local**. Nunca en el
> repo, en un commit, en una captura ni en el chat. Los tokens de sesión caducan en ~1 hora.

---

## 0. Lo que necesitas tener a mano

| Cosa | Dónde se obtiene | Para qué |
|---|---|---|
| Cuenta de Render con acceso al servicio `sago-api` | Panel de Render | Variables y deploy |
| API key de Gemini | <https://aistudio.google.com/apikey> | `GEMINI_API_KEY` |
| Instancia de CloudAMQP (plan free) | <https://customer.cloudamqp.com/> | `RABBITMQ_URL` |
| Service account de Firebase (`*.json`, fuera del repo) | El mismo que usaste para `migrar:apply` | Minar tokens de prueba |
| Firebase CLI (`firebase-tools`) | `npm i -g firebase-tools` | Desplegar el índice `eventos` |
| `newman` | `npx newman --version` (se descarga solo) | QA de la colección |
| `backend/.env` local | `Copy-Item backend/.env.example backend/.env` | Alternativa: probar Gemini en local antes de Render |

Ruta de la service account: la que uses en `GOOGLE_APPLICATION_CREDENTIALS`. Si no la encuentras,
búscala fuera del repo (por ejemplo `%USERPROFILE%\firebase\sago-minutas-adminsdk.json`). **No la
copies dentro del proyecto.**

---

## 1. Obtener la API key de Gemini (5 min)

1. Entra a <https://aistudio.google.com/apikey> con la cuenta del proyecto.
2. **Create API key** → elige el proyecto de Google Cloud vinculado a `sago-minutas` (o crea uno).
3. Copia la clave (empieza por `AIza…`) a un lugar seguro; **no la pegues en el repo**.
4. Comprueba que el modelo `gemini-3.5-flash-lite` esté disponible para esa key. Si tu cuenta no lo
   tiene, cambia `GEMINI_MODEL` en Render por otro modelo válido; el código no asume ninguno más.
   Ojo: `gemini-2.5-flash` ya no está disponible para claves nuevas y responde `404`.

Prueba opcional en local (sin desplegar):

```powershell
cd backend
Copy-Item .env.example .env        # si aún no existe
# Edita backend/.env y pon GEMINI_API_KEY=... y EVENTOS_MODO=firestore
npm run dev
# En otra terminal: crea una minuta y pide el resumen (necesitas un token, §5)
```

Si ves `502 AI_UNAVAILABLE` en local, revisa la key y el modelo antes de tocar Render.

---

## 2. Crear la instancia de CloudAMQP (10 min)

1. Crea una cuenta en <https://customer.cloudamqp.com/> y una instancia **free** (plan
   *Little Lemur*, 1 MB de cola). Elige la región más cercana a Render (por ejemplo `us-east-1`).
2. Abre la instancia → pestaña **AMQP URL** (o *Details*). Copia la URL completa:
   `amqps://usuario:contraseña@host/vhost`.
   - Usa **`amqps://`** (TLS). Render free permite salida TLS; el puerto sin TLS puede estar
     bloqueado.
   - La URL contiene credenciales: es el secreto `RABBITMQ_URL`.
3. No crees exchange ni cola a mano: la app los declara (`sago.eventos` y
   `sago.minutas.eventos`, durables) al arrancar el consumidor.

---

## 3. Desplegar el índice compuesto de `eventos` (5 min + espera)

El endpoint `/eventos?tipo=…` usa un índice compuesto (`tipo` ASC, `createdAt` DESC). Está declarado
en `backend/firestore.indexes.json`:

```powershell
cd backend
firebase login                     # solo la primera vez
firebase use sago-minutas
firebase deploy --only firestore:indexes
```

Salida esperada: `✔ Deploy complete!`. Firestore tarda **de minutos a ~1 hora** en marcar el índice
como *Enabled*; hasta entonces, filtrar por `tipo` devuelve un error con un enlace para crearlo.

Alternativa sin CLI: consola de Firebase → Firestore → **Índices** → Crear índice compuesto:
colección `eventos`, campo `tipo` ASC + campo `createdAt` DESC, ámbito *Collection*.

Verifica en la consola que el índice aparece **Enabled** antes de la prueba de colas.

---

## 4. Configurar Render (10 min)

Entra al servicio `sago-api` → **Environment**.

### 4.1 Variables que ya existen (no las toques)

`FIREBASE_PROJECT_ID`, `FIREBASE_SERVICE_ACCOUNT_BASE64`, `FIREBASE_STORAGE_BUCKET`,
`ADMIN_EMAILS`, `NODE_ENV`, `CORS_ORIGINS`, `GEMINI_MODEL`, `GEMINI_TIMEOUT_MS`,
`RABBITMQ_EXCHANGE`, `RABBITMQ_QUEUE`, `SAGO_CONSUMER`.
Están en `render.yaml` o ya cargadas; el deploy de Fase 4 funciona con ellas.

### 4.2 Variables nuevas o que cambian

| Variable | Valor | Nota |
|---|---|---|
| `GEMINI_API_KEY` | `AIza…` del paso 1 | Secreto. `sync: false`, solo en Render |
| `RABBITMQ_URL` | `amqps://…` del paso 2 | Secreto. `sync: false`, solo en Render |
| `EVENTOS_MODO` | `rabbitmq` | **Cambia el valor actual `firestore`** |

`EVENTOS_MODO` tiene un `value` en `render.yaml`, y Render puede revertir los cambios hechos solo en
el panel la próxima vez que sincronice el blueprint. La forma estable es editar el archivo:

```yaml
# backend/render.yaml
      - key: EVENTOS_MODO
        value: rabbitmq
```

Commit y push a `CopiaHugo`. Si prefieres no tocar código, cámbialo en el panel y **no** ejecutes un
*Blueprint sync*; el deploy normal respeta el valor del panel.

> Si te equivocas y dejas `EVENTOS_MODO=firestore`, no se rompe nada: los eventos se guardan
> directamente en Firestore con `origen: "firestore"`. Pero no verás la cola en acción.

### 4.3 Desplegar

1. Render → `sago-api` → **Manual Deploy** → **Deploy latest commit** (o espera el auto-deploy del
   push).
2. Sigue los **Logs** hasta ver:
   ```
   SAGO API escuchando en el puerto 10000 (production)
   [eventos] consumidor escuchando "sago.minutas.eventos"
   ```
   El puerto lo inyecta Render; el `Dockerfile` ya expone `3000` y la app lee `PORT`.
3. Si el consumidor no aparece, revisa que `EVENTOS_MODO=rabbitmq`, `RABBITMQ_URL` no esté vacía y
   `SAGO_CONSUMER=on`. Los reintentos con backoff se ven como
   `[eventos] sin conexion al broker (…); reintento N en X ms`.

---

## 5. Verificar el deploy (5 min)

```powershell
$base = "https://sago-api.onrender.com"

# 1) Salud (la primera llamada puede tardar ~30-60 s si el plan free estaba dormido)
curl.exe -s -o NUL -w "health=%{http_code}`n" "$base/health"

# 2) Contrato: debe decir 0.5.0-fase5 y 14 paths
$spec = Invoke-RestMethod "$base/openapi.json"
"$($spec.info.version) paths=$($spec.paths.PSObject.Properties.Count)"

# 3) Rutas nuevas: 401 sin token (404 significaría que el deploy no llegó)
curl.exe -s -o NUL -w "resumen_sin_token=%{http_code}`n" -X POST "$base/api/v1/minutas/x/resumen"
curl.exe -s -o NUL -w "eventos_sin_token=%{http_code}`n" "$base/api/v1/eventos"

# 4) Swagger
curl.exe -s -o NUL -w "docs=%{http_code}`n" "$base/docs/"
```

Esperado: `health=200`, `0.5.0-fase5 paths=14`, `resumen_sin_token=401`,
`eventos_sin_token=401`, `docs=200`.

Guarda esta salida en `docs/evidencias/fase-5/deploy-verificacion.txt` (sin tokens).

---

## 6. Obtener tokens de prueba (10 min)

La API exige un **Firebase ID token** (no el token crudo de Google). Caduca en ~1 hora: genera los
tokens justo antes de probar. **No los guardes en archivos del repo ni en capturas.**

### 6.1 Método recomendado: custom token con la service account

Necesitas el UID de cada perfil, que es el **id del documento** en `usuarios` (consola de Firestore):
- `token` (gerente): el doc de `hugoponcegonzalez50@gmail.com` (rol `gerente`).
- `tokenOperador`: el doc de `bryan171005@gmail.com` (rol `operador`).

Crea un archivo temporal **dentro de `backend/`** para que Node resuelva `firebase-admin` (no lo
commitees: bórralo al terminar), por ejemplo `backend\token-dev.mjs`:

```js
import fs from "node:fs";
import { initializeApp, cert } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";

const [, , uid, apiKey] = process.argv;
const sa = JSON.parse(fs.readFileSync(process.env.GOOGLE_APPLICATION_CREDENTIALS, "utf8"));
initializeApp({ credential: cert(sa) });

const customToken = await getAuth().createCustomToken(uid);
const res = await fetch(
  `https://identitytoolkit.googleapis.com/v1/accounts:signInWithCustomToken?key=${apiKey}`,
  {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ token: customToken, returnSecureToken: true }),
  },
);
const json = await res.json();
if (!res.ok) {
  console.error(json.error?.message ?? res.status);
  process.exit(1);
}
console.log(json.idToken); // solo a stdout
```

`apiKey` es la **Web API key** del proyecto: el valor `current_key` dentro de
`app/google-services.json` (es pública, va en el APK). No es la API key de Gemini.

```powershell
cd C:\Curso Android\SAGO_MINUTAS\backend
$env:GOOGLE_APPLICATION_CREDENTIALS = "C:\ruta\fuera\del\repo\serviceAccount.json"
$apiKey = (Get-Content ..\app\google-services.json -Raw | ConvertFrom-Json).client[0].api_key[0].current_key

$env:TOKEN          = node .\token-dev.mjs "<UID_GERENTE>"  $apiKey
$env:TOKEN_OPERADOR = node .\token-dev.mjs "<UID_OPERADOR>" $apiKey
"gerente=$($env:TOKEN.Length) operador=$($env:TOKEN_OPERADOR.Length)"

Remove-Item .\token-dev.mjs   # no debe quedar en el repo
```

No imprimas el token completo; con la longitud basta para saber que llegó. `node` del backend ya
tiene `firebase-admin` en `node_modules`.

### 6.2 Alternativa: reutilizar el token de Google que envía la app

Si no tienes la service account a mano, en el emulador:

1. Abre la app y pulsa **Continuar con Google** (logueado como gerente).
2. Captura el cuerpo del `POST /auth/google` en el log de debug (el interceptor registra `BODY`;
   `Authorization` sigue redactado):
   ```powershell
   adb logcat -d | Select-String -Pattern "auth/google" -Context 0,8
   ```
3. Copia el `idToken` (token **de Google**, no de Firebase) y canjéalo:
   ```powershell
   curl.exe -s -X POST "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=$apiKey" `
     -H "Content-Type: application/json" `
     -d '{\"postBody\":\"id_token=<TOKEN_GOOGLE>&providerId=google.com\",\"requestUri\":\"http://localhost\",\"returnSecureToken\":true}'
   ```
   El campo `idToken` de la respuesta es el que usa la API.

Este método solo sirve para la cuenta que tengas en el emulador (gerente); el operador sigue
necesitando §6.1.

---

## 7. Probar los endpoints en vivo (10 min)

### 7.1 Resumen con Gemini

Crea una minuta de prueba (o usa una real) y pide el resumen. El cuerpo debe cumplir
`backend/src/minutas/minutas.schemas.ts`:

```powershell
$base = "https://sago-api.onrender.com"
$h = @{ Authorization = "Bearer $env:TOKEN"; "Content-Type" = "application/json" }

$minuta = Invoke-RestMethod -Method Post -Uri "$base/api/v1/minutas" -Headers $h -Body (@{
  cliente      = "Cliente demo Fase 5"
  vendedor     = "Hugo Ponce"
  fecha        = "2026-12-04"          # yyyy-mm-dd o dd/mm/yyyy
  hora         = "10:00"              # HH:mm o HH:mm:ss
  detalles     = "Se revisaron 4 llantas; se recomienda cambiar 2 en la proxima visita."
  actividades  = @{
    talachear         = $true
    semaforear        = $false
    recolectarDesecho = $false
    recolectarRenovado = $false
  }
} | ConvertTo-Json -Depth 4)

$id = $minuta.minuta.id
$resumen = Invoke-RestMethod -Method Post -Uri "$base/api/v1/minutas/$id/resumen" `
  -Headers $h -Body '{"forzar":false}' -ContentType "application/json"

$resumen.minuta.resumenIA
$resumen.minuta | ConvertTo-Json -Depth 8 | Set-Content -Encoding utf8 "docs\evidencias\fase-5\wp21-resumen.json"
```

Esperado: `200` y un párrafo en español de ≤ 90 palabras con `resumenIAAt` y `resumenIAModelo`
`gemini-3.5-flash-lite`. Si responde `502 AI_UNAVAILABLE`, mira la tabla de problemas (§10). Repite con
`{"forzar":true}` para comprobar que regenera.

> El JSON guardado contiene datos de la minuta, no tokens. Revisa que no haya cabeceras antes de
> commitearlo; no guardes la petición con `Authorization`.

### 7.2 Eventos por RabbitMQ

Al crear la minuta del punto anterior, el backend publicó `minuta.creada`. Autorízala para publicar
`minuta.autorizada`:

```powershell
Invoke-RestMethod -Method Patch -Uri "$base/api/v1/minutas/$id/estatus" -Headers $h `
  -Body '{"estatus":"Autorizado"}' -ContentType "application/json" | Out-Null

$eventos = Invoke-RestMethod -Uri "$base/api/v1/eventos?limit=5" -Headers $h
$eventos.items | Select-Object tipo, minutaId, origen, createdAt
$eventos | ConvertTo-Json -Depth 8 | Set-Content -Encoding utf8 "docs\evidencias\fase-5\wp22-eventos.json"
```

Esperado:

- `GET /eventos` `200` con `items` y `meta.limit`.
- Al menos un item con `minutaId` = `$id` y **`origen: "rabbitmq"`**.
- Prueba también el filtro: `GET /eventos?tipo=minuta.creada&limit=5` (usa el índice compuesto).

Si `origen` sale `"firestore"`, el productor no pudo publicar: revisa `RABBITMQ_URL` y los logs
(`[eventos] no se pudo publicar … se guarda en Firestore`).

### 7.3 Negativos con el operador

```powershell
$ho = @{ Authorization = "Bearer $env:TOKEN_OPERADOR" }
curl.exe -s -o NUL -w "eventos_operador=%{http_code}`n" -H "Authorization: Bearer $env:TOKEN_OPERADOR" "$base/api/v1/eventos?limit=5"
curl.exe -s -o NUL -w "usuarios_operador=%{http_code}`n" -H "Authorization: Bearer $env:TOKEN_OPERADOR" "$base/api/v1/usuarios"
```

Esperado: `403` y `403`. Guarda la salida en `wp22-eventos-403.txt` (sin la cabecera).

### 7.4 Captura de CloudAMQP

En el panel de CloudAMQP → **Queues** → `sago.minutas.eventos`: debe haber actividad (mensajes
publicados/consumidos) y el exchange `sago.eventos` con su binding `minuta.*`. Captura
`docs/evidencias/fase-5/wp22-cloudamqp.png`. Si la cola está en 0 mensajes es normal: el consumidor
hace `ack` al instante.

### 7.5 Prueba desde la app (opcional, cierra WP23)

Con el deploy arriba, instala el APK (`adb install -r app\build\outputs\apk\debug\app-debug.apk`),
inicia sesión, abre una minuta y pulsa **Generar resumen**. Debe aparecer el texto de Gemini.
Captura `wp23-resumen-real.png` y guarda el `GET /minutas/{id}` en `wp23-resumen.json`.

---

## 8. Ejecutar newman (10 min)

Desde la **raíz del repo** (los fixtures se resuelven con ruta relativa):

```powershell
$base = "https://sago-api.onrender.com"
curl.exe -s -o NUL -w "warmup=%{http_code}`n" "$base/health"   # despierta el plan free

npx newman run backend/postman/SAGO.postman_collection.json `
  --env-var baseUrl=$base `
  --env-var token=$env:TOKEN `
  --env-var tokenOperador=$env:TOKEN_OPERADOR `
  --reporters cli 2>&1 | Tee-Object -FilePath docs\evidencias\fase-5\newman.txt
```

La colección encadena variables: el primer `POST /minutas` guarda `minutaId`, el de clientes guarda
`clienteId` y el de usuarios `usuarioUid`. **No** pases `baseUrl` con `/api/v1`: la colección usa
`{{baseUrl}}/health` y `{{baseUrl}}/api/v1/...`.

Esperado: **29 requests, 0 fallos**. Antes de commitear `newman.txt`, comprueba que no contiene
tokens: newman no imprime cabeceras por defecto, pero si activaste `--verbose`, **bórralo**.

Si el resumen tarda y newman corta, sube el timeout en Postman (*Settings → Request timeout*) a
60000 ms y repite.

---

## 9. Cerrar la fase (5 min)

1. Añade a `docs/evidencias/fase-5/`:
   - `deploy-verificacion.txt`, `wp21-resumen.json`, `wp21-verificacion.txt`, `wp22-eventos.json`,
     `wp22-eventos-tipo.json`, `wp22-eventos-403.txt`, `newman.txt` y, si aplica,
     `wp23-resumen-real.png` / `wp23-resumen.json`.
   - `wp22-cloudamqp.png` solo si tienes acceso al panel de CloudAMQP; si no, la marca
     `origen: "rabbitmq"` en `/eventos` es la prueba válida y así debe documentarse.
2. Actualiza `tests.txt` (o añade `deploy-tests.txt`) con la corrida de newman y la versión servida.
3. Actualiza `docs/FASE_5_PLAN.md` §0, `docs/evidencias/fase-5/README.md` y
   `docs/PLAN_CUMPLIMIENTO_RUBRICA.md` §12: IA +3 y Colas +3 pasan a verificados.
4. Verifica que no hay secretos:
   ```powershell
   cd C:\Curso Android\SAGO_MINUTAS
   git status
   Select-String -Path docs\evidencias\fase-5\* -Pattern "eyJ|AIza|amqps://" -ErrorAction SilentlyContinue
   ```
5. Commit y push a `CopiaHugo`.
6. **Tag** (con confirmación del usuario):
   ```powershell
   git tag -a v0.5.0-fase5 -m "Fase 5: Google Sign-In, Gemini y colas verificados en produccion"
   git push origin v0.5.0-fase5
   ```

---

## 10. Problemas frecuentes

| Síntoma | Causa probable | Solución |
|---|---|---|
| `/openapi.json` sigue en `0.3.0-fase2` | El deploy no tomó la rama o falló el build | Revisa *Events/Logs*; `Manual Deploy` de `CopiaHugo`; confirma el commit desplegado |
| `/api/v1/eventos` → `404` | Deploy viejo | Igual que arriba; el path existe desde `0.5.0-fase5` |
| `502 AI_UNAVAILABLE` | Key ausente/inválida, modelo no disponible o timeout | Revisa `GEMINI_API_KEY`, `GEMINI_MODEL` y los logs del backend; sube `GEMINI_TIMEOUT_MS` a 30000. Si Google responde `404 NOT_FOUND`, el modelo está retirado: usa `gemini-3.5-flash-lite` |
| `[eventos] consumidor omitido` | `EVENTOS_MODO` o `RABBITMQ_URL` mal | Pon `rabbitmq`, pega la `amqps://…` completa y `SAGO_CONSUMER=on` |
| Eventos con `origen: "firestore"` | El productor no alcanzó el broker | URL/TLS incorrectos o instancia dormida; mira el log de publicación |
| `sin conexion al broker (…); reintento` | CloudAMQP caído o credenciales rotadas | Reinicia la instancia y actualiza `RABBITMQ_URL` |
| Error de índice al filtrar por `tipo` | Índice aún no *Enabled* | Espera o créalo en la consola (§3) |
| newman falla en el primer request | Plan free dormido | Calienta con `/health` y sube el timeout |
| `401` en todo | Token caducado (1 h) | Regenera los tokens (§6) |
| `403 Rol insuficiente` | Usaste el token de operador donde va el de gerente | Revisa qué variable va en cada request |

---

## 11. Checklist final

- [x] `GEMINI_API_KEY` cargada en Render (nunca en git).
- [x] `RABBITMQ_URL` cargada en Render y `EVENTOS_MODO=rabbitmq`.
- [x] Índice `eventos` desplegado y `READY`.
- [x] `/openapi.json` → `0.5.0-fase5` con 14 paths.
- [x] `POST …/resumen` → `200` con texto real (`gemini-3.5-flash-lite`, 39 palabras).
- [x] `GET /eventos` → `200` con `origen: "rabbitmq"`.
- [x] `GET /eventos` con operador → `403`.
- [x] newman 29/29 requests y 58/58 assertions sin fallos (`newman.txt`).
- [x] Evidencias guardadas sin tokens y `README.md` de la fase actualizado.
- [x] Commit + push a `CopiaHugo`.
- [x] Tag `v0.5.0-fase5` con confirmación del usuario. **Hecho:** tag anotado sobre `a708b`, empujado
  a `origin` el 2026-12-04.

### Resultado de la ejecución real (2026-12-04/05)

| Comprobación | Resultado | Evidencia |
|---|---|---|
| `/health`, `/docs/`, `/openapi.json` | `200`, `0.5.0-fase5`, 14 paths | `deploy-verificacion.txt` |
| `/resumen` sin token | `401` | `deploy-verificacion.txt` |
| `POST /minutas/{id}/resumen` (gerente) | `200` en 4.7 s, `gemini-3.5-flash-lite`, 39 palabras | `wp21-resumen.json`, `wp21-verificacion.txt` |
| Repetición con `forzar:false` | `200` en 0.36 s, mismo `resumenIAAt` (caché) | `wp21-verificacion.txt` |
| Índice `eventos` | `READY` | `deploy-verificacion.txt` |
| `GET /eventos` | `200` con `origen: "rabbitmq"` | `wp22-eventos.json` |
| `GET /eventos` y `/usuarios` con operador | `403` | `wp22-eventos-403.txt` |
| newman | 29/29 requests, 58/58 assertions, 15.1 s | `newman.txt` |

Desviaciones: `gemini-2.5-flash` respondió `404` por estar retirado (se migró a
`gemini-3.5-flash-lite`); el primer newman falló con `409` por un email fijo (ahora
`{{$randomEmail}}`); no hay captura de CloudAMQP ni prueba del resumen desde la app.
