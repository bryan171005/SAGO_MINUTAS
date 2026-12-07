import { Router } from "express";
import type { RequestHandler } from "express";
import { requireRole, requiereAuth } from "../middlewares/auth";
import type { RolUsuario } from "../usuarios/usuario.types";
import { eventosController, type EventosController } from "./eventos.controller";

export interface DependenciasRutasEventos {
  requiereAuth: RequestHandler;
  requireRol: (...roles: RolUsuario[]) => RequestHandler;
  controller: EventosController;
}

/** Router fabricable: los tests inyectan auth/roles sin Firebase. */
export function crearEventosRouter({
  requiereAuth: autenticar,
  requireRol: exigirRol,
  controller,
}: DependenciasRutasEventos): Router {
  const router = Router();

  router.use(autenticar);
  router.get("/", exigirRol("gerente"), controller.listar); // 403 operador

  return router;
}

export const eventosRouter = crearEventosRouter({
  requiereAuth,
  requireRol: requireRole,
  controller: eventosController,
});
