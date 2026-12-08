# Fase 6 — evidencias

Estado: panel web contra la API en vivo, GPS en la app Android, idioma español/inglés y workflows de CI escritos. Pendientes: ejecutar CI en GitHub (WP29), protección de ramas y PRs (WP31), y el dominio del panel en CORS.

## Índice

| Archivo | Qué demuestra |
|---|---|
| `wp27-login.md` | Login real con Google como gerente y sesión restaurada tras recargar |
| `wp27-grep.txt` | Sin Firestore ni claves `AIza` en el código del panel; lint y build verdes |
| `wp28-panel.md` | Pantallas del panel, endpoint que usa cada una y estados de error |
| `wp28-aprobar.md` | Validación y rechazo de minutas desde el panel (`PATCH /estatus`) |
| `wp28-bandeja.jpeg` | Bandeja «Todas las Minutas» con conteos reales |
| `wp28-detalle-gps.jpeg` | Detalle de minuta con ubicación GPS y mapa |
| `wp28-reporte-ia.jpeg` | Generador de reportes con diagnóstico IA del servidor |
| `wp28-usuarios.jpeg`, `wp28-clientes.jpeg` | Catálogos de personal y clientes contra la API |
| `reporte-pdf.pdf` | PDF generado desde el panel (31 registros, diagnóstico IA, anexo) |
| `reporte.csv` | CSV exportado desde el panel (31 registros) |
| `deploy-verificacion.txt` | `/health`, `/openapi.json`, CORS desde `localhost:5173` y `401` sin token |
| `wp30-i18n.md`, `wp30-persistencia.txt` | Idioma español/inglés: selector, cambio sin reiniciar y persistencia tras `force-stop` |
| `wp30-es.png`, `wp30-en.png` | Login en español y en inglés (emulador) |
| `login-credential-manager.md`, `login-telefono-selector.png` | Causa y arreglo del error `Failed to launch the selector UI`; selector de Google en un teléfono físico |
| `tests.txt` | Salida de Android (unitarios, lint, instrumentados), backend y web |
| `../offline/` | Arranque sin red con sesión guardada, catálogo de clientes cacheado y minuta creada offline (`README.md`, `verificacion-manual.txt`, capturas) |

## Comandos de reproducción

```powershell
# Android (JAVA_HOME = Android Studio JBR)
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
.\gradlew.bat connectedDebugAndroidTest

# GPS del emulador (el AVD no entrega fixes con `adb emu geo fix`)
adb shell appops set com.sago.minutas android:fine_location foreground
adb shell cmd location providers add-test-provider gps --requiresSatellite
adb shell cmd location providers set-test-provider-enabled gps true
adb shell cmd location providers set-test-provider-location gps --location 25.54389,-103.40123

# Panel web
cd app/web
npm run dev          # http://localhost:5173, con .env.local apuntando a Render
npm run lint
npm run build
```

## Desviaciones y limitaciones honestas

- **GPS en la suite completa:** `ProveedorUbicacionTest` se omite (`assumeNotNull`) cuando corre junto al resto de la suite, porque el punto simulado no llega dentro de esa ventana. Ejecutado solo, con el punto inyectado, pasa 2/2 y obtiene la coordenada esperada.
- **Permiso en Android 37:** la ubicación se rechaza si la app está en segundo plano; el test trae `MainActivity` al frente antes de pedir el fix.
- **Login de Google:** el popup requirió intervención humana. El resto de las pruebas del panel se hizo sobre esa sesión real.
- **CORS:** Render solo permite `http://localhost:5173`. Para desplegar el panel hay que añadir su dominio real.
- **Rotación de la API key web:** no se hizo porque requiere la consola de Google Cloud.
- **Primer login offline:** imposible por diseño (Google Credential Manager + Firebase exigen
  red). El arranque sin red solo funciona con una sesión ya guardada; ver `../offline/`.
- **Eliminar:** la API no borra minutas ni usuarios físicamente. El panel usa baja lógica y «Rechazar».
