import type { EstatusMinuta } from "../minutas/minuta.types";

export const TIPOS_EVENTO = [
  "minuta.creada",
  "minuta.autorizada",
  "minuta.rechazada",
] as const;

export type TipoEvento = (typeof TIPOS_EVENTO)[number];

export type OrigenEvento = "rabbitmq" | "firestore";

/** Datos minimos de la minuta; nunca incluye uid, email ni la foto. */
export interface PayloadEventoMinuta {
  cliente: string | null;
  vendedor: string | null;
  estatus: EstatusMinuta;
  fecha: string;
  hora: string;
}

export interface Evento {
  /** Id determinista: `\<tipo\>:\<minutaId\>`. */
  id: string;
  tipo: TipoEvento;
  minutaId: string;
  origen: OrigenEvento;
  payload: PayloadEventoMinuta;
  createdAt: string;
}

export interface FiltrosEventos {
  limit: number;
  tipo?: TipoEvento;
}

export interface ResultadoListaEventos {
  items: Evento[];
  meta: {
    limit: number;
  };
}

/** Repositorio inyectable: los tests no necesitan Firestore. */
export interface EventosRepository {
  guardar(evento: Evento): Promise<void>;
  listar(filtros: FiltrosEventos): Promise<Evento[]>;
}

/** Productor inyectable: el servicio de minutas nunca habla con el broker. */
export interface PublicadorEventos {
  publicar(
    tipo: TipoEvento,
    minutaId: string,
    payload: PayloadEventoMinuta,
  ): Promise<void>;
}
