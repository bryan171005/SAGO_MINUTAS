import { env } from "../config/env";
import { gestorCola, type CanalCola, type MensajeCola } from "../config/queue";
import { parsearMensajeEvento } from "./evento.adapter";
import { eventosRepository } from "./eventos.repository";
import type { Evento, EventosRepository } from "./evento.types";

function mensajeError(error: unknown): string {
  return error instanceof Error ? error.message : String(error);
}

/**
 * Parsea y persiste un mensaje. Devuelve `null` si el mensaje es invalido y lanza
 * si la escritura falla (el consumidor decide entre `nack` con o sin requeue).
 */
export async function procesarMensaje(
  contenido: Buffer,
  mensajeId: string | undefined,
  repositorio: EventosRepository,
  ahora: string,
): Promise<Evento | null> {
  const evento = parsearMensajeEvento(contenido, mensajeId, ahora);
  if (!evento) {
    return null;
  }
  await repositorio.guardar(evento);
  return evento;
}

export interface DependenciasConsumidor {
  abrirCanal: () => Promise<CanalCola>;
  queue: string;
  repositorio: EventosRepository;
  ahora?: () => string;
  log?: (mensaje: string) => void;
  baseBackoffMs?: number;
  maxBackoffMs?: number;
}

export interface ConsumidorActivo {
  detener(): Promise<void>;
}

function dormir(ms: number): Promise<void> {
  return new Promise((resolver) => setTimeout(resolver, ms));
}

/**
 * Consumidor con reconexion y backoff exponencial. `ack` solo despues de escribir en
 * Firestore; un mensaje invalido se descarta con `nack` sin requeue.
 */
export async function iniciarConsumidor(
  dependencias: DependenciasConsumidor,
): Promise<ConsumidorActivo> {
  const {
    abrirCanal,
    queue,
    repositorio,
    ahora = () => new Date().toISOString(),
    log = (mensaje: string) => console.log(`[eventos] ${mensaje}`),
    baseBackoffMs = 1000,
    maxBackoffMs = 30000,
  } = dependencias;

  let detenido = false;
  let canalActivo: CanalCola | null = null;
  let reintentos = 0;

  const crearManejador =
    (canal: CanalCola) =>
    async (mensaje: MensajeCola | null): Promise<void> => {
      if (!mensaje) {
        return;
      }
      try {
        const evento = await procesarMensaje(
          mensaje.content,
          mensaje.properties?.messageId,
          repositorio,
          ahora(),
        );
        if (!evento) {
          canal.nack(mensaje, false, false);
          log("mensaje invalido descartado (nack sin requeue)");
          return;
        }
        canal.ack(mensaje);
        log(`ack ${evento.id} (${evento.tipo})`);
      } catch (error) {
        canal.nack(mensaje, false, true);
        log(`fallo al persistir el evento (${mensajeError(error)}); nack con requeue`);
      }
    };

  const conectar = async (): Promise<void> => {
    while (!detenido) {
      let canal: CanalCola | null = null;
      try {
        canal = await abrirCanal();
        if (detenido) {
          await canal.close().catch(() => undefined);
          return;
        }
        await canal.consume(queue, crearManejador(canal), { noAck: false });
        canalActivo = canal;
        reintentos = 0;
        canal.on("close", () => {
          if (canalActivo === canal) {
            canalActivo = null;
          }
          if (!detenido) {
            log("canal cerrado; reconectando");
            void conectar();
          }
        });
        log(`consumidor escuchando "${queue}"`);
        return;
      } catch (error) {
        if (canal) {
          await canal.close().catch(() => undefined);
        }
        reintentos += 1;
        const espera = Math.min(baseBackoffMs * 2 ** (reintentos - 1), maxBackoffMs);
        log(
          `sin conexion al broker (${mensajeError(error)}); ` +
            `reintento ${reintentos} en ${espera} ms`,
        );
        await dormir(espera);
      }
    }
  };

  await conectar();

  return {
    async detener() {
      detenido = true;
      const canal = canalActivo;
      canalActivo = null;
      if (canal) {
        await canal.close().catch(() => undefined);
      }
    },
  };
}

/** Arranca el consumidor real solo si la configuracion lo pide y hay broker. */
export async function arrancarConsumidor(): Promise<ConsumidorActivo | null> {
  if (env.SAGO_CONSUMER !== "on") {
    console.log("[eventos] consumidor desactivado (SAGO_CONSUMER=off)");
    return null;
  }
  if (env.EVENTOS_MODO !== "rabbitmq" || env.RABBITMQ_URL.trim().length === 0) {
    console.log(
      "[eventos] consumidor omitido: EVENTOS_MODO=firestore o RABBITMQ_URL vacia",
    );
    return null;
  }

  return iniciarConsumidor({
    abrirCanal: () => gestorCola.abrirCanalConsumo(),
    queue: env.RABBITMQ_QUEUE,
    repositorio: eventosRepository,
  });
}
