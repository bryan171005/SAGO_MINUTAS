import { signInWithPopup, signOut } from "firebase/auth";
import { auth, googleProvider } from "../firebase";
import { apiRequest } from "./client";

/**
 * Login real del panel: popup de Google -> ID token de Firebase ->
 * POST /auth/google. La API decide el rol con Firestore/ADMIN_EMAILS.
 */
export async function loginConGoogle() {
  const credencial = await signInWithPopup(auth, googleProvider);
  const idToken = await credencial.user.getIdToken();
  const data = await apiRequest("/auth/google", {
    method: "POST",
    auth: false,
    body: { idToken },
  });
  return data.usuario;
}

export async function obtenerMiPerfil() {
  const data = await apiRequest("/auth/me", { method: "GET" });
  return data.usuario;
}

export async function cerrarSesionFirebase() {
  await signOut(auth);
}
