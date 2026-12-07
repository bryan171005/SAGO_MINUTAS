export const ESTATUS_MINUTA = ["Pendiente", "Autorizado", "Rechazado"] as const;
export type EstatusMinuta = (typeof ESTATUS_MINUTA)[number];

export interface ActividadesMinuta {
  talachear: boolean;
  semaforear: boolean;
  recolectarDesecho: boolean;
  recolectarRenovado: boolean;
}

export interface UbicacionMinuta {
  latitud: number | null;
  longitud: number | null;
  texto: string | null;
}

/** Minuta normalizada que devuelve la API: campos nuevos y el nombre legible heredado. */
export interface Minuta {
  id: string;
  /** uid de Google del usuario que creo la minuta por la API; null en documentos legacy. */
  creadoPor: string | null;
  cliente: string | null;
  vendedor: string | null;
  clienteId: string | null;
  clienteNombre: string | null;
  vendedorId: string | null;
  vendedorNombre: string | null;
  fecha: string;
  fechaISO: string | null;
  hora: string;
  detalles: string;
  actividades: ActividadesMinuta;
  estatus: EstatusMinuta;
  fotoUrl: string | null;
  ubicacion: UbicacionMinuta | null;
  createdAt: string;
  updatedAt: string;
  /** Resumen generado por IA (Gemini). `null` mientras no se haya solicitado. */
  resumenIA: string | null;
  resumenIAAt: string | null;
  resumenIAModelo: string | null;
}

export interface DatosNuevaMinuta {
  cliente: string;
  vendedor: string;
  clienteId?: string | null;
  vendedorId?: string | null;
  fecha: string;
  hora: string;
  detalles: string;
  actividades: ActividadesMinuta;
  latitud?: number;
  longitud?: number;
  ubicacionTexto?: string;
  /** Id generado por la app offline; si existe, la creacion es idempotente. */
  idLocal?: string | null;
}

export interface ResultadoCrearMinuta {
  minuta: Minuta;
  /** `false` cuando `idLocal` ya existia y se devolvio la minuta guardada. */
  creada: boolean;
}

export type OrdenMinutas = "fecha" | "hora" | "estatus";
export type DireccionOrden = "asc" | "desc";

export interface FiltrosMinutas {
  page: number;
  limit: number;
  estatus?: EstatusMinuta;
  cliente?: string;
  vendedor?: string;
  fechaDesde?: string;
  fechaHasta?: string;
  orderBy: OrdenMinutas;
  order: DireccionOrden;
}

export interface MetaPaginacion {
  page: number;
  limit: number;
  total: number;
  totalPages: number;
}

export interface ResultadoListaMinutas {
  items: Minuta[];
  meta: MetaPaginacion;
}

export interface UsuarioCreador {
  uid: string;
  nombre?: string;
}

/**
 * Usuario autenticado con perfil verificado. Se usa para decidir que minutas puede ver o
 * modificar: un operador solo las suyas; un gerente todas.
 */
export interface Solicitante {
  uid: string;
  nombre: string;
  rol: "operador" | "gerente";
}

export interface ArchivoFoto {
  buffer: Buffer;
  originalname: string;
  mimetype: string;
  size: number;
}

export interface SubidorFotos {
  subir(minutaId: string, archivo: ArchivoFoto): Promise<string>;

  /**
   * Borra de Storage todas las fotos de la minuta. Se llama al eliminar la minuta para no dejar
   * objetos huerfanos: la foto sigue siendo accesible por su URL publica aunque el documento ya
   * no exista.
   */
  eliminar(minutaId: string): Promise<void>;
}

/** Se lanza dentro de la transaccion de Firestore y el servicio la traduce a HTTP 409. */
export class ConflictoTransicionError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "ConflictoTransicionError";
  }
}

/** Repositorio inyectable: la logica de negocio nunca habla con Firestore directo. */
export interface MinutasRepository {
  crear(datos: DatosNuevaMinuta, usuario: UsuarioCreador, ahora: string): Promise<ResultadoCrearMinuta>;
  obtenerPorId(id: string): Promise<Minuta | null>;
  listar(): Promise<Minuta[]>;
  actualizarEstatus(id: string, estatus: EstatusMinuta, ahora: string): Promise<Minuta | null>;
  guardarFotoUrl(id: string, fotoUrl: string, ahora: string): Promise<Minuta | null>;
  guardarResumenIA(id: string, resumen: string, modelo: string, ahora: string): Promise<Minuta | null>;
  eliminar(id: string): Promise<Minuta | null>;
}
