import { Router } from "express";
import type { RequestHandler } from "express";
import { requireRole, requiereAuth } from "../middlewares/auth";
import type { RolUsuario } from "../usuarios/usuario.types";
import { metricasController, type MetricasController } from "./metricas.controller";

export interface DependenciasRutasMetricas {
  requiereAuth: RequestHandler;
  requireRol: (...roles: RolUsuario[]) => RequestHandler;
  controller: MetricasController;
}

/** Router fabricable: los tests inyectan auth/roles sin Firebase. */
export function crearMetricasRouter({
  requiereAuth: autenticar,
  requireRol: exigirRol,
  controller,
}: DependenciasRutasMetricas): Router {
  const router = Router();

  router.use(autenticar); // 401 para todo el modulo

  router.get("/resumen", exigirRol("gerente"), controller.resumen); // 403 operador

  return router;
}

export const metricasRouter = crearMetricasRouter({
  requiereAuth,
  requireRol: requireRole,
  controller: metricasController,
});