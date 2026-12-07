import type {
  EstatusMinuta,
  MinutasRepository,
} from "../minutas/minuta.types";

export interface ConteoEstatus {
  estatus: EstatusMinuta;
  total: number;
}

export interface ConteoCliente {
  cliente: string;
  total: number;
}

export interface ConteoDia {
  fecha: string;
  total: number;
}

/** Payload exacto de GET /api/v1/metricas/resumen. */
export interface MetricasResumen {
  total: number;
  porEstatus: ConteoEstatus[];
  porCliente: ConteoCliente[];
  porDia: ConteoDia[];
}

export interface DependenciasMetricasService {
  minutas: MinutasRepository;
}

export interface MetricasService {
  resumen(): Promise<MetricasResumen>;
}