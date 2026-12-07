import express from "express";
import type { Express } from "express";
import request from "supertest";
import { describe, expect, it } from "vitest";
import type { TokenVerificado } from "../src/auth/auth.service";
import {
  crearGestorCola,
  crearPublicadorEventos,
  type CanalCola,
  type ConectarCola,
  type ConexionCola,
  type MensajeCola,
} from "../src/config/queue";
import { crearMiddlewareAuth, crearRequiereRol } from "../src/middlewares/auth";
import { errorHandler } from "../src/middlewares/error";
import { iniciarConsumidor, procesarMensaje } from "../src/eventos/eventos.consumer";
import { normalizarEvento, parsearMensajeEvento } from "../src/eventos/evento.adapter";
import { crearEventosController } from "../src/eventos/eventos.controller";
import { crearEventosRouter } from "../src/eventos/eventos.routes";
import { crearEventosService } from "../src/eventos/eventos.service";
import type {
  Evento,
  EventosRepository,
  PayloadEventoMinuta,
} from "../src/eventos/evento.types";
import type { UsuariosRepository } from "../src/usuarios/usuarios.repository";
import type { RolUsuario } from "../src/usuarios/usuario.types";

const TOKEN = "token-valido-de-prueba";
const BEARER = { Authorization: `Bearer ${TOKEN}` };
const AHORA = "2026-12-04T12:00:00.000Z";

const PAYLOAD: PayloadEventoMinuta = {
  cliente: "Fersa",
  vendedor: "Bryan",
  estatus: "Pendiente",
  fecha: "04/12/2026",
  hora: "10:00:00",
};

function crearEvento(id: string, cambios: Partial<Evento> = {}): Evento {
  return {
    id,
    tipo: "minuta.creada",
    minutaId: "m1",
    origen: "firestore",
    payload: PAYLOAD,
    createdAt: AHORA,
    ...cambios,
  };
}

function crearRepoEventosFalso(inicial: Evento[] = []) {
  const guardados: Evento[] = [];
  const docs = new Map(inicial.map((evento) => [evento.id, evento]));
  const repo: EventosRepository = {
    async guardar(evento) {
      guardados.push(evento);
      docs.set(evento.id, evento);
    },
    async listar({ limit, tipo }) {
      return [...docs.values()]
        .filter((evento) => !tipo || evento.tipo === tipo)
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
        .slice(0, limit);
    },
  };
  return { repo, guardados, docs };
}

function crearCanalFalso() {
  const publicados: Array<{
    exchange: string;
    routingKey: string;
    contenido: Buffer;
    opciones?: Record<string, unknown>;
  }> = [];
  let alRecibir: ((mensaje: MensajeCola | null) => void) | null = null;
  const acks: MensajeCola[] = [];
  const nacks: Array<{ mensaje: MensajeCola; requeue: boolean | undefined }> = [];

  const canal: CanalCola = {
    async prefetch() {},
    async assertExchange() {},
    async assertQueue() {},
    async bindQueue() {},
    publish(exchange, routingKey, contenido, opciones) {
      publicados.push({ exchange, routingKey, contenido, opciones });
      return true;
    },
    async waitForConfirms() {},
    async consume(_cola, recibir) {
      alRecibir = recibir;
      return {};
    },
    ack(mensaje) {
      acks.push(mensaje);
    },
    nack(mensaje, _allUpTo, requeue) {
      nacks.push({ mensaje, requeue });
    },
    async close() {},
    on() {
      return canal;
    },
  };

  return {
    canal,
    publicados,
    acks,
    nacks,
    recibir: async (mensaje: MensajeCola | null) => {
      await (alRecibir as ((m: MensajeCola | null) => Promise<void>) | null)?.(mensaje);
    },
    tieneConsumidor: () => alRecibir !== null,
  };
}

function crearConexionFalsa(canal: CanalCola, cuenta: { canales: number }) {
  const conexion: ConexionCola = {
    async createConfirmChannel() {
      cuenta.canales += 1;
      return canal;
    },
    async close() {},
    on() {
      return conexion;
    },
  };
  return conexion;
}

function crearUsuariosFalsos(rol: RolUsuario | undefined): UsuariosRepository {
  const perfil = { uid: "u1", email: "user@test.com", rol, activo: true };
  return {
    async obtenerPorUid() {
      return perfil;
    },
    async obtenerPorEmail() {
      return perfil;
    },
    async guardar() {},
    async vincularUid() {},
  };
}

async function verificar(token: string): Promise<TokenVerificado> {
  if (token !== TOKEN) {
    throw new Error("token invalido");
  }
  return { uid: "u1", email: "user@test.com", name: "Usuario" };
}

function crearApp(opciones: { rol?: RolUsuario; sinRol?: boolean; eventos?: Evento[] } = {}) {
  const falso = crearRepoEventosFalso(opciones.eventos);
  const service = crearEventosService({ repositorio: falso.repo });
  const controller = crearEventosController({ service });

  const rol = opciones.sinRol ? undefined : (opciones.rol ?? "operador");
  const router = crearEventosRouter({
    requiereAuth: crearMiddlewareAuth({ verificarIdToken: verificar }),
    requireRol: crearRequiereRol({ usuarios: crearUsuariosFalsos(rol) }),
    controller,
  });

  const app: Express = express();
  app.use(express.json());
  app.use("/api/v1/eventos", router);
  app.use(errorHandler);

  return { app, ...falso };
}

describe("normalizacion de eventos (WP22)", () => {
  it("conserva el origen guardado en Firestore", () => {
    const evento = normalizarEvento(
      "e1",
      {
        tipo: "minuta.creada",
        minutaId: "m1",
        origen: "rabbitmq",
        payload: PAYLOAD,
        createdAt: AHORA,
      },
      "firestore",
      AHORA,
    );

    expect(evento?.origen).toBe("rabbitmq");
  });

  it("el consumidor fuerza origen rabbitmq aunque el cuerpo diga firestore", () => {
    const evento = parsearMensajeEvento(
      Buffer.from(
        JSON.stringify({
          id: "minuta.creada:m1",
          tipo: "minuta.creada",
          minutaId: "m1",
          origen: "firestore",
          payload: PAYLOAD,
          createdAt: AHORA,
        }),
        "utf8",
      ),
      undefined,
      AHORA,
    );

    expect(evento?.origen).toBe("rabbitmq");
  });
});

describe("productor de eventos (WP22)", () => {
  it("publica un mensaje persistente con messageId determinista", async () => {
    const canalFalso = crearCanalFalso();
    const cuenta = { canales: 0 };
    const conectar: ConectarCola = async () =>
      crearConexionFalsa(canalFalso.canal, cuenta);
    const gestor = crearGestorCola({
      url: "amqp://fake",
      exchange: "sago.eventos",
      queue: "sago.minutas.eventos",
      conectar,
      log: () => undefined,
    });
    const evento = crearEvento("minuta.creada:m1");

    await gestor.publicar(evento);
    await gestor.publicar(crearEvento("minuta.autorizada:m1", { tipo: "minuta.autorizada" }));

    expect(cuenta.canales).toBe(1);
    expect(canalFalso.publicados).toHaveLength(2);
    const primero = canalFalso.publicados[0]!;
    expect(primero.exchange).toBe("sago.eventos");
    expect(primero.routingKey).toBe("minuta.creada");
    expect(primero.opciones).toMatchObject({
      persistent: true,
      messageId: "minuta.creada:m1",
      type: "minuta.creada",
    });
    expect(JSON.parse(primero.contenido.toString("utf8"))).toMatchObject({
      id: "minuta.creada:m1",
      tipo: "minuta.creada",
      minutaId: "m1",
    });
  });

  it("si RabbitMQ falla cae a Firestore y nunca lanza", async () => {
    const repositorio = crearRepoEventosFalso();
    const gestor = {
      async publicar() {
        throw new Error("broker caido");
      },
      async abrirCanalConsumo() {
        throw new Error("no usado");
      },
      async cerrar() {},
    };
    const publicador = crearPublicadorEventos({
      modo: "rabbitmq",
      url: "amqp://fake",
      repositorio: repositorio.repo,
      gestor,
      log: () => undefined,
      ahora: () => AHORA,
    });

    await expect(
      publicador.publicar("minuta.creada", "m1", PAYLOAD),
    ).resolves.toBeUndefined();

    expect(repositorio.guardados).toHaveLength(1);
    expect(repositorio.guardados[0]).toMatchObject({
      id: "minuta.creada:m1",
      origen: "firestore",
      createdAt: AHORA,
    });
  });

  it("con RABBITMQ_URL vacia guarda directo en Firestore", async () => {
    const repositorio = crearRepoEventosFalso();
    const publicador = crearPublicadorEventos({
      modo: "firestore",
      url: "",
      repositorio: repositorio.repo,
      log: () => undefined,
      ahora: () => AHORA,
    });

    await publicador.publicar("minuta.autorizada", "m9", {
      ...PAYLOAD,
      estatus: "Autorizado",
    });

    expect(repositorio.guardados).toHaveLength(1);
    expect(repositorio.guardados[0]).toMatchObject({
      id: "minuta.autorizada:m9",
      tipo: "minuta.autorizada",
      minutaId: "m9",
      origen: "firestore",
    });
  });
});

describe("consumidor de eventos (WP22)", () => {
  function mensaje(evento: Record<string, unknown>): MensajeCola {
    return {
      content: Buffer.from(JSON.stringify(evento), "utf8"),
      properties: { messageId: "minuta.creada:m1" },
    };
  }

  it("escribe en Firestore y hace ack tras persistir", async () => {
    const canalFalso = crearCanalFalso();
    const repositorio = crearRepoEventosFalso();
    const consumidor = await iniciarConsumidor({
      abrirCanal: async () => canalFalso.canal,
      queue: "sago.minutas.eventos",
      repositorio: repositorio.repo,
      ahora: () => AHORA,
      log: () => undefined,
    });

    await canalFalso.recibir(
      mensaje({
        tipo: "minuta.creada",
        minutaId: "m1",
        payload: PAYLOAD,
        createdAt: AHORA,
      }),
    );

    expect(repositorio.guardados).toHaveLength(1);
    expect(repositorio.guardados[0]).toMatchObject({
      id: "minuta.creada:m1",
      origen: "rabbitmq",
    });
    expect(canalFalso.acks).toHaveLength(1);
    expect(canalFalso.nacks).toHaveLength(0);

    await consumidor.detener();
  });

  it("un mensaje invalido no escribe y hace nack sin requeue", async () => {
    const canalFalso = crearCanalFalso();
    const repositorio = crearRepoEventosFalso();
    await iniciarConsumidor({
      abrirCanal: async () => canalFalso.canal,
      queue: "sago.minutas.eventos",
      repositorio: repositorio.repo,
      log: () => undefined,
    });

    await canalFalso.recibir({
      content: Buffer.from("no es json", "utf8"),
      properties: { messageId: "roto" },
    });

    expect(repositorio.guardados).toHaveLength(0);
    expect(canalFalso.acks).toHaveLength(0);
    expect(canalFalso.nacks).toHaveLength(1);
    expect(canalFalso.nacks[0]?.requeue).toBe(false);
  });

  it("si la escritura falla hace nack con requeue", async () => {
    const canalFalso = crearCanalFalso();
    const repositorio: EventosRepository = {
      async guardar() {
        throw new Error("Firestore no disponible");
      },
      async listar() {
        return [];
      },
    };
    await iniciarConsumidor({
      abrirCanal: async () => canalFalso.canal,
      queue: "sago.minutas.eventos",
      repositorio,
      log: () => undefined,
    });

    await canalFalso.recibir(
      mensaje({
        tipo: "minuta.autorizada",
        minutaId: "m1",
        payload: { ...PAYLOAD, estatus: "Autorizado" },
        createdAt: AHORA,
      }),
    );

    expect(canalFalso.acks).toHaveLength(0);
    expect(canalFalso.nacks).toHaveLength(1);
    expect(canalFalso.nacks[0]?.requeue).toBe(true);
  });

  it("procesarMensaje rechaza payload incompleto", async () => {
    const repositorio = crearRepoEventosFalso();
    const evento = await procesarMensaje(
      Buffer.from(JSON.stringify({ tipo: "minuta.creada", minutaId: "m1" }), "utf8"),
      undefined,
      repositorio.repo,
      AHORA,
    );

    expect(evento).toBeNull();
    expect(repositorio.guardados).toHaveLength(0);
  });
});

describe("GET /api/v1/eventos (WP22)", () => {
  it("sin token responde 401", async () => {
    const { app } = crearApp();
    const res = await request(app).get("/api/v1/eventos");

    expect(res.status).toBe(401);
    expect(res.body.error.code).toBe("UNAUTHORIZED");
  });

  it("operador responde 403", async () => {
    const { app } = crearApp({ rol: "operador", eventos: [crearEvento("e1")] });
    const res = await request(app).get("/api/v1/eventos").set(BEARER);

    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe("FORBIDDEN");
  });

  it("gerente lista ordenado por createdAt descendente y filtra por tipo", async () => {
    const { app } = crearApp({
      rol: "gerente",
      eventos: [
        crearEvento("e1", { createdAt: "2026-12-01T10:00:00.000Z" }),
        crearEvento("e2", {
          tipo: "minuta.autorizada",
          createdAt: "2026-12-03T10:00:00.000Z",
        }),
        crearEvento("e3", { createdAt: "2026-12-02T10:00:00.000Z" }),
      ],
    });

    const todos = await request(app).get("/api/v1/eventos?limit=2").set(BEARER);
    expect(todos.status).toBe(200);
    expect(todos.body.items.map((e: Evento) => e.id)).toEqual(["e2", "e3"]);
    expect(todos.body.meta).toEqual({ limit: 2 });

    const creadas = await request(app)
      .get("/api/v1/eventos?tipo=minuta.creada")
      .set(BEARER);
    expect(creadas.status).toBe(200);
    expect(creadas.body.items.map((e: Evento) => e.id)).toEqual(["e3", "e1"]);
  });

  it("query invalida responde 400", async () => {
    const { app } = crearApp({ rol: "gerente" });
    const res = await request(app).get("/api/v1/eventos?limit=0").set(BEARER);

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe("VALIDATION_ERROR");
  });

  it("tipo desconocido responde 400", async () => {
    const { app } = crearApp({ rol: "gerente" });
    const res = await request(app).get("/api/v1/eventos?tipo=minuta.borrada").set(BEARER);

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe("VALIDATION_ERROR");
  });
});
