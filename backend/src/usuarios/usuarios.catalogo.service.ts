import { randomUUID } from "node:crypto";
import { HttpError } from "../middlewares/error";
import type { DatosNuevoUsuario, UsuarioListado } from "./usuarios.catalogo.types";
import type { UsuariosCatalogoRepository } from "./usuarios.catalogo.types";
import { usuariosCatalogoRepository } from "./usuarios.catalogo.repository";

export interface DependenciasUsuariosCatalogoService {
  repositorio: UsuariosCatalogoRepository;
  ahora?: () => string;
  generarUid?: () => string;
}

export interface UsuariosCatalogoService {
  listar(): Promise<UsuarioListado[]>;
  crear(datos: DatosNuevoUsuario): Promise<UsuarioListado>;
  desactivar(uid: string): Promise<UsuarioListado>;
}

/** Pura: el test de baja logica no necesita Firebase. */
export function filtrarActivos(usuarios: UsuarioListado[]): UsuarioListado[] {
  return usuarios.filter((usuario) => usuario.activo);
}

export function crearUsuariosCatalogoService({
  repositorio,
  ahora = () => new Date().toISOString(),
  generarUid = () => randomUUID(),
}: DependenciasUsuariosCatalogoService): UsuariosCatalogoService {
  return {
    async listar() {
      return filtrarActivos(await repositorio.listar());
    },

    async crear(datos) {
      const existentes = await repositorio.listar();

      if (existentes.some((u) => u.email.toLowerCase() === datos.email.toLowerCase())) {
        throw new HttpError(409, "CONFLICT", "Ya existe un perfil con ese email");
      }

      const uid = datos.uid?.trim() || generarUid();

      if (existentes.some((u) => u.uid === uid)) {
        throw new HttpError(409, "CONFLICT", "Ya existe un perfil con ese uid");
      }

      // No inyectamos `uid` en datos: el repositorio lo usa para decidir
      // proveedor ("google" si lo envio el gerente, "legacy" si lo genero la API).
      return repositorio.crear(
        { ...datos, email: datos.email.toLowerCase() },
        uid,
        ahora(),
      );
    },

    async desactivar(uid) {
      const usuario = await repositorio.desactivar(uid, ahora());
      if (!usuario) {
        throw new HttpError(404, "NOT_FOUND", "Usuario no encontrado");
      }
      return usuario;
    },
  };
}

export const usuariosCatalogoService: UsuariosCatalogoService = crearUsuariosCatalogoService({
  repositorio: usuariosCatalogoRepository,
});