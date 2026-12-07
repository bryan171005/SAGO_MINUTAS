import { HttpError } from "../middlewares/error";
import { generadorGemini, type EntradaResumen, type GeneradorResumen } from "../config/gemini";
import { publicadorEventos } from "../config/queue";
import type { PayloadEventoMinuta, PublicadorEventos } from "../eventos/evento.types";
import { aISOFecha } from "./minuta.adapter";
import { minutasRepository } from "./minutas.repository";
import {
  ConflictoTransicionError,
  ESTATUS_MINUTA,
  type DatosNuevaMinuta,
  type EstatusMinuta,
  type FiltrosMinutas,
  type Minuta,
  type MinutasRepository,
  type ResultadoCrearMinuta,
  type ResultadoListaMinutas,
  type Solicitante,
  type UsuarioCreador,
} from "./minuta.types";

export interface DependenciasMinutasService {
  repositorio: MinutasRepository;
  generador?: GeneradorResumen;
  publicador?: PublicadorEventos;
  ahora?: () => string;
}

export interface MinutasService {
  crear(
    datos: DatosNuevaMinuta,
    usuario: UsuarioCreador,
    solicitante: Solicitante,
  ): Promise<ResultadoCrearMinuta>;
  listar(filtros: FiltrosMinutas, solicitante: Solicitante): Promise<ResultadoListaMinutas>;
  obtener(id: string, solicitante: Solicitante): Promise<Minuta>;
  cambiarEstatus(id: string, estatus: EstatusMinuta): Promise<Minuta>;
  guardarFotoUrl(id: string, fotoUrl: string): Promise<Minuta>;
  resumir(id: string, opciones: { forzar: boolean }, solicitante: Solicitante): Promise<Minuta>;
  eliminar(id: string): Promise<Minuta>;
}

function sinAcentos(valor: string): string {
  return valor
    .normalize("NFD")
    .replace(/\p{Diacritic}/gu, "")
    .toLowerCase()
    .replace(/\s+/g, " ")
    .trim();
}

/**
 * Regla de propiedad de una minuta. Un gerente ve todo; un operador solo lo suyo:
 * - `creadoPor` es la fuente fiable (lo escribe la API desde Fase 2).
 * - `vendedorId` cubre clientes que lo envian.
 * - El nombre del vendedor es el respaldo para documentos legacy sin uid.
 */
export function esPropietario(minuta: Minuta, solicitante: Solicitante): boolean {
  if (solicitante.rol === "gerente") {
    return true;
  }
  if (minuta.creadoPor !== null && minuta.creadoPor === solicitante.uid) {
    return true;
  }
  if (minuta.vendedorId !== null && minuta.vendedorId === solicitante.uid) {
    return true;
  }

  const nombreMinuta = sinAcentos(minuta.vendedorNombre ?? minuta.vendedor ?? "");
  const nombrePerfil = sinAcentos(solicitante.nombre);
  return nombreMinuta.length > 0 && nombreMinuta === nombrePerfil;
}

/** Recorta la lista a lo que el solicitante puede ver (pura y testeable). */
export function filtrarPorPropietario(items: Minuta[], solicitante: Solicitante): Minuta[] {
  return items.filter((minuta) => esPropietario(minuta, solicitante));
}

function contiene(valor: string | null, busqueda: string): boolean {
  return (valor ?? "").toLowerCase().includes(busqueda.toLowerCase());
}

/** Funciones puras exportadas para poder probarlas sin Firestore. */
export function filtrarMinutas(items: Minuta[], filtros: FiltrosMinutas): Minuta[] {
  // Los filtros pueden llegar en dd/mm/yyyy o yyyy-mm-dd; siempre comparamos ISO.
  const desde = aISOFecha(filtros.fechaDesde ?? null);
  const hasta = aISOFecha(filtros.fechaHasta ?? null);

  return items.filter((minuta) => {
    if (filtros.estatus && minuta.estatus !== filtros.estatus) {
      return false;
    }
    if (filtros.cliente && !contiene(minuta.clienteNombre ?? minuta.cliente, filtros.cliente)) {
      return false;
    }
    if (filtros.vendedor && !contiene(minuta.vendedorNombre ?? minuta.vendedor, filtros.vendedor)) {
      return false;
    }
    if (desde && (!minuta.fechaISO || minuta.fechaISO < desde)) {
      return false;
    }
    if (hasta && (!minuta.fechaISO || minuta.fechaISO > hasta)) {
      return false;
    }
    return true;
  });
}

export function ordenarMinutas(items: Minuta[], filtros: FiltrosMinutas): Minuta[] {
  const valorDe = (minuta: Minuta): string | number => {
    if (filtros.orderBy === "hora") {
      return minuta.hora;
    }
    if (filtros.orderBy === "estatus") {
      return ESTATUS_MINUTA.indexOf(minuta.estatus);
    }
    return minuta.fechaISO ?? "";
  };

  const factor = filtros.order === "asc" ? 1 : -1;

  return [...items].sort((a, b) => {
    const va = valorDe(a);
    const vb = valorDe(b);
    if (va < vb) {
      return -1 * factor;
    }
    if (va > vb) {
      return 1 * factor;
    }
    // Desempate estable: indispensable para que la paginacion no repita filas.
    return a.id.localeCompare(b.id);
  });
}

export function paginarMinutas(items: Minuta[], filtros: FiltrosMinutas): ResultadoListaMinutas {
  const total = items.length;
  const inicio = (filtros.page - 1) * filtros.limit;

  return {
    items: items.slice(inicio, inicio + filtros.limit),
    meta: {
      page: filtros.page,
      limit: filtros.limit,
      total,
      totalPages: total === 0 ? 0 : Math.ceil(total / filtros.limit),
    },
  };
}

function etiquetasActividades(minuta: Minuta): string[] {
  const etiquetas: string[] = [];
  if (minuta.actividades.talachear) etiquetas.push("talacheo");
  if (minuta.actividades.semaforear) etiquetas.push("semaforeo");
  if (minuta.actividades.recolectarDesecho) etiquetas.push("recoleccion de desecho");
  if (minuta.actividades.recolectarRenovado) etiquetas.push("recoleccion de renovado");
  return etiquetas;
}

export function entradaResumenDeMinuta(minuta: Minuta): EntradaResumen {
  return {
    clienteNombre: minuta.clienteNombre ?? minuta.cliente,
    vendedorNombre: minuta.vendedorNombre ?? minuta.vendedor,
    fecha: minuta.fecha,
    hora: minuta.hora,
    actividades: etiquetasActividades(minuta),
    detalles: minuta.detalles,
  };
}

/** Payload del evento: datos de negocio, sin uid, email ni foto. */
function payloadEvento(minuta: Minuta): PayloadEventoMinuta {
  return {
    cliente: minuta.clienteNombre ?? minuta.cliente,
    vendedor: minuta.vendedorNombre ?? minuta.vendedor,
    estatus: minuta.estatus,
    fecha: minuta.fecha,
    hora: minuta.hora,
  };
}

export function crearMinutasService({
  repositorio,
  generador = generadorGemini,
  publicador = publicadorEventos,
  ahora = () => new Date().toISOString(),
}: DependenciasMinutasService): MinutasService {
  async function obtenerPropia(id: string, solicitante: Solicitante): Promise<Minuta> {
    const minuta = await repositorio.obtenerPorId(id);
    // A un operador se le responde 404 (no 403) para no revelar que la minuta existe.
    if (!minuta || !esPropietario(minuta, solicitante)) {
      throw new HttpError(404, "NOT_FOUND", "Minuta no encontrada");
    }
    return minuta;
  }

  return {
    async crear(datos, usuario, solicitante) {
      // El operador no puede firmar una minuta a nombre de otro: el vendedor sale de su perfil.
      const ajustados: DatosNuevaMinuta =
        solicitante.rol === "operador"
          ? {
              ...datos,
              vendedor: solicitante.nombre.trim() || datos.vendedor,
              vendedorId: solicitante.uid,
            }
          : datos;

      const resultado = await repositorio.crear(ajustados, usuario, ahora());

      // Si el idLocal ya existia y es de otro usuario, nunca se devuelve su contenido.
      if (!resultado.creada && !esPropietario(resultado.minuta, solicitante)) {
        throw new HttpError(409, "CONFLICT", "idLocal ya esta en uso");
      }

      // Solo una creacion real emite evento; un reintento idempotente no duplica.
      if (resultado.creada) {
        await publicador.publicar(
          "minuta.creada",
          resultado.minuta.id,
          payloadEvento(resultado.minuta),
        );
      }
      return resultado;
    },

    async listar(filtros, solicitante) {
      const todas = await repositorio.listar();
      const visibles = filtrarPorPropietario(todas, solicitante);
      // Para un operador el vendedor ya no es un filtro: la propiedad manda. Asi un cliente
      // viejo que mande su nombre (o intente pedir el de otro) no puede alterar el resultado.
      const aplicables: FiltrosMinutas =
        solicitante.rol === "operador" ? { ...filtros, vendedor: undefined } : filtros;
      return paginarMinutas(
        ordenarMinutas(filtrarMinutas(visibles, aplicables), aplicables),
        aplicables,
      );
    },

    async obtener(id, solicitante) {
      return obtenerPropia(id, solicitante);
    },

    async cambiarEstatus(id, estatus) {
      if (estatus !== "Autorizado" && estatus !== "Rechazado") {
        throw new HttpError(409, "CONFLICT", "Transicion de estatus no permitida");
      }

      const actual = await repositorio.obtenerPorId(id);
      if (!actual) {
        throw new HttpError(404, "NOT_FOUND", "Minuta no encontrada");
      }
      if (actual.estatus !== "Pendiente") {
        throw new HttpError(
          409,
          "CONFLICT",
          `La minuta ya esta ${actual.estatus}; solo se puede cambiar desde Pendiente`,
        );
      }

      try {
        const actualizada = await repositorio.actualizarEstatus(id, estatus, ahora());
        if (!actualizada) {
          throw new HttpError(404, "NOT_FOUND", "Minuta no encontrada");
        }
        // Aqui solo se llega con una transicion real desde Pendiente.
        await publicador.publicar(
          estatus === "Autorizado" ? "minuta.autorizada" : "minuta.rechazada",
          actualizada.id,
          payloadEvento(actualizada),
        );
        return actualizada;
      } catch (error) {
        if (error instanceof ConflictoTransicionError) {
          throw new HttpError(409, "CONFLICT", error.message);
        }
        throw error;
      }
    },

    async guardarFotoUrl(id, fotoUrl) {
      const actualizada = await repositorio.guardarFotoUrl(id, fotoUrl, ahora());
      if (!actualizada) {
        throw new HttpError(404, "NOT_FOUND", "Minuta no encontrada");
      }
      return actualizada;
    },

    async resumir(id, { forzar }, solicitante) {
      const minuta = await obtenerPropia(id, solicitante);

      // Cache: un resumen ya guardado se reutiliza salvo que el cliente pida regenerarlo.
      if (!forzar && minuta.resumenIA && minuta.resumenIA.trim().length > 0) {
        return minuta;
      }

      let texto: string;
      try {
        texto = (await generador.generar(entradaResumenDeMinuta(minuta))).trim();
      } catch {
        // Nunca se reenvía al cliente la respuesta cruda de Google.
        throw new HttpError(502, "AI_UNAVAILABLE", "No se pudo generar el resumen con IA");
      }

      if (texto.length === 0) {
        throw new HttpError(502, "AI_UNAVAILABLE", "No se pudo generar el resumen con IA");
      }

      const actualizada = await repositorio.guardarResumenIA(
        id,
        texto,
        generador.modelo,
        ahora(),
      );
      if (!actualizada) {
        throw new HttpError(404, "NOT_FOUND", "Minuta no encontrada");
      }
      return actualizada;
    },

    async eliminar(id) {
      const eliminada = await repositorio.eliminar(id);
      if (!eliminada) {
        throw new HttpError(404, "NOT_FOUND", "Minuta no encontrada");
      }
      return eliminada;
    },
  };
}

export const minutasService: MinutasService = crearMinutasService({
  repositorio: minutasRepository,
});
