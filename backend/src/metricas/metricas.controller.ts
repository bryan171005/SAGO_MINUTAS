import type { Request, Response } from "express";
import { metricasService } from "./metricas.service";
import type { MetricasService } from "./metricas.types";

export interface DependenciasMetricasController {
  service: MetricasService;
}

export function crearMetricasController({
  service,
}: DependenciasMetricasController) {
  return {
    async resumen(_req: Request, res: Response): Promise<void> {
      const resumen = await service.resumen();
      // Respondemos el objeto directo, tal como aparece en docs/FASE_2_PLAN.md.
      res.status(200).json(resumen);
    },
  };
}

export type MetricasController = ReturnType<typeof crearMetricasController>;

export const metricasController = crearMetricasController({
  service: metricasService,
});