import type { RolUsuario } from "./usuario.types";

/** google = el uid ya existe en Firebase Auth; legacy = aprovisionado por la API. */
export type ProveedorCatalogo = "google" | "legacy";

export interface UsuarioListado {
  uid: string;
  nombre: string;
  email: string;
  rol: RolUsuario;
  activo: boolean;
  proveedor: ProveedorCatalogo;
  fechaAlta: string;
}

export interface DatosNuevoUsuario {
  uid?: string;
  nombre: string;
  email: string;
  rol: RolUsuario;
}

export interface UsuariosCatalogoRepository {
  listar(): Promise<UsuarioListado[]>;
  crear(datos: DatosNuevoUsuario, uid: string, ahora: string): Promise<UsuarioListado>;
  desactivar(uid: string, ahora: string): Promise<UsuarioListado | null>;
}