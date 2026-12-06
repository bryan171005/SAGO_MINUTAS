# WP27 — Login del panel con Google (gerente)

Fecha: 2026-12-05 (hora local del equipo).
Entorno: `app/web` en `http://localhost:5173` apuntando a `https://sago-api.onrender.com/api/v1` (`0.5.0-fase5`).

## Pasos verificados

1. El panel muestra «Continuar con Google» (`App.jsx`).
2. Al pulsarlo se abre el popup de Firebase Auth (`loginConGoogle`).
3. Se inicia sesión con `hugoponcegonzalez50@gmail.com`, que en Firestore tiene `rol: gerente`.
4. El panel envía el ID token a `POST /auth/google` (flujo de `App.jsx`).
5. El panel entra a «Todas las Minutas» con el correo del gerente en el encabezado. Las llamadas HTTP individuales no se capturaron; la comprobación es visual y de datos cargados.
6. Tras recargar la página (`reload`), la sesión se conserva y los conteos se vuelven a cargar desde la API.

## Resultado

| Paso | Resultado |
|---|---|
| Login Google | Completado con cuenta gerente |
| `/auth/google` | Sesión iniciada y bandeja cargada con datos reales (llamadas individuales no capturadas) |
| Guardia de rol | Solo `gerente` entra al panel |
| Recarga | Sesión conservada; 31 minutas, 17 pendientes, 13 autorizadas, 1 rechazada |
| Consola | Sin errores (`console error`) |

Evidencia visual: `wp28-bandeja.jpeg` (muestra el correo del gerente en el encabezado).

Nota: no se capturó una pantalla del popup de Google porque contiene credenciales.
