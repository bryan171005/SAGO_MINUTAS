# Login con Google: "Failed to launch the selector UI"

## Causa

Credential Manager muestra el selector de cuentas dentro de una ventana. Para eso necesita una
`Activity`. `CredentialManagerGoogleSignInDataSource` le pasaba el `ApplicationContext` de Hilt, así
que el selector no podía abrirse y Android devolvía ese error.

## Solución

La `Activity` viaja desde la pantalla hasta el data source:

- `LoginScreen`: `LocalActivity.current`. El botón solo se habilita cuando existe una `Activity`.
- `LoginViewModel.onGoogleClick(actividad)` → `LoginUseCase.invoke(actividad)` →
  `GoogleSignInDataSource.signIn(actividad)`.
- `CredentialManagerGoogleSignInDataSource`: `credentialManager.getCredential(actividad, request)`.

Las pruebas unitarias usan `testActividad()` (un `mockk` de `Activity`); se añadió `mockk` como
dependencia de prueba.

## Verificación

- `testDebugUnitTest`: 73 pruebas, 0 fallos. `assembleDebug` y `lintDebug` pasan.
- Teléfono Samsung SM-A528B (Android 13) con `adb`: al pulsar «Continuar con Google» se abre
  `AssistedSignInActivity` (selector de Google) y el log no muestra el error. Después el teléfono
  muestra la «Bandeja de autorización» de gerente, así que el inicio de sesión llegó a la API.
