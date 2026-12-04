import type { Query } from "firebase-admin/firestore";
import { getDb } from "../config/firebase";
import { normalizarEvento } from "./evento.adapter";
import type {
  Evento,
  EventosRepository,
  FiltrosEventos,
} from "./evento.types";

export const COLECCION_EVENTOS = "eventos";

export function crearEventosRepository(): EventosRepository {
  return {
    async guardar(evento) {
      // El id es determinista; un reenvio del mismo mensaje sobrescribe el mismo documento.
      await getDb().collection(COLECCION_EVENTOS).doc(evento.id).set(evento);
    },

    async listar(filtros) {
      let consulta: Query = getDb().collection(COLECCION_EVENTOS);
      if (filtros.tipo) {
        consulta = consulta.where("tipo", "==", filtros.tipo);
      }
      const respuesta = await consulta
        .orderBy("createdAt", "desc")
        .limit(filtros.limit)
        .get();

      const eventos: Evento[] = [];
      for (const documento of respuesta.docs) {
        const evento = normalizarEvento(
          documento.id,
          documento.data() ?? {},
          "firestore",
          documento.createTime?.toDate().toISOString() ?? new Date(0).toISOString(),
        );
        if (evento) {
          eventos.push(evento);
        }
      }
      return eventos;
    },
  };
}

export const eventosRepository: EventosRepository = crearEventosRepository();
