import { apiRequest } from "./client";

export async function listarUsuarios() {
  const data = await apiRequest("/usuarios", { method: "GET" });
  return data.usuarios || [];
}

export async function crearUsuario(payload) {
  const data = await apiRequest("/usuarios", { method: "POST", body: payload });
  return data.usuario;
}

export async function desactivarUsuario(uid) {
  const data = await apiRequest(`/usuarios/${encodeURIComponent(uid)}`, { method: "DELETE" });
  return data.usuario;
}
