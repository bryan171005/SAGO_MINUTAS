import { z } from "zod";
import { HttpError } from "../middlewares/error";
import { TIPOS_EVENTO } from "./evento.types";

export const esquemaConsultaEventos = z.object({
  limit: z.coerce.number().int().min(1).max(100).default(20),
  tipo: z.enum(TIPOS_EVENTO).optional(),
});

export function validarConsultaEventos(query: unknown) {
  const resultado = esquemaConsultaEventos.safeParse(query ?? {});
  if (!resultado.success) {
    throw new HttpError(
      400,
      "VALIDATION_ERROR",
      resultado.error.issues[0]?.message ?? "Datos de entrada invalidos",
    );
  }
  return resultado.data;
}
