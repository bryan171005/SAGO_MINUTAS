import type { Request, Response } from "express";
import { validarActualizarCliente, validarCrearCliente } from "./clientes.schemas";
import { clientesService, type ClientesService } from "./clientes.service";

/** Express 5 tipa los parametros como string | string[]. */
function idDe(valor: string | string[]): string {
  return Array.isArray(valor) ? (valor[0] ?? "") : valor;
}

export function crearClientesController({ service }: { service: ClientesService }) {
  return {
    async crear(req: Request, res: Response): Promise<void> {
      const datos = validarCrearCliente(req.body);
      const cliente = await service.crear(datos);
      res.status(201).json({ cliente });
    },

    async listar(_req: Request, res: Response): Promise<void> {
      const clientes = await service.listar();
      res.status(200).json({ clientes });
    },

    async obtener(req: Request, res: Response): Promise<void> {
      const cliente = await service.obtener(idDe(req.params.id));
      res.status(200).json({ cliente });
    },

    async actualizar(req: Request, res: Response): Promise<void> {
      const cambios = validarActualizarCliente(req.body);
      const cliente = await service.actualizar(idDe(req.params.id), cambios);
      res.status(200).json({ cliente });
    },

    async desactivar(req: Request, res: Response): Promise<void> {
      const cliente = await service.desactivar(idDe(req.params.id));
      res.status(200).json({ cliente });
    },
  };
}

export type ClientesController = ReturnType<typeof crearClientesController>;

export const clientesController = crearClientesController({ service: clientesService });