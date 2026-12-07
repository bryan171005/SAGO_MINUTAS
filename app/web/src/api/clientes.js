import { apiRequest } from "./client";

export async function listarClientes() {
  const data = await apiRequest("/clientes", { method: "GET" });
  return data.clientes || [];
}

export async function crearCliente(payload) {
  const data = await apiRequest("/clientes", { method: "POST", body: payload });
  return data.cliente;
}

export async function actualizarCliente(id, payload) {
  const data = await apiRequest(`/clientes/${encodeURIComponent(id)}`, {
    method: "PATCH",
    body: payload,
  });
  return data.cliente;
}

/** Baja logica: la API marca `activo: false`, no borra el documento. */
export async function desactivarCliente(id) {
  const data = await apiRequest(`/clientes/${encodeURIComponent(id)}`, { method: "DELETE" });
  return data.cliente;
}
