/** Cliente normalizado que devuelve la API. Incluye los campos legacy por compatibilidad. */
export interface Cliente {
  id: string;
  nombre: string;
  direccion: string;
  contacto: string;
  telefono: string | null;
  activo: boolean;
  // Campos que Android/web siguen leyendo hoy (WP6 los conserva).
  nombreEmpresa: string;
  ciudad: string;
  contactoPrincipal: string;
  unidadesTotales: number | null;
  fechaRegistro: string;
  createdAt: string;
  updatedAt: string;
}

export interface DatosNuevoCliente {
  nombre: string;
  direccion: string;
  contacto: string;
  telefono?: string | null;
  unidadesTotales?: number | null;
}

/** PATCH: los opcionales son "no enviado"; null en telefono sí significa "borrar". */
export interface DatosActualizarCliente {
  nombre?: string;
  direccion?: string;
  contacto?: string;
  telefono?: string | null;
  unidadesTotales?: number | null;
}

export interface ClientesRepository {
  crear(datos: DatosNuevoCliente, ahora: string): Promise<Cliente>;
  obtenerPorId(id: string): Promise<Cliente | null>;
  listar(): Promise<Cliente[]>;
  actualizar(id: string, cambios: DatosActualizarCliente, ahora: string): Promise<Cliente | null>;
  desactivar(id: string, ahora: string): Promise<Cliente | null>;
}