import type { Request, Response } from "express";
import { HttpError } from "../middlewares/error";
import {
  validarCambioEstatus,
  validarConsultaMinutas,
  validarCrearMinuta,
  validarResumirMinuta,
} from "./minutas.schemas";
import { minutasService, type MinutasService } from "./minutas.service";
import { subidorFotos } from "./minuta.storage";
import type { SubidorFotos } from "./minuta.types";

export interface DependenciasMinutasController {
  service: MinutasService;
  subirFoto: SubidorFotos;
}

/** Express 5 tipa los parametros como string | string[]. */
function idDe(valor: string | string[]): string {
  return Array.isArray(valor) ? (valor[0] ?? "") : valor;
}

export function crearMinutasController({ service, subirFoto }: DependenciasMinutasController) {
  return {
    async crear(req: Request, res: Response): Promise<void> {
      const datos = validarCrearMinuta(req.body);
      const autenticado = req.usuario;
      if (!autenticado) {
        throw new HttpError(401, "UNAUTHORIZED", "Token de autorizacion ausente");
      }

      const { minuta, creada } = await service.crear(datos, {
        uid: autenticado.uid,
        nombre: autenticado.nombre ?? autenticado.email,
      });
      res.status(creada ? 201 : 200).json({ minuta });
    },

    async listar(req: Request, res: Response): Promise<void> {
      const filtros = validarConsultaMinutas(req.query);
      res.status(200).json(await service.listar(filtros));
    },

    async obtener(req: Request, res: Response): Promise<void> {
      const minuta = await service.obtener(idDe(req.params.id));
      res.status(200).json({ minuta });
    },

    async cambiarEstatus(req: Request, res: Response): Promise<void> {
      const estatus = validarCambioEstatus(req.body);
      const minuta = await service.cambiarEstatus(idDe(req.params.id), estatus);
      res.status(200).json({ minuta });
    },

    async subirFoto(req: Request, res: Response): Promise<void> {
      if (!req.file) {
        throw new HttpError(400, "VALIDATION_ERROR", "El archivo foto es obligatorio");
      }

      const id = idDe(req.params.id);
      // Validar antes de subir: de lo contrario queda un objeto huerfano en Storage si la
      // minuta no existe (guardarFotoUrl solo lo descubre despues de la escritura).
      await service.obtener(id);

      const url = await subirFoto.subir(id, {
        buffer: req.file.buffer,
        originalname: req.file.originalname,
        mimetype: req.file.mimetype,
        size: req.file.size,
      });
      const minuta = await service.guardarFotoUrl(id, url);
      res.status(200).json({ minuta });
    },

    async resumir(req: Request, res: Response): Promise<void> {
      const { forzar } = validarResumirMinuta(req.body);
      const minuta = await service.resumir(idDe(req.params.id), { forzar });
      res.status(200).json({ minuta });
    },

    async eliminar(req: Request, res: Response): Promise<void> {
      const id = idDe(req.params.id);

      // Primero la foto y despues el documento: si Storage falla la minuta se conserva. Al
      // contrario quedaria una foto publica accesible por su URL aunque la minuta ya no exista.
      const minuta = await service.obtener(id);
      if (minuta.fotoUrl) {
        try {
          await subirFoto.eliminar(id);
        } catch {
          throw new HttpError(
            502,
            "STORAGE_UNAVAILABLE",
            "No se pudo eliminar la foto de la minuta; la minuta no se elimino",
          );
        }
      }

      const eliminada = await service.eliminar(id);
      res.status(200).json({ minuta: eliminada });
    },
  };
}

export type MinutasController = ReturnType<typeof crearMinutasController>;

export const minutasController = crearMinutasController({
  service: minutasService,
  subirFoto: subidorFotos,
});
