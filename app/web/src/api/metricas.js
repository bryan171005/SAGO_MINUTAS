import { apiRequest } from "./client";

/** GET /metricas/resumen ya devuelve el objeto plano (no viene envuelto). */
export async function obtenerResumenMetricas() {
  return apiRequest("/metricas/resumen", { method: "GET" });
}
