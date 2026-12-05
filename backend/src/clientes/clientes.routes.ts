import { Router } from "express";
import type { RequestHandler } from "express";
import { requireRole, requiereAuth } from "../middlewares/auth";
import type { RolUsuario } from "../usuarios/usuario.types";
import { clientesController, type ClientesController } from "./clientes.controller";

export interface DependenciasRutasClientes {
  requiereAuth: RequestHandler;
  requireRol: (...roles: RolUsuario[]) => RequestHandler;
  controller: ClientesController;
}

/** Router fabricable: los tests inyectan auth/roles sin Firebase. */
export function crearClientesRouter({
  requiereAuth: autenticar,
  requireRol: exigirRol,
  controller,
}: DependenciasRutasClientes): Router {
  const router = Router();

  router.use(autenticar); // Toda la ruta requiere token.

  router.get("/", controller.listar);                          // autenticado
  router.get("/:id", controller.obtener);                      // autenticado
  router.post("/", exigirRol("gerente"), controller.crear);    // gerente
  router.patch("/:id", exigirRol("gerente"), controller.actualizar);
  router.delete("/:id", exigirRol("gerente"), controller.desactivar);

  return router;
}

export const clientesRouter = crearClientesRouter({
  requiereAuth,
  requireRol: requireRole,
  controller: clientesController,
});