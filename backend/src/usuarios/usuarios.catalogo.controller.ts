import type { Request, Response } from "express";
import { validarCrearUsuario } from "./usuarios.catalogo.schemas";
import {
  usuariosCatalogoService,
  type UsuariosCatalogoService,
} from "./usuarios.catalogo.service";

/** Express 5 tipa los parametros como string | string[]. */
function uidDe(valor: string | string[]): string {
  return Array.isArray(valor) ? (valor[0] ?? "") : valor;
}

export function crearUsuariosCatalogoController({
  service,
}: {
  service: UsuariosCatalogoService;
}) {
  return {
    async listar(_req: Request, res: Response): Promise<void> {
      const usuarios = await service.listar();
      res.status(200).json({ usuarios });
    },

    async crear(req: Request, res: Response): Promise<void> {
      const datos = validarCrearUsuario(req.body);
      const usuario = await service.crear(datos);
      res.status(201).json({ usuario });
    },

    async desactivar(req: Request, res: Response): Promise<void> {
      const usuario = await service.desactivar(uidDe(req.params.uid));
      res.status(200).json({ usuario });
    },
  };
}

export type UsuariosCatalogoController = ReturnType<typeof crearUsuariosCatalogoController>;

export const usuariosCatalogoController = crearUsuariosCatalogoController({
  service: usuariosCatalogoService,
});