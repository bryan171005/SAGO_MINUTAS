import { apiRequest } from "./client";

const LIMITE_MAXIMO = 100;

export async function listarMinutas(params = {}) {
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === null || value === "") continue;
    query.set(key, String(value));
  }
  const suffix = query.toString() ? `?${query.toString()}` : "";
  return apiRequest(`/minutas${suffix}`, { method: "GET" });
}

/**
 * La API pagina de 100 en 100. El panel necesita el historial completo para
 * filtrar en cliente y generar el PDF, asi que recorre las paginas.
 */
export async function listarTodasLasMinutas(params = {}) {
  const acumuladas = [];
  let page = 1;
  let totalPages = 1;

  do {
    const data = await listarMinutas({ ...params, page, limit: LIMITE_MAXIMO });
    acumuladas.push(...(data.items || []));
    totalPages = Math.max(1, Number(data.meta?.totalPages) || 1);
    page += 1;
  } while (page <= totalPages);

  return acumuladas;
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

/**
 * IA del lado servidor: la API llama a Gemini y persiste `resumenIA`.
 * El navegador nunca ve una clave de Gemini.
 */
export async function generarResumenMinuta(id, { forzar = false } = {}) {
  const data = await apiRequest(`/minutas/${encodeURIComponent(id)}/resumen`, {
    method: "POST",
    body: { forzar: Boolean(forzar) },
  });
  return data.minuta;
}

export async function eliminarMinuta(id) {
  const data = await apiRequest(`/minutas/${encodeURIComponent(id)}`, {
    method: "DELETE",
  });
  return data.minuta;
}
