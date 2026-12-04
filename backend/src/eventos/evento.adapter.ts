import {
  TIPOS_EVENTO,
  type Evento,
  type OrigenEvento,
  type PayloadEventoMinuta,
  type TipoEvento,
} from "./evento.types";

export function esTipoEvento(valor: unknown): valor is TipoEvento {
  return typeof valor === "string" && (TIPOS_EVENTO as readonly string[]).includes(valor);
}

export function esOrigenEvento(valor: unknown): valor is OrigenEvento {
  return valor === "rabbitmq" || valor === "firestore";
}

function normalizarPayload(valor: unknown): PayloadEventoMinuta | null {
  if (typeof valor !== "object" || valor === null || Array.isArray(valor)) {
    return null;
  }

  const datos = valor as Record<string, unknown>;
  const estatus = datos.estatus;
  if (
    estatus !== "Pendiente" &&
    estatus !== "Autorizado" &&
    estatus !== "Rechazado"
  ) {
    return null;
  }

  return {
    cliente: typeof datos.cliente === "string" ? datos.cliente : null,
    vendedor: typeof datos.vendedor === "string" ? datos.vendedor : null,
    estatus,
    fecha: typeof datos.fecha === "string" ? datos.fecha : "",
    hora: typeof datos.hora === "string" ? datos.hora : "",
  };
}

/**
 * Normaliza un evento leido de Firestore o de un mensaje de RabbitMQ.
 * Devuelve `null` si es invalido (el consumidor hara `nack` sin reencolar).
 */
export function normalizarEvento(
  id: string,
  datos: Record<string, unknown>,
  origen: OrigenEvento,
  ahora: string,
): Evento | null {
  const tipo = datos.tipo;
  if (!esTipoEvento(tipo)) {
    return null;
  }

  const minutaId = typeof datos.minutaId === "string" ? datos.minutaId.trim() : "";
  if (minutaId.length === 0) {
    return null;
  }

  const payload = normalizarPayload(datos.payload);
  if (!payload) {
    return null;
  }

  return {
    id: id.length > 0 ? id : `${tipo}:${minutaId}`,
    tipo,
    minutaId,
    // El origen guardado gana; el parametro solo es el valor por defecto.
    origen: esOrigenEvento(datos.origen) ? datos.origen : origen,
    payload,
    createdAt:
      typeof datos.createdAt === "string" && datos.createdAt.trim().length > 0
        ? datos.createdAt
        : ahora,
  };
}

/** Id determinista: el consumidor puede recibir el mismo mensaje dos veces sin duplicar. */
export function idEvento(tipo: TipoEvento, minutaId: string): string {
  return `${tipo}:${minutaId}`;
}

/** Parsea el cuerpo de un mensaje de RabbitMQ y lo valida. */
export function parsearMensajeEvento(
  contenido: Buffer,
  mensajeId: string | undefined,
  ahora: string,
): Evento | null {
  let datos: unknown;
  try {
    datos = JSON.parse(contenido.toString("utf8"));
  } catch {
    return null;
  }

  if (typeof datos !== "object" || datos === null || Array.isArray(datos)) {
    return null;
  }

  const registro = datos as Record<string, unknown>;
  const idMensaje =
    (typeof registro.id === "string" && registro.id.trim().length > 0
      ? registro.id.trim()
      : undefined) ?? mensajeId;

  const evento = normalizarEvento(idMensaje ?? "", registro, "rabbitmq", ahora);
  // Un mensaje recibido del broker siempre es origen rabbitmq, aunque el cuerpo diga otra cosa.
  return evento ? { ...evento, origen: "rabbitmq" } : null;
}
