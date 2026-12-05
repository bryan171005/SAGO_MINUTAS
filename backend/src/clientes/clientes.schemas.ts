import { z } from "zod";
import { HttpError } from "../middlewares/error";
import type { DatosActualizarCliente, DatosNuevoCliente } from "./cliente.types";

const textoRequerido = (campo: string, max: number) =>
  z
    .string({ error: `${campo} debe ser un texto` })
    .trim()
    .min(1, `${campo} es obligatorio`)
    .max(max, `${campo} es demasiado largo`);

export const esquemaCrearCliente = z.object({
  nombre: textoRequerido("nombre", 200),
  direccion: textoRequerido("direccion", 300),
  contacto: textoRequerido("contacto", 200),
  telefono: z.string({ error: "telefono debe ser un texto" }).trim().max(50).nullable().optional(),
  unidadesTotales: z.number().int().min(0).nullable().optional(),
});

export const esquemaActualizarCliente = esquemaCrearCliente.partial();

export function validarCrearCliente(body: unknown): DatosNuevoCliente {
  const resultado = esquemaCrearCliente.safeParse(body ?? {});
  if (!resultado.success) {
    throw new HttpError(
      400,
      "VALIDATION_ERROR",
      resultado.error.issues[0]?.message ?? "Datos de entrada invalidos",
    );
  }
  return resultado.data;
}

export function validarActualizarCliente(body: unknown): DatosActualizarCliente {
  const resultado = esquemaActualizarCliente.safeParse(body ?? {});
  if (!resultado.success) {
    throw new HttpError(
      400,
      "VALIDATION_ERROR",
      resultado.error.issues[0]?.message ?? "Datos de entrada invalidos",
    );
  }
  return resultado.data;
}