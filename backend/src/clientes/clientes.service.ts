import { HttpError } from "../middlewares/error";
import { clientesRepository } from "./clientes.repository";
import type {
  Cliente,
  ClientesRepository,
  DatosActualizarCliente,
  DatosNuevoCliente,
} from "./cliente.types";

export interface DependenciasClientesService {
  repositorio: ClientesRepository;
  ahora?: () => string;
}

export interface ClientesService {
  crear(datos: DatosNuevoCliente): Promise<Cliente>;
  listar(): Promise<Cliente[]>;
  obtener(id: string): Promise<Cliente>;
  actualizar(id: string, cambios: DatosActualizarCliente): Promise<Cliente>;
  desactivar(id: string): Promise<Cliente>;
}

/** Pura: asi el test de baja logica no necesita Firebase. */
export function filtrarActivos(clientes: Cliente[]): Cliente[] {
  return clientes.filter((cliente) => cliente.activo);
}

export function crearClientesService({
  repositorio,
  ahora = () => new Date().toISOString(),
}: DependenciasClientesService): ClientesService {
  return {
    async crear(datos) {
      return repositorio.crear(datos, ahora());
    },

    async listar() {
      return filtrarActivos(await repositorio.listar());
    },

    async obtener(id) {
      const cliente = await repositorio.obtenerPorId(id);
      if (!cliente) {
        throw new HttpError(404, "NOT_FOUND", "Cliente no encontrado");
      }
      return cliente;
    },

    async actualizar(id, cambios) {
      if (Object.keys(cambios).length === 0) {
        throw new HttpError(400, "VALIDATION_ERROR", "Se requiere al menos un campo");
      }
      const cliente = await repositorio.actualizar(id, cambios, ahora());
      if (!cliente) {
        throw new HttpError(404, "NOT_FOUND", "Cliente no encontrado");
      }
      return cliente;
    },

    async desactivar(id) {
      const cliente = await repositorio.desactivar(id, ahora());
      if (!cliente) {
        throw new HttpError(404, "NOT_FOUND", "Cliente no encontrado");
      }
      return cliente;
    },
  };
}

export const clientesService: ClientesService = crearClientesService({
  repositorio: clientesRepository,
});