# Evidencias - Fase 6 (WP27+)

## WP27 - Contrato de consumo web + CORS/config

- **Fecha:** 2026-12-05
- **Rama:** `sagochapu`
- **Objetivo:** dejar listo el contrato/config para que el panel web consuma la API REST sin parches.

### Cambios realizados

- Se agrego `app/web/.env.example` con:
  - `VITE_API_URL` (base de la API, incluye `/api/v1`, sin slash final).
  - Variables `VITE_FIREBASE_*` para Auth web (Google Sign-In en WP28), con la config publica del proyecto ya presente en `app/web/src/firebase.js`.
- Se verifico que CORS ya es configurable por entorno:
  - `backend/src/config/env.ts` lee `CORS_ORIGINS` (lista separada por comas, default `http://localhost:5173,http://localhost:3000`).
  - `backend/src/config/cors.ts` permite solo origenes explicitos, responde sin cabeceras CORS a origenes no permitidos y no usa `*`.
  - `backend/.env.example` ya documenta `CORS_ORIGINS`.
- Se verifico que `backend/render.yaml` expone `CORS_ORIGINS` como variable de entorno (actualmente `http://localhost:5173`).

### Configuracion requerida para despliegue web (sin secretos)

En Render (`sago-api` > Environment), ajustar `CORS_ORIGINS` para incluir el origen real del web desplegado, por ejemplo:

```text
CORS_ORIGINS=http://localhost:5173,https://<tu-app>.vercel.app
```

Notas:
- No commitear secretos ni URLs privadas sensibles.
- No usar `*` en CORS.
- Las claves Firebase web son publicas por diseno (identificadores de cliente), pero deben restringirse por dominio en Firebase/Google Cloud Console.
- El backend no requiere cambios de contrato para el panel: ya expone auth, minutas, clientes, usuarios, metricas y eventos (OpenAPI `0.5.0-fase5`).

### Verificacion

- `cd backend; npm.cmd run typecheck` OK
- `cd backend; npm.cmd run build` OK
- `cd backend; npm.cmd test` OK (7 archivos, 138/138 tests)

## WP28 - Cliente API y auth Google en web

- **Fecha:** 2026-12-05
- **Rama:** `sagochapu`
- **Objetivo:** reemplazar el login falso por sesion real de gerente usando Firebase Auth web + API SAGO.

### Cambios realizados

- Se creo `app/web/src/api/client.js`:
  - base URL desde `VITE_API_URL` (default `http://localhost:3000/api/v1`);
  - inyeccion de `Authorization: Bearer <idToken>` via proveedor de token;
  - manejo de errores de red/HTTP (`ApiError`) y mensajes claros para `401/403/5xx`;
  - callback global para `401` (cierra sesion local).
- Se crearon modulos API: `app/web/src/api/auth.js`, `minutas.js`, `usuarios.js`, `metricas.js`.
- `app/web/src/firebase.js` ahora exporta `auth` y `googleProvider` (Firebase Auth web) y lee config desde `VITE_FIREBASE_*` con fallback al proyecto actual. `db` queda temporalmente por compatibilidad con `Dashboard.jsx` (se elimina en WP29).
- `app/web/src/App.jsx` ahora:
  - inicia sesion con Google (popup) y obtiene ID token;
  - llama `POST /api/v1/auth/google` y valida perfil con `GET /api/v1/auth/me`;
  - bloquea acceso si el rol no es `gerente` o la API responde `403`;
  - hace logout real (`signOut` + limpieza de estado);
  - muestra estados de carga/error.

### Verificacion

- `cd app/web; npm.cmd ci` OK (dependencias instaladas; quedan avisos npm audit/install-scripts).
- `cd app/web; npm.cmd run lint` OK.
- `cd app/web; npm.cmd run build` OK (exit code 0; Vite reporta warning de chunk grande preexistente/no bloqueante).

### Pendiente (WP29)

- Migrar `Dashboard.jsx` para consumir `/api/v1/*` y eliminar uso de Firestore directo (`db`, `onSnapshot`, etc.).
