# WP28 — Pantallas del panel contra la API

| Pantalla | Endpoints | Notas |
|---|---|---|
| Todas las Minutas / Pendientes / Historial | `GET /minutas` (todas las páginas) | Conteos calculados en cliente; filtros por empresa y trabajador |
| Ver info (detalle) | `GET /minutas` ya cargadas | Foto `fotoUrl`, mapa OpenStreetMap con `latitud`/`longitud` y enlace a Google Maps |
| Validar / Rechazar | `PATCH /minutas/{id}/estatus` | Solo gerente; «Rechazar» sustituye a borrar |
| Resumen IA (reporte) | `POST /minutas/{id}/resumen` | Lo genera el servidor con Gemini; el navegador no tiene claves |
| Generar reporte PDF / CSV | Sin endpoint nuevo (datos ya cargados + resúmenes del servidor) | jsPDF en el navegador |
| Control de Clientes | `GET /clientes`, `POST /clientes`, `DELETE /clientes/{id}` | `DELETE` es baja lógica (`activo: false`) |
| Control de Usuarios | `GET /usuarios`, `POST /usuarios`, `DELETE /usuarios/{uid}` | Alta con nombre, email y rol; sin contraseña |

## Estados de error

- `401`: el manejador de la API limpia la sesión y vuelve al login.
- `403`: se muestra aviso de permisos.
- Errores de red o `5xx`: aviso en pantalla; los botones se deshabilitan mientras hay una operación en curso.
- Resumen IA no disponible (`502 AI_UNAVAILABLE`): el reporte se genera sin el análisis y lo indica.

## Verificación en vivo

- Bandeja: 31 minutas (`wp28-bandeja.jpeg`).
- Detalle con GPS: minuta de Setramex con coordenadas `37.42200, -122.08400` y mapa (`wp28-detalle-gps.jpeg`).
- Reporte con diagnóstico IA: 12 de 31 minutas con resumen del servidor (`wp28-reporte-ia.jpeg`, `reporte-pdf.pdf`).
- Usuarios y clientes: `wp28-usuarios.jpeg`, `wp28-clientes.jpeg`.
