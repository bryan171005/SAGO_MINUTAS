import { connect } from "amqplib";
import { env } from "./env";
import { idEvento } from "../eventos/evento.adapter";
import { eventosRepository } from "../eventos/eventos.repository";
import type {
  Evento,
  EventosRepository,
  PublicadorEventos,
} from "../eventos/evento.types";

export interface MensajeCola {
  content: Buffer;
  fields?: { deliveryTag?: number; routingKey?: string };
  properties?: { messageId?: string; type?: string; timestamp?: number };
}

export interface OpcionesPublicacion {
  persistent?: boolean;
  contentType?: string;
  messageId?: string;
  type?: string;
  timestamp?: number;
}

/** Interfaz minima del canal: permite inyectar un fake sin broker en los tests. */
export interface CanalCola {
  prefetch(cantidad: number): Promise<unknown>;
  assertExchange(
    exchange: string,
    tipo: string,
    opciones?: { durable?: boolean },
  ): Promise<unknown>;
  assertQueue(cola: string, opciones?: { durable?: boolean }): Promise<unknown>;
  bindQueue(cola: string, exchange: string, patron: string): Promise<unknown>;
  publish(
    exchange: string,
    routingKey: string,
    contenido: Buffer,
    opciones?: OpcionesPublicacion,
  ): boolean;
  waitForConfirms(): Promise<void>;
  consume(
    cola: string,
    alRecibir: (mensaje: MensajeCola | null) => void,
    opciones?: { noAck?: boolean },
  ): Promise<unknown>;
  ack(mensaje: MensajeCola): void;
  nack(mensaje: MensajeCola, allUpTo?: boolean, requeue?: boolean): void;
  close(): Promise<void>;
  on(evento: string, escucha: (...args: unknown[]) => void): unknown;
}

export interface ConexionCola {
  createConfirmChannel(): Promise<CanalCola>;
  close(): Promise<void>;
  on(evento: string, escucha: (...args: unknown[]) => void): unknown;
}

export type ConectarCola = (url: string) => Promise<ConexionCola>;

export interface OpcionesGestorCola {
  url?: string;
  exchange?: string;
  queue?: string;
  conectar?: ConectarCola;
  log?: (mensaje: string) => void;
}

export interface GestorCola {
  publicar(evento: Evento): Promise<void>;
  abrirCanalConsumo(): Promise<CanalCola>;
  cerrar(): Promise<void>;
}

const PATRON_BINDING = "minuta.*";

function mensajeError(error: unknown): string {
  return error instanceof Error ? error.message : String(error);
}

export function logCola(mensaje: string): void {
  // Nunca se registra RABBITMQ_URL: contiene credenciales.
  console.log(`[eventos] ${mensaje}`);
}

export const conectarCola: ConectarCola = async (url) =>
  (await connect(url)) as unknown as ConexionCola;

export function crearGestorCola(opciones: OpcionesGestorCola = {}): GestorCola {
  const url = (opciones.url ?? env.RABBITMQ_URL).trim();
  const exchange = opciones.exchange ?? env.RABBITMQ_EXCHANGE;
  const queue = opciones.queue ?? env.RABBITMQ_QUEUE;
  const conectar = opciones.conectar ?? conectarCola;
  const log = opciones.log ?? logCola;

  let conexion: ConexionCola | null = null;
  let canalPublicacion: CanalCola | null = null;
  let conectando: Promise<ConexionCola> | null = null;

  async function configurarCanal(canal: CanalCola): Promise<void> {
    await canal.prefetch(1);
    await canal.assertExchange(exchange, "topic", { durable: true });
    await canal.assertQueue(queue, { durable: true });
    await canal.bindQueue(queue, exchange, PATRON_BINDING);
  }

  async function obtenerConexion(): Promise<ConexionCola> {
    if (conexion) {
      return conexion;
    }
    if (conectando) {
      return conectando;
    }

    conectando = (async () => {
      if (url.length === 0) {
        throw new Error("RABBITMQ_URL no configurada");
      }
      const nueva = await conectar(url);
      nueva.on("error", (error: unknown) => {
        log(`error de conexion RabbitMQ: ${mensajeError(error)}`);
      });
      nueva.on("close", () => {
        // La siguiente publicacion reconecta; el consumidor tiene su propio backoff.
        conexion = null;
        canalPublicacion = null;
        log("conexion RabbitMQ cerrada");
      });
      conexion = nueva;
      return nueva;
    })();

    try {
      return await conectando;
    } finally {
      conectando = null;
    }
  }

  return {
    async publicar(evento) {
      if (!canalPublicacion) {
        const nuevaConexion = await obtenerConexion();
        const canal = await nuevaConexion.createConfirmChannel();
        await configurarCanal(canal);
        canalPublicacion = canal;
      }

      const enviado = canalPublicacion.publish(
        exchange,
        evento.tipo,
        Buffer.from(JSON.stringify(evento), "utf8"),
        {
          persistent: true,
          contentType: "application/json",
          messageId: evento.id,
          type: evento.tipo,
          timestamp: Date.now(),
        },
      );
      if (!enviado) {
        throw new Error("el canal RabbitMQ no acepto el mensaje (buffer lleno)");
      }
      await canalPublicacion.waitForConfirms();
    },

    async abrirCanalConsumo() {
      const nuevaConexion = await obtenerConexion();
      const canal = await nuevaConexion.createConfirmChannel();
      await configurarCanal(canal);
      return canal;
    },

    async cerrar() {
      const canal = canalPublicacion;
      const actual = conexion;
      canalPublicacion = null;
      conexion = null;
      conectando = null;
      if (canal) {
        await canal.close().catch(() => undefined);
      }
      if (actual) {
        await actual.close().catch(() => undefined);
      }
    },
  };
}

export interface OpcionesPublicador {
  modo?: "firestore" | "rabbitmq";
  url?: string;
  repositorio?: EventosRepository;
  gestor?: GestorCola;
  log?: (mensaje: string) => void;
  ahora?: () => string;
}

/**
 * Productor tolerante a fallos: nunca lanza hacia el controlador. Si RabbitMQ falla
 * (o no esta configurado) deja el evento en Firestore con `origen: "firestore"`.
 */
export function crearPublicadorEventos(
  opciones: OpcionesPublicador = {},
): PublicadorEventos {
  const modo = opciones.modo ?? env.EVENTOS_MODO;
  const url = (opciones.url ?? env.RABBITMQ_URL).trim();
  const repositorio = opciones.repositorio ?? eventosRepository;
  const log = opciones.log ?? logCola;
  const ahora = opciones.ahora ?? (() => new Date().toISOString());
  const gestor = opciones.gestor ?? crearGestorCola({ url, log });

  return {
    async publicar(tipo, minutaId, payload) {
      const evento: Evento = {
        id: idEvento(tipo, minutaId),
        tipo,
        minutaId,
        origen: modo,
        payload,
        createdAt: ahora(),
      };

      if (modo === "rabbitmq" && url.length > 0) {
        try {
          await gestor.publicar(evento);
          log(`evento ${evento.id} publicado en RabbitMQ`);
          return;
        } catch (error) {
          log(
            `no se pudo publicar ${evento.id} en RabbitMQ (${mensajeError(error)}); ` +
              "se guarda en Firestore",
          );
        }
      }

      try {
        await repositorio.guardar({ ...evento, origen: "firestore" });
        log(`evento ${evento.id} guardado en Firestore (origen firestore)`);
      } catch (error) {
        log(`no se pudo guardar el evento ${evento.id}: ${mensajeError(error)}`);
      }
    },
  };
}

/** Instancias reales; importarlas no abre ninguna conexion. */
export const gestorCola: GestorCola = crearGestorCola();
export const publicadorEventos: PublicadorEventos = crearPublicadorEventos({
  gestor: gestorCola,
});

export async function cerrarCola(): Promise<void> {
  await gestorCola.cerrar();
}
