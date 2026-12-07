# Fase 5 — Gemini: estado de WP20 y WP21

**Fecha de esta verificación:** 2026-12-04
**Rama:** `sagochapu`
**Alcance:** backend únicamente. La UI de la app es WP23 y todavía no existe.

## Qué se implementó

### WP20 — contrato, configuración y esqueleto de IA

| Archivo | Cambio |
|---|---|
| `backend/src/config/env.ts` | `GEMINI_API_KEY` (`""`), `GEMINI_MODEL` (`gemini-3.5-flash-lite` desde 2026-12-05; antes `gemini-2.5-flash`, ya retirado para claves nuevas), `GEMINI_TIMEOUT_MS` (`15000`) y las variables de colas para WP22. |
| `backend/src/config/gemini.ts` | Interfaz `GeneradorResumen`, entrada acotada sin PII, llamada REST `generateContent` con `fetch` nativo + `AbortController`, normalización/validación de la respuesta y `generadorGemini` lazy. |
| `backend/src/minutas/minuta.types.ts` | `Minuta` expone `resumenIA`, `resumenIAAt`, `resumenIAModelo`; `MinutasRepository.guardarResumenIA(...)`. |
| `backend/src/minutas/minuta.adapter.ts` | Lee los tres campos con compatibilidad (`null` en documentos viejos) y `serializarResumenIA(...)`. |
| `backend/src/minutas/minutas.repository.ts` | `guardarResumenIA` transaccional, mismo patrón que foto/estatus. |
| `backend/.env.example`, `backend/render.yaml` | Variables documentadas; `GEMINI_API_KEY` y `RABBITMQ_URL` con `sync: false`. |
| `backend/tests/gemini.test.ts` | Pruebas puras con `fetch` simulado: respuesta válida, respuesta vacía, timeout, key ausente y descarte de las partes de *thinking*. |

### WP21 — endpoint de resumen

| Archivo | Cambio |
|---|---|
| `backend/src/minutas/minutas.schemas.ts` | `esquemaResumirMinuta` (`{ forzar?: boolean }`, default `false`). |
| `backend/src/minutas/minutas.service.ts` | `resumir(id, { forzar })`: 404 si no existe, caché cuando ya hay `resumenIA`, generación + persistencia y `502 AI_UNAVAILABLE` sin filtrar la respuesta cruda de Google. |
| `backend/src/minutas/minutas.controller.ts` | Handler `resumir` → `200 { minuta }`. |
| `backend/src/minutas/minutas.routes.ts` | `POST /api/v1/minutas/:id/resumen` con `exigirRol("operador", "gerente")`. |
| `backend/src/middlewares/error.ts` | Código de error `AI_UNAVAILABLE`. |
| `backend/tests/minutas.test.ts` | 9 pruebas nuevas: 401, 400, éxito, caché, `forzar`, 404, fallo del generador, texto vacío y resumen previo. |
| `backend/openapi.yaml` | Versión final `0.5.0-fase5` (WP21 la dejó en `0.4.0-fase5`; WP22 añadió `/eventos`), path `/api/v1/minutas/{id}/resumen`, esquemas `ResumenRequest`/`ResumenResponse`, campos nuevos en `Minuta` y respuesta `502 AIUnavailable`. |
| `docs/evidencias/fase-2/api/openapi.json` | Regenerado desde `/openapi.json` (versión final `0.5.0-fase5`, 14 paths). |
| `backend/postman/SAGO.postman_collection.json` | Petición `POST /api/v1/minutas/{{minutaId}}/resumen` en la carpeta Minutas. |

## Verificación ejecutada

```powershell
cd backend
npm.cmd run typecheck        # OK
npm.cmd run typecheck:scripts # OK
npm.cmd run build            # OK
npm.cmd test                 # 6 archivos, 123 tests, 0 fallos
```

Pruebas específicas del endpoint (`wp21-tests.txt`): **9/9** en verde.
Generador Gemini (`wp20-tests.txt`): **6/6** en verde, incluido el descarte de partes de
*thinking* para que el razonamiento interno no se filtre al resumen.

Validación estructural de `openapi.yaml`: **134 `$ref`, 0 roto** (script local con `js-yaml`).

## Seguridad

- `GEMINI_API_KEY` solo se lee de variables de entorno del servidor; no se commitea, no se loguea y no viaja a la app.
- La entrada al modelo solo incluye cliente, vendedor, fecha, hora, actividades y notas; se excluyen `uid`, email y foto.
- Un fallo del proveedor se traduce a `502 AI_UNAVAILABLE` con mensaje genérico; la respuesta cruda de Google no se reenvía al cliente.
- La key no está configurada en este entorno local (`backend/.env` no existe), por lo que **no se hizo ninguna llamada real a Gemini**.

## Pendiente (no ejecutado, no inventado)

1. Cargar `GEMINI_API_KEY` en el `.env` local y en Render, y desplegar.
2. Ejecutar la llamada en vivo del plan:

   ```powershell
   curl.exe -X POST "https://sago-api.onrender.com/api/v1/minutas/<id>/resumen" `
     -H "Authorization: Bearer <token>" -H "Content-Type: application/json" -d "{\"forzar\":false}"
   ```

3. Guardar `docs/evidencias/fase-5/wp21-resumen.json` con la respuesta real saneada.
4. Capturas de la app: dependen de WP23 (botón «Generar resumen» en el detalle).

---

## Nota de estado al cierre de Fase 5 (2026-12-04)

Esta ficha es la evidencia **histórica** de WP20/WP21 y no se reescribe; solo se anotan los cambios
posteriores para que no induzca a error:

- La UI de WP23 **ya existe**: repositorio, GenerarResumenUseCase, MinutaDetailViewModel, tarjeta
  «Resumen IA» y Room v3. Ver `docs/evidencias/fase-5/wp23.md`.
- El total de tests del backend es **138** (7 archivos), no 123: se sumaron los de WP22 y WP23.
- `backend/.env` **sí existe** en esta máquina; desde el 2026-12-04 contiene la `GEMINI_API_KEY` real
  (gitignored y nunca impresa).
- `POST /api/v1/minutas/{id}/resumen` ya está en la colección Postman y el snapshot
  `docs/evidencias/fase-2/api/openapi.json` está regenerado en `0.5.0-fase5` (14 paths).
- Render **ya sirve `0.5.0-fase5`** desde el 2026-12-04 y la llamada real está hecha: `200` con
  `gemini-3.5-flash-lite`, 39 palabras y caché en 0.36 s (`wp21-resumen.json`,
  `wp21-verificacion.txt`). `gemini-2.5-flash` respondió `404` por estar retirado para claves nuevas.
- El resumen **desde la app** también está hecho: se generó y regeneró en `Pixel_10` contra Render y
  persistió tras `force-stop` (`wp23-resumen-real.png`, `wp23-resumen-real.txt`). No queda trabajo de
  backend ni de app para esta fase; la única desviación fue sembrar la sesión del AVD con un ID token
  real porque Credential Manager respondió «No credentials available».
