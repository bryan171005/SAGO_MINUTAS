import type { Request, Response } from "express";
import { validarConsultaEventos } from "./eventos.schemas";
import { eventosService, type EventosService } from "./eventos.service";

export interface DependenciasEventosController {
  service: EventosService;
}

export function crearEventosController({ service }: DependenciasEventosController) {
  return {
    async listar(req: Request, res: Response): Promise<void> {
      const filtros = validarConsultaEventos(req.query);
      res.status(200).json(await service.listar(filtros));
    },
  };
}

export type EventosController = ReturnType<typeof crearEventosController>;

export const eventosController = crearEventosController({
  service: eventosService,
});
