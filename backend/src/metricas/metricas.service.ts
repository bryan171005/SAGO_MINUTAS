import { aISOFecha } from "../minutas/minuta.adapter";
import {
  ESTATUS_MINUTA,
  type EstatusMinuta,
  type Minuta,
  type MinutasRepository,
} from "../minutas/minuta.types";
import { minutasRepository } from "../minutas/minutas.repository";
import type {
  DependenciasMetricasService,
  MetricasResumen,
  MetricasService,
} from "./metricas.types";

/** Nombre legible: prefiere el campo objetivo, cae al legacy, luego a "Sin cliente". */
function nombreCliente(minuta: Minuta): string {
  return (minuta.clienteNombre ?? minuta.cliente ?? "").trim() || "Sin cliente";
}

/** Siempre agrupamos por ISO. Si no hay ISO intentamos convertir `fecha` legada. */
function fechaDe(minuta: Minuta): string {
  return minuta.fechaISO ?? aISOFecha(minuta.fecha) ?? "sin-fecha";
}

function incrementar(conteo: Map<string, number>, clave: string): void {
  conteo.set(clave, (conteo.get(clave) ?? 0) + 1);
}

/**
 * Funcion pura: no toca Firestore, no usa la hora actual, no tiene efectos.
 * Por eso se puede probar con minutas fabricadas en el test.
 */
export function calcularMetricas(minutas: Minuta[]): MetricasResumen {
  const porEstatus = new Map<EstatusMinuta, number>();
  for (const estatus of ESTATUS_MINUTA) {
    porEstatus.set(estatus, 0); // incluimos los tres aunque tengan 0
  }

  const clientes = new Map<string, number>();
  const dias = new Map<string, number>();

  for (const minuta of minutas) {
    incrementar(porEstatus, minuta.estatus);
    incrementar(clientes, nombreCliente(minuta));
    incrementar(dias, fechaDe(minuta));
  }

  return {
    total: minutas.length,
    porEstatus: ESTATUS_MINUTA.map((estatus) => ({
      estatus,
      total: porEstatus.get(estatus) ?? 0,
    })),
    porCliente: Array.from(clientes, ([cliente, total]) => ({ cliente, total })).sort(
      (a, b) => b.total - a.total || a.cliente.localeCompare(b.cliente, "es"),
    ),
    porDia: Array.from(dias, ([fecha, total]) => ({ fecha, total })).sort((a, b) =>
      a.fecha.localeCompare(b.fecha),
    ),
  };
}

export function crearMetricasService({
  minutas,
}: DependenciasMetricasService): MetricasService {
  return {
    async resumen() {
      return calcularMetricas(await minutas.listar());
    },
  };
}

/** Instancia real: reutiliza el repositorio de WP7. getDb() ya es lazy. */
export const metricasService: MetricasService = crearMetricasService({
  minutas: minutasRepository,
});