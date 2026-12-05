# Fase 5 — Colas de eventos (WP22)

**Fecha de esta verificación:** 2026-12-04
**Rama:** `sagochapu`
**Alcance:** backend únicamente. La app Android no consume `/eventos` (eso no está en el plan).

## Qué se implementó

| Archivo | Cambio |
|---|---|
| `backend/package.json` | `amqplib@^2.4.3` (incluye sus propios tipos; `@types/amqplib` es un stub deprecado y no se instaló). |
| `backend/src/config/queue.ts` | Conexión lazy, exchange/cola durables `sago.eventos`/`sago.minutas.eventos`, binding `minuta.*`, `prefetch(1)`, publicación persistente con `messageId` determinista y confirmación. El productor nunca lanza: si RabbitMQ falla cae a Firestore. |
| `backend/src/eventos/evento.types.ts` | `TiposEvento` (`minuta.creada`, `minuta.autorizada`, `minuta.rechazada`), `Evento`, `PayloadEventoMinuta` (sin uid/email/foto), repositorio y productor inyectables. |
| `backend/src/eventos/evento.adapter.ts` | Normalización/validación de eventos y parseo del mensaje del broker. El `id` es `<tipo>:<minutaId>`, lo que hace idempotente una reentrega. |
| `backend/src/eventos/eventos.repository.ts` | Firestore `eventos/{id}` (`set` idempotente) y listado por `createdAt` descendente, con filtro por `tipo`. |
| `backend/src/eventos/eventos.consumer.ts` | Parsea, escribe y hace `ack`; un mensaje inválido se descarta con `nack` sin requeue; un fallo de escritura hace `nack` con requeue. Reconexión con backoff exponencial (1 s → 30 s) y cierre limpio. |
| `backend/src/eventos/eventos.service.ts` | Listado para la API (`{ items, meta: { limit } }`). |
| `backend/src/eventos/eventos.controller.ts`, `eventos.schemas.ts`, `eventos.routes.ts` | `GET /api/v1/eventos?limit=&tipo=` con `exigirRol("gerente")`; un operador recibe `403`. |
| `backend/src/minutas/minutas.service.ts` | Publica `minuta.creada` solo si `creada = true` (el `200` idempotente no duplica) y `minuta.autorizada`/`minuta.rechazada` solo tras una transición real desde `Pendiente`. |
| `backend/src/app.ts` | Registra `/api/v1/eventos`. |
| `backend/src/server.ts` | Arranca el consumidor si `SAGO_CONSUMER=on`, `EVENTOS_MODO=rabbitmq` y hay `RABBITMQ_URL`; lo detiene y cierra la conexión en `SIGTERM`/`SIGINT`. |
| `backend/openapi.yaml` | Versión `0.5.0-fase5`, tag `Eventos`, path `/api/v1/eventos` y esquemas `Evento`/`EventoPayload`/`ListaEventos`. |
| `backend/firestore.indexes.json` | Índice compuesto `eventos` (`tipo` ASC, `createdAt` DESC). |
| `backend/tests/eventos.test.ts` | 14 pruebas: normalización/origen, productor (mensaje persistente, fallback, URL vacía), consumidor (`ack`, `nack` inválido, `nack` con requeue) y `/eventos` (401, 403, orden, filtro, 400). |
| `backend/tests/minutas.test.ts` | Comprueba que crear publica un evento, que el `200` idempotente no publica y que autorizar/rechazar publica el evento correcto. |
| `backend/postman/SAGO.postman_collection.json` | Carpeta `Eventos` con `GET /api/v1/eventos?limit=5`. |

## Modos de operación

| Configuración | Comportamiento |
|---|---|
| `EVENTOS_MODO=firestore` (default local) | El productor escribe directo en `eventos/{id}` con `origen: "firestore"`. No hace falta broker. |
| `EVENTOS_MODO=rabbitmq` + `RABBITMQ_URL` | El productor publica en el exchange; el consumidor escribe en Firestore con `origen: "rabbitmq"`. Si el broker falla, el productor cae al modo Firestore. |
| `SAGO_CONSUMER=off` | No arranca el consumidor (útil si otro proceso consume la cola). |

## Verificación ejecutada

```powershell
cd backend
npm.cmd run typecheck        # OK
npm.cmd run typecheck:scripts # OK
npm.cmd run build            # OK
npm.cmd test                 # 7 archivos, 138 tests, 0 fallos
```

Pruebas de WP22 (`wp22-tests.txt`): **14/14** en verde.

Validación de `openapi.yaml`: **14 paths, 142 `$ref`, 0 roto**. Snapshot
`docs/evidencias/fase-2/api/openapi.json` regenerado (29 788 bytes, versión `0.5.0-fase5`).

## Seguridad

- `RABBITMQ_URL` solo se lee del entorno y **nunca** se registra en logs (contiene credenciales).
- El payload del evento no incluye `uid`, email, foto ni ubicación; solo cliente, vendedor, estatus,
  fecha y hora.
- El consumidor valida tipo, `minutaId` y payload antes de escribir; un mensaje malformado no se
  persiste y se descarta sin requeue.
- `/api/v1/eventos` exige token y rol `gerente`.

## Pendiente (no ejecutado, no inventado)

1. ~~Crear la instancia en CloudAMQP y cargar `RABBITMQ_URL` (y `EVENTOS_MODO=rabbitmq`) en Render.~~
   **Hecho el 2026-12-04** (configurado por el usuario en el panel de Render).
2. ~~Desplegar el índice compuesto de `eventos` en Firestore.~~ **Hecho:** estado `READY`.
3. ~~Verificar el flujo real con la API desplegada.~~ **Hecho el 2026-12-04:**
   - crear una minuta → **un** `minuta.creada`;
   - autorizarla → **un** `minuta.autorizada`;
   - `GET /api/v1/eventos?limit=5` con token de gerente devuelve `origen: "rabbitmq"`
     (`wp22-eventos.json`);
   - un operador recibe `403` (`wp22-eventos-403.txt`);
   - el índice ya no es cuello de botella (`wp22-eventos-tipo.json`).
4. Evidencias reales: `wp22-eventos.json` y `wp22-eventos-tipo.json` **sí** existen.
   `wp22-cloudamqp.png` **no** se pudo tomar (sin acceso al panel) y `wp22-consumer.log` no se capturó.

El entorno local de esta verificación no tenía `RABBITMQ_URL`; el flujo se comprobó contra Render, que
sí tiene el broker conectado. La marca `origen: "rabbitmq"` solo la escribe el consumidor, así que es
prueba suficiente de que el mensaje pasó por la cola.
