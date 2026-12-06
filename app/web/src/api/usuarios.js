import { apiRequest } from "./client";

export async function listarUsuarios() {
  const data = await apiRequest("/usuarios", { method: "GET" });
  return data.usuarios || [];
}

/** `NuevoUsuario` exige nombre, email y rol; la API ya no maneja contrasenas. */
export async function crearUsuario(payload) {
  const data = await apiRequest("/usuarios", { method: "POST", body: payload });
  return data.usuario;
}

/** Baja logica: la API marca `activo: false`, no borra el documento. */
export async function desactivarUsuario(uid) {
  const data = await apiRequest(`/usuarios/${encodeURIComponent(uid)}`, { method: "DELETE" });
  return data.usuario;
}
