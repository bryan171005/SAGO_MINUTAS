import { apiRequest } from "./client";

export async function listarMinutas(params = {}) {
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === null || value === "") continue;
    query.set(key, String(value));
  }
  const suffix = query.toString() ? `?${query.toString()}` : "";
  const data = await apiRequest(`/minutas${suffix}`, { method: "GET" });
  return data;
}

export async function obtenerMinuta(id) {
  const data = await apiRequest(`/minutas/${encodeURIComponent(id)}`, { method: "GET" });
  return data.minuta;
}

export async function cambiarEstatusMinuta(id, estatus) {
  const data = await apiRequest(`/minutas/${encodeURIComponent(id)}/estatus`, {
    method: "PATCH",
    body: { estatus },
  });
  return data.minuta;
}
