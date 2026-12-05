import { apiRequest } from "./client";

export async function obtenerResumenMetricas() {
  const data = await apiRequest("/metricas/resumen", { method: "GET" });
  return data.resumen;
}
