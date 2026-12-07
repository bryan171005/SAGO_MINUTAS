import { Router } from "express";
import type { RequestHandler } from "express";
import { requireRole, requiereAuth } from "../middlewares/auth";
import type { RolUsuario } from "./usuario.types";
import {
  usuariosCatalogoController,
  type UsuariosCatalogoController,
} from "./usuarios.catalogo.controller";

export interface DependenciasRutasUsuariosCatalogo {
  requiereAuth: RequestHandler;
  requireRol: (...roles: RolUsuario[]) => RequestHandler;
  controller: UsuariosCatalogoController;
}

export function crearUsuariosCatalogoRouter({
  requiereAuth: autenticar,
  requireRol: exigirRol,
  controller,
}: DependenciasRutasUsuariosCatalogo): Router {
  const router = Router();

  router.use(autenticar);

  router.get("/", exigirRol("gerente"), controller.listar);
  router.post("/", exigirRol("gerente"), controller.crear);
  router.delete("/:uid", exigirRol("gerente"), controller.desactivar);

  return router;
}

export const usuariosCatalogoRouter = crearUsuariosCatalogoRouter({
  requiereAuth,
  requireRol: requireRole,
  controller: usuariosCatalogoController,
});