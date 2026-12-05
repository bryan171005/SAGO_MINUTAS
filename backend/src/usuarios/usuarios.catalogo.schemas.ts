import { z } from "zod";
import { HttpError } from "../middlewares/error";
import type { DatosNuevoUsuario } from "./usuarios.catalogo.types";

export const esquemaCrearUsuario = z.object({
  uid: z.string({ error: "uid debe ser un texto" }).trim().min(1).optional(),
  nombre: z
    .string({ error: "nombre debe ser un texto" })
    .trim()
    .min(1, "nombre es obligatorio")
    .max(120, "nombre es demasiado largo"),
  email: z
    .string({ error: "email debe ser un texto" })
    .trim()
    .min(1, "email es obligatorio")
    .email("email no es valido")
    .max(200, "email es demasiado largo")
    .toLowerCase(),
  rol: z.enum(["operador", "gerente"], { error: "rol debe ser operador o gerente" }),
});

export function validarCrearUsuario(body: unknown): DatosNuevoUsuario {
  const resultado = esquemaCrearUsuario.safeParse(body ?? {});

  if (!resultado.success) {
    throw new HttpError(
      400,
      "VALIDATION_ERROR",
      resultado.error.issues[0]?.message ?? "Datos de entrada invalidos",
    );
  }

  return resultado.data;
}