import { eventosRepository } from "./eventos.repository";
import type {
  EventosRepository,
  FiltrosEventos,
  ResultadoListaEventos,
} from "./evento.types";

export interface DependenciasEventosService {
  repositorio: EventosRepository;
}

export interface EventosService {
  listar(filtros: FiltrosEventos): Promise<ResultadoListaEventos>;
}

export function crearEventosService({
  repositorio,
}: DependenciasEventosService): EventosService {
  return {
    async listar(filtros) {
      const items = await repositorio.listar(filtros);
      return { items, meta: { limit: filtros.limit } };
    },
  };
}

export const eventosService: EventosService = crearEventosService({
  repositorio: eventosRepository,
});
