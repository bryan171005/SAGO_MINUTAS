# WP28 — Aprobar y rechazar desde el panel

Prueba en vivo sobre Render `0.5.0-fase5`, con sesión de gerente.

| Minuta | Estado antes | Acción en el panel | Estado después |
|---|---|---|---|
| `WP17 Offline C` (Fersa, 04/12/2026 09:15) | Pendiente | Validar | Autorizado (✓ Listo) |
| `WP17 Offline D` (Fersa, 04/12/2026 09:25) | Pendiente | Rechazar | Rechazado (✕ Rechazada) |

Ambas acciones llaman a `PATCH /api/v1/minutas/{id}/estatus` y el panel refleja el cambio con la respuesta de la API. Tras recargar, el estado se mantiene: `Por Autorizar` pasó de 19 a 17, `Autorizadas` de 12 a 13 y `Rechazadas` quedó en 1.

Pendiente: verificar en la app Android que la minuta aprobada aparece como autorizada (`GET /minutas` desde el dispositivo). No se hizo en esta sesión.
