# Evidencias — Fase 6 (WP27+)

## WP27 — Contrato de consumo web + CORS/config

- **Fecha:** 2026-12-05
- **Rama:** `sagochapu`
- **Objetivo:** dejar listo el contrato/config para que el panel web consuma la API REST sin parches.

### Cambios realizados

- Se agregó `app/web/.env.example` con:
  - `VITE_API_URL` (base de la API, incluye `/api/v1`).
  - Variables `VITE_FIREBASE_*` para Auth web (Google Sign-In en WP28).
- Se verificó que CORS ya es configurable por entorno:
  - `backend/src/config/env.ts` lee `CORS_ORIGINS` (lista separada por comas, default `http://localhost:5173,http://localhost:3000`).
  - `backend/src/config/cors.ts` permite solo orígenes explícitos, responde sin cabeceras CORS a orígenes no permitidos y no usa `*`.
  - `backend/.env.example` ya documenta `CORS_ORIGINS`.
- Se verificó que `backend/render.yaml` expone `CORS_ORIGINS` como variable de entorno (actualmente `http://localhost:5173`).

### Configuracion requerida para despliegue web (sin secretos)

En Render (`sago-api` > Environment), ajustar `CORS_ORIGINS` para incluir el origen real del web desplegado, por ejemplo:

```text
CORS_ORIGINS=http://localhost:5173,https://<tu-app>.vercel.app
```

Notas:
- No commitear secretos ni URLs privadas sensibles.
- No usar `*` en CORS.
- Las claves Firebase web son publicas por diseno, pero deben restringirse por dominio en Firebase/Google Cloud Console.
- El backend no requiere cambios de contrato para el panel: ya expone auth, minutas, clientes, usuarios, metricas y eventos (OpenAPI `0.5.0-fase5`).

### Verificacion

Ver salida de `npm.cmd run typecheck`, `npm.cmd run build` y `npm.cmd test` en `backend/` (WP27).
