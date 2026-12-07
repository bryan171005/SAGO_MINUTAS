import express from "express";
import type { Express } from "express";
import request from "supertest";
import { describe, expect, it } from "vitest";
import type { TokenVerificado } from "../src/auth/auth.service";
import type { EntradaResumen, GeneradorResumen } from "../src/config/gemini";
import type {
  PayloadEventoMinuta,
  PublicadorEventos,
  TipoEvento,
} from "../src/eventos/evento.types";
import { crearMiddlewareAuth, crearRequiereRol } from "../src/middlewares/auth";
import { errorHandler } from "../src/middlewares/error";
import {
  aFechaLegacy,
  aISOFecha,
  normalizarMinuta,
  serializarMinuta,
} from "../src/minutas/minuta.adapter";
import { uploadFoto } from "../src/minutas/minuta.storage";
import { crearMinutasController } from "../src/minutas/minutas.controller";
import { crearMinutasRouter } from "../src/minutas/minutas.routes";
import {
  crearMinutasService,
  filtrarMinutas,
  ordenarMinutas,
  paginarMinutas,
} from "../src/minutas/minutas.service";
import {
  ConflictoTransicionError,
  type ArchivoFoto,
  type FiltrosMinutas,
  type Minuta,
  type MinutasRepository,
  type SubidorFotos,
} from "../src/minutas/minuta.types";
import type { UsuariosRepository } from "../src/usuarios/usuarios.repository";
import type { RolUsuario } from "../src/usuarios/usuario.types";

const AHORA = "2026-11-25T12:00:00.000Z";
const TOKEN = "token-valido-de-prueba";
const BEARER = { Authorization: `Bearer ${TOKEN}` };

function minutaBase(id: string, cambios: Partial<Minuta> = {}): Minuta {
  return {
    id,
    cliente: "Fersa",
    vendedor: "Bryan",
    clienteId: null,
    clienteNombre: "Fersa",
    vendedorId: null,
    vendedorNombre: "Bryan",
    fecha: "15/11/2026",
    fechaISO: "2026-11-15",
    hora: "10:30:00",
    detalles: "Visita",
    actividades: {
      talachear: true,
      semaforear: false,
      recolectarDesecho: false,
      recolectarRenovado: false,
    },
    estatus: "Pendiente",
    fotoUrl: null,
    ubicacion: null,
    createdAt: AHORA,
    updatedAt: AHORA,
    resumenIA: null,
    resumenIAAt: null,
    resumenIAModelo: null,
    ...cambios,
  };
}

const CUERPO_VALIDO = {
  cliente: "Fersa",
  vendedor: "Bryan",
  fecha: "25/11/2026",
  hora: "09:15",
  detalles: "Revision",
  actividades: {
    talachear: true,
    semaforear: false,
    recolectarDesecho: true,
    recolectarRenovado: false,
  },
};

/** Repositorio en memoria: simula la transaccion y cuenta escrituras. */
function crearRepoFalso(inicial: Minuta[] = []) {
  const docs = new Map(inicial.map((minuta) => [minuta.id, { ...minuta }]));
  const escrituras = { crear: 0, estatus: 0, foto: 0, resumen: 0 };
  let contador = 0;
  let conflictoConcurrente = false;

  const repo: MinutasRepository = {
    async crear(datos, usuario, ahora) {
      if (datos.idLocal && docs.has(datos.idLocal)) {
        return { minuta: { ...docs.get(datos.idLocal)! }, creada: false };
      }
      escrituras.crear += 1;
      const id = datos.idLocal ?? `m${++contador}`;
      const guardada = normalizarMinuta(id, serializarMinuta(datos, usuario, ahora));
      docs.set(id, guardada);
      return { minuta: guardada, creada: true };
    },
    async obtenerPorId(id) {
      const minuta = docs.get(id);
      return minuta ? { ...minuta } : null;
    },
    async listar() {
      return [...docs.values()].map((minuta) => ({ ...minuta }));
    },
    async actualizarEstatus(id, estatus, ahora) {
      const actual = docs.get(id);
      if (!actual) {
        return null;
      }
      if (conflictoConcurrente) {
        throw new ConflictoTransicionError("cambio concurrente");
      }
      if (actual.estatus !== "Pendiente") {
        throw new ConflictoTransicionError("la minuta ya fue resuelta");
      }
      escrituras.estatus += 1;
      const actualizada = { ...actual, estatus, updatedAt: ahora };
      docs.set(id, actualizada);
      return actualizada;
    },
    async guardarFotoUrl(id, fotoUrl, ahora) {
      const actual = docs.get(id);
      if (!actual) {
        return null;
      }
      escrituras.foto += 1;
      const actualizada = { ...actual, fotoUrl, updatedAt: ahora };
      docs.set(id, actualizada);
      return actualizada;
    },
    async guardarResumenIA(id, resumen, modelo, ahora) {
      const actual = docs.get(id);
      if (!actual) {
        return null;
      }
      escrituras.resumen += 1;
      const actualizada = {
        ...actual,
        resumenIA: resumen,
        resumenIAAt: ahora,
        resumenIAModelo: modelo,
        updatedAt: ahora,
      };
      docs.set(id, actualizada);
      return actualizada;
    },
    async eliminar(id) {
      const actual = docs.get(id);
      if (!actual) {
        return null;
      }
      docs.delete(id);
      return { ...actual };
    },
  };

  return {
    repo,
    docs,
    escrituras,
    forzarConflicto: () => {
      conflictoConcurrente = true;
    },
  };
}

function crearSubidorFalso(opciones: { fallaAlEliminar?: boolean } = {}) {
  const llamadas: Array<{ id: string; archivo: ArchivoFoto }> = [];
  const eliminadas: string[] = [];
  const subidor: SubidorFotos = {
    async subir(id, archivo) {
      llamadas.push({ id, archivo });
      return `https://storage.test/fotos/${id}.png?alt=media`;
    },
    async eliminar(id) {
      if (opciones.fallaAlEliminar) {
        throw new Error("Storage no disponible");
      }
      eliminadas.push(id);
    },
  };
  return { subidor, llamadas, eliminadas };
}

function crearGeneradorFalso(opciones: { falla?: boolean; texto?: string } = {}) {
  const llamadas: EntradaResumen[] = [];
  const generador: GeneradorResumen = {
    modelo: "gemini-test",
    async generar(entrada) {
      llamadas.push(entrada);
      if (opciones.falla) {
        throw new Error("respuesta cruda de Google que no debe filtrarse");
      }
      return opciones.texto ?? "Se realizo la visita programada sin incidencias.";
    },
  };
  return { generador, llamadas };
}

function crearPublicadorFalso() {
  const eventos: Array<{
    tipo: TipoEvento;
    minutaId: string;
    payload: PayloadEventoMinuta;
  }> = [];
  const publicador: PublicadorEventos = {
    async publicar(tipo, minutaId, payload) {
      eventos.push({ tipo, minutaId, payload });
    },
  };
  return { publicador, eventos };
}

function crearUsuariosFalsos(
  rol: RolUsuario | undefined,
  nombre = "Bryan",
): UsuariosRepository {
  const perfil = { uid: "u1", email: "user@test.com", nombre, rol, activo: true };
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

interface OpcionesApp {
  minutas?: Minuta[];
  rol?: RolUsuario;
  sinRol?: boolean;
  generador?: GeneradorResumen;
  fallaStorageAlEliminar?: boolean;
  /** Nombre del perfil autenticado; por defecto "Bryan" (el vendedor de `minutaBase`). */
  nombrePerfil?: string;
}

function crearApp(opciones: OpcionesApp = {}) {
  const falso = crearRepoFalso(opciones.minutas);
  const subida = crearSubidorFalso({ fallaAlEliminar: opciones.fallaStorageAlEliminar });
  const publicacion = crearPublicadorFalso();
  const service = crearMinutasService({
    repositorio: falso.repo,
    generador: opciones.generador,
    publicador: publicacion.publicador,
    ahora: () => AHORA,
  });
  const controller = crearMinutasController({ service, subirFoto: subida.subidor });
  const rol = opciones.sinRol ? undefined : (opciones.rol ?? "operador");
  const router = crearMinutasRouter({
    requiereAuth: crearMiddlewareAuth({ verificarIdToken: verificar }),
    requireRol: crearRequiereRol({ usuarios: crearUsuariosFalsos(rol, opciones.nombrePerfil) }),
    controller,
    subirFoto: uploadFoto.single("foto"),
  });

  const app: Express = express();
  app.use(express.json());
  app.use("/api/v1/minutas", router);
  app.use(errorHandler);

  return { app, ...falso, ...subida, ...publicacion };
}

describe("GET /api/v1/minutas", () => {
  it("sin token responde 401", async () => {
    const { app } = crearApp();
    const res = await request(app).get("/api/v1/minutas");

    expect(res.status).toBe(401);
    expect(res.body.error.code).toBe("UNAUTHORIZED");
  });

  it("con token devuelve items y meta de paginacion", async () => {
    const { app } = crearApp({
      minutas: [
        minutaBase("a", { fecha: "15/11/2026", fechaISO: "2026-11-15" }),
        minutaBase("b", { fecha: "20/11/2026", fechaISO: "2026-11-20" }),
      ],
    });
    const res = await request(app).get("/api/v1/minutas").set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.items).toHaveLength(2);
    expect(res.body.meta).toEqual({ page: 1, limit: 20, total: 2, totalPages: 1 });
  });

  it("un operador solo recibe sus minutas aunque pida otro vendedor por query", async () => {
    const { app } = crearApp({
      minutas: [
        minutaBase("mia", { creadoPor: "u1", vendedor: "Bryan", vendedorNombre: "Bryan" }),
        minutaBase("ajena", {
          creadoPor: "u2",
          vendedor: "Otro",
          vendedorNombre: "Otro",
          vendedorId: "u2",
        }),
      ],
    });
    const res = await request(app).get("/api/v1/minutas?vendedor=Otro").set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.items.map((m: Minuta) => m.id)).toEqual(["mia"]);
    expect(res.body.meta.total).toBe(1);
  });

  it("un operador no puede ver el detalle de una minuta ajena (404, no 403)", async () => {
    const { app } = crearApp({
      minutas: [minutaBase("ajena", { creadoPor: "u2", vendedorNombre: "Otro", vendedor: "Otro" })],
    });
    const res = await request(app).get("/api/v1/minutas/ajena").set(BEARER);

    expect(res.status).toBe(404);
    expect(res.body.error.code).toBe("NOT_FOUND");
  });

  it("un gerente ve todas las minutas y cualquier detalle", async () => {
    const { app } = crearApp({
      rol: "gerente",
      minutas: [
        minutaBase("mia", { creadoPor: "u1" }),
        minutaBase("ajena", { creadoPor: "u2", vendedor: "Otro", vendedorNombre: "Otro" }),
      ],
    });
    const lista = await request(app).get("/api/v1/minutas").set(BEARER);
    const detalle = await request(app).get("/api/v1/minutas/ajena").set(BEARER);

    expect(lista.status).toBe(200);
    expect(lista.body.items.map((m: Minuta) => m.id).sort()).toEqual(["ajena", "mia"]);
    expect(detalle.status).toBe(200);
    expect(detalle.body.minuta.id).toBe("ajena");
  });

  it("filtra por estatus", async () => {
    const { app } = crearApp({
      minutas: [
        minutaBase("a"),
        minutaBase("b", { estatus: "Autorizado" }),
        minutaBase("c", { estatus: "Rechazado" }),
      ],
    });
    const res = await request(app).get("/api/v1/minutas?estatus=Autorizado").set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.items.map((m: Minuta) => m.id)).toEqual(["b"]);
    expect(res.body.meta.total).toBe(1);
  });

  it("filtra cliente sin distinguir mayusculas", async () => {
    const { app } = crearApp({
      minutas: [minutaBase("a"), minutaBase("b", { cliente: "Setramex", clienteNombre: "Setramex" })],
    });
    const res = await request(app).get("/api/v1/minutas?cliente=fersa").set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.items.map((m: Minuta) => m.id)).toEqual(["a"]);
  });

  it("filtra por rango de fechas usando fechaISO", async () => {
    const { app } = crearApp({
      minutas: [
        minutaBase("a", { fecha: "15/11/2026", fechaISO: "2026-11-15" }),
        minutaBase("b", { fecha: "25/11/2026", fechaISO: "2026-11-25" }),
      ],
    });
    const res = await request(app)
      .get("/api/v1/minutas?fechaDesde=20/11/2026&fechaHasta=2026-11-30")
      .set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.items.map((m: Minuta) => m.id)).toEqual(["b"]);
  });

  it("ordena y pagina de forma estable", async () => {
    const { app } = crearApp({
      minutas: [
        minutaBase("c", { fecha: "25/11/2026", fechaISO: "2026-11-25" }),
        minutaBase("a", { fecha: "15/11/2026", fechaISO: "2026-11-15" }),
        minutaBase("b", { fecha: "20/11/2026", fechaISO: "2026-11-20" }),
      ],
    });
    const res = await request(app)
      .get("/api/v1/minutas?orderBy=fecha&order=asc&page=2&limit=1")
      .set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.items.map((m: Minuta) => m.id)).toEqual(["b"]);
    expect(res.body.meta).toEqual({ page: 2, limit: 1, total: 3, totalPages: 3 });
  });

  it("query invalida responde 400 VALIDATION_ERROR", async () => {
    const { app } = crearApp();
    const res = await request(app).get("/api/v1/minutas?limit=0").set(BEARER);

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe("VALIDATION_ERROR");
  });

  it("id inexistente responde 404", async () => {
    const { app } = crearApp();
    const res = await request(app).get("/api/v1/minutas/no-existe").set(BEARER);

    expect(res.status).toBe(404);
    expect(res.body.error).toEqual({ code: "NOT_FOUND", message: "Minuta no encontrada" });
  });
});

describe("POST /api/v1/minutas", () => {
  it("sin token responde 401 y no escribe", async () => {
    const { app, escrituras } = crearApp();
    const res = await request(app).post("/api/v1/minutas").send(CUERPO_VALIDO);

    expect(res.status).toBe(401);
    expect(escrituras.crear).toBe(0);
  });

  it("operador crea minuta en Pendiente con campos compatibles", async () => {
    const { app, escrituras, eventos } = crearApp();
    const res = await request(app).post("/api/v1/minutas").set(BEARER).send(CUERPO_VALIDO);

    expect(res.status).toBe(201);
    expect(res.body.minuta).toMatchObject({
      estatus: "Pendiente",
      fecha: "25/11/2026",
      fechaISO: "2026-11-25",
      hora: "09:15:00",
      cliente: "Fersa",
      clienteNombre: "Fersa",
      vendedor: "Bryan",
      vendedorNombre: "Bryan",
    });
    expect(escrituras.crear).toBe(1);
    expect(eventos).toHaveLength(1);
    expect(eventos[0]).toMatchObject({
      tipo: "minuta.creada",
      minutaId: res.body.minuta.id,
      payload: { cliente: "Fersa", vendedor: "Bryan", estatus: "Pendiente" },
    });
  });

  it("el operador no puede suplantar a otro vendedor: manda el cuerpo pero el servidor usa su perfil", async () => {
    const { app } = crearApp();
    const res = await request(app)
      .post("/api/v1/minutas")
      .set(BEARER)
      .send({ ...CUERPO_VALIDO, vendedor: "Otro Vendedor" });

    expect(res.status).toBe(201);
    expect(res.body.minuta).toMatchObject({ vendedor: "Bryan", vendedorNombre: "Bryan" });
  });

  it("con idLocal el id de la minuta es ese idLocal y responde 201", async () => {
    const { app, docs, escrituras } = crearApp();
    const res = await request(app)
      .post("/api/v1/minutas")
      .set(BEARER)
      .send({ ...CUERPO_VALIDO, idLocal: "5c171b27-b5a6-4536-bb13-1f8d41cb9291" });

    expect(res.status).toBe(201);
    expect(res.body.minuta.id).toBe("5c171b27-b5a6-4536-bb13-1f8d41cb9291");
    expect(docs.has("5c171b27-b5a6-4536-bb13-1f8d41cb9291")).toBe(true);
    expect(escrituras.crear).toBe(1);
  });

  it("repetir el mismo idLocal no duplica: responde 200 con la minuta existente", async () => {
    const { app, docs, escrituras, eventos } = crearApp();
    const cuerpo = { ...CUERPO_VALIDO, idLocal: "reintento-worker-0001" };

    const primera = await request(app).post("/api/v1/minutas").set(BEARER).send(cuerpo);
    const segunda = await request(app).post("/api/v1/minutas").set(BEARER).send(cuerpo);

    expect(primera.status).toBe(201);
    expect(segunda.status).toBe(200);
    expect(segunda.body.minuta.id).toBe("reintento-worker-0001");
    expect(segunda.body.minuta.createdAt).toBe(primera.body.minuta.createdAt);
    expect(escrituras.crear).toBe(1);
    expect(docs.size).toBe(1);
    // El 200 idempotente no vuelve a publicar: se evita un evento duplicado.
    expect(eventos).toHaveLength(1);
    expect(eventos[0]?.tipo).toBe("minuta.creada");
  });

  it("idLocal invalido responde 400 y no escribe", async () => {
    for (const idLocal of ["corto", "con espacios aqui", "../ruta/evil-id", "x".repeat(65)]) {
      const { app, escrituras } = crearApp();
      const res = await request(app)
        .post("/api/v1/minutas")
        .set(BEARER)
        .send({ ...CUERPO_VALIDO, idLocal });

      expect(res.status, idLocal).toBe(400);
      expect(escrituras.crear, idLocal).toBe(0);
    }
  });

  it("sin idLocal sigue creando con id autogenerado y 201", async () => {
    const { app, escrituras } = crearApp();
    const res = await request(app).post("/api/v1/minutas").set(BEARER).send(CUERPO_VALIDO);

    expect(res.status).toBe(201);
    expect(res.body.minuta.id).toMatch(/^m\d+$/);
    expect(escrituras.crear).toBe(1);
  });

  it("gerente tambien puede crear", async () => {
    const { app } = crearApp({ rol: "gerente" });
    const res = await request(app).post("/api/v1/minutas").set(BEARER).send(CUERPO_VALIDO);

    expect(res.status).toBe(201);
  });

  it("usuario sin rol responde 403", async () => {
    const { app, escrituras } = crearApp({ sinRol: true });
    const res = await request(app).post("/api/v1/minutas").set(BEARER).send(CUERPO_VALIDO);

    expect(res.status).toBe(403);
    expect(res.body.error.message).toBe("Rol insuficiente");
    expect(escrituras.crear).toBe(0);
  });

  it("body sin cliente responde 400 y no escribe", async () => {
    const { app, escrituras } = crearApp();
    const { cliente: _cliente, ...incompleto } = CUERPO_VALIDO;
    const res = await request(app).post("/api/v1/minutas").set(BEARER).send(incompleto);

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe("VALIDATION_ERROR");
    expect(escrituras.crear).toBe(0);
  });

  it("fecha inexistente responde 400", async () => {
    const { app } = crearApp();
    const res = await request(app)
      .post("/api/v1/minutas")
      .set(BEARER)
      .send({ ...CUERPO_VALIDO, fecha: "31/02/2026" });

    expect(res.status).toBe(400);
    expect(res.body.error.message).toContain("fecha");
  });

  it("actividades ausentes se default a false", async () => {
    const { app } = crearApp();
    const { actividades: _actividades, ...sinActividades } = CUERPO_VALIDO;
    const res = await request(app)
      .post("/api/v1/minutas")
      .set(BEARER)
      .send(sinActividades);

    expect(res.status).toBe(201);
    expect(res.body.minuta.actividades).toEqual({
      talachear: false,
      semaforear: false,
      recolectarDesecho: false,
      recolectarRenovado: false,
    });
  });
});

describe("PATCH /api/v1/minutas/:id/estatus", () => {
  it("operador no puede cambiar el estatus (403)", async () => {
    const { app, escrituras } = crearApp({ minutas: [minutaBase("m1")] });
    const res = await request(app)
      .patch("/api/v1/minutas/m1/estatus")
      .set(BEARER)
      .send({ estatus: "Autorizado" });

    expect(res.status).toBe(403);
    expect(escrituras.estatus).toBe(0);
  });

  it("gerente autoriza una minuta Pendiente", async () => {
    const { app, docs, escrituras, eventos } = crearApp({
      minutas: [minutaBase("m1")],
      rol: "gerente",
    });
    const res = await request(app)
      .patch("/api/v1/minutas/m1/estatus")
      .set(BEARER)
      .send({ estatus: "Autorizado" });

    expect(res.status).toBe(200);
    expect(res.body.minuta.estatus).toBe("Autorizado");
    expect(docs.get("m1")?.estatus).toBe("Autorizado");
    expect(escrituras.estatus).toBe(1);
    expect(eventos).toHaveLength(1);
    expect(eventos[0]).toMatchObject({
      tipo: "minuta.autorizada",
      minutaId: "m1",
      payload: { estatus: "Autorizado" },
    });
  });

  it("gerente rechaza y publica minuta.rechazada una sola vez", async () => {
    const { app, eventos } = crearApp({
      minutas: [minutaBase("m1")],
      rol: "gerente",
    });
    const res = await request(app)
      .patch("/api/v1/minutas/m1/estatus")
      .set(BEARER)
      .send({ estatus: "Rechazado" });

    expect(res.status).toBe(200);
    expect(eventos).toHaveLength(1);
    expect(eventos[0]).toMatchObject({
      tipo: "minuta.rechazada",
      minutaId: "m1",
      payload: { estatus: "Rechazado" },
    });
  });

  it("minuta ya resuelta responde 409 CONFLICT", async () => {
    const { app, escrituras } = crearApp({
      minutas: [minutaBase("m1", { estatus: "Autorizado" })],
      rol: "gerente",
    });
    const res = await request(app)
      .patch("/api/v1/minutas/m1/estatus")
      .set(BEARER)
      .send({ estatus: "Rechazado" });

    expect(res.status).toBe(409);
    expect(res.body.error.code).toBe("CONFLICT");
    expect(escrituras.estatus).toBe(0);
  });

  it("conflicto de transaccion concurrente se traduce a 409", async () => {
    const falso = crearApp({ minutas: [minutaBase("m1")], rol: "gerente" });
    falso.forzarConflicto();
    const res = await request(falso.app)
      .patch("/api/v1/minutas/m1/estatus")
      .set(BEARER)
      .send({ estatus: "Autorizado" });

    expect(res.status).toBe(409);
    expect(res.body.error.code).toBe("CONFLICT");
  });

  it("id inexistente responde 404", async () => {
    const { app } = crearApp({ rol: "gerente" });
    const res = await request(app)
      .patch("/api/v1/minutas/no-existe/estatus")
      .set(BEARER)
      .send({ estatus: "Autorizado" });

    expect(res.status).toBe(404);
  });

  it("estatus no permitido responde 400", async () => {
    const { app } = crearApp({ minutas: [minutaBase("m1")], rol: "gerente" });
    const res = await request(app)
      .patch("/api/v1/minutas/m1/estatus")
      .set(BEARER)
      .send({ estatus: "Pendiente" });

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe("VALIDATION_ERROR");
  });
});

describe("POST /api/v1/minutas/:id/foto", () => {
  it("sin token responde 401", async () => {
    const { app, llamadas } = crearApp();
    const res = await request(app)
      .post("/api/v1/minutas/m1/foto")
      .attach("foto", Buffer.alloc(16), { filename: "foto.png", contentType: "image/png" });

    expect(res.status).toBe(401);
    expect(llamadas).toHaveLength(0);
  });

  it("sin archivo responde 400", async () => {
    const { app } = crearApp({ minutas: [minutaBase("m1")] });
    const res = await request(app).post("/api/v1/minutas/m1/foto").set(BEARER);

    expect(res.status).toBe(400);
    expect(res.body.error.message).toBe("El archivo foto es obligatorio");
  });

  it("sube la foto y guarda la URL", async () => {
    const { app, docs, llamadas, escrituras } = crearApp({ minutas: [minutaBase("m1")] });
    const res = await request(app)
      .post("/api/v1/minutas/m1/foto")
      .set(BEARER)
      .attach("foto", Buffer.alloc(64), { filename: "foto.png", contentType: "image/png" });

    expect(res.status).toBe(200);
    expect(res.body.minuta.fotoUrl).toBe("https://storage.test/fotos/m1.png?alt=media");
    expect(docs.get("m1")?.fotoUrl).toBe(res.body.minuta.fotoUrl);
    expect(llamadas).toHaveLength(1);
    expect(llamadas[0].id).toBe("m1");
    expect(escrituras.foto).toBe(1);
  });

  it("tipo no raster responde 415", async () => {
    const { app, llamadas } = crearApp({ minutas: [minutaBase("m1")] });
    const res = await request(app)
      .post("/api/v1/minutas/m1/foto")
      .set(BEARER)
      .attach("foto", Buffer.from("<svg/>"), { filename: "foto.svg", contentType: "image/svg+xml" });

    expect(res.status).toBe(415);
    expect(res.body.error.code).toBe("UNSUPPORTED_MEDIA_TYPE");
    expect(llamadas).toHaveLength(0);
  });

  it("archivo mayor a 5 MB responde 413", async () => {
    const { app, llamadas } = crearApp({ minutas: [minutaBase("m1")] });
    const res = await request(app)
      .post("/api/v1/minutas/m1/foto")
      .set(BEARER)
      .attach("foto", Buffer.alloc(5 * 1024 * 1024 + 1), {
        filename: "grande.png",
        contentType: "image/png",
      });

    expect(res.status).toBe(413);
    expect(res.body.error.code).toBe("PAYLOAD_TOO_LARGE");
    expect(llamadas).toHaveLength(0);
  });

  it("minuta inexistente responde 404 sin subir el archivo a Storage", async () => {
    const { app, llamadas } = crearApp();
    const res = await request(app)
      .post("/api/v1/minutas/no-existe/foto")
      .set(BEARER)
      .attach("foto", Buffer.alloc(16), { filename: "foto.png", contentType: "image/png" });

    expect(res.status).toBe(404);
    expect(llamadas).toHaveLength(0);
  });
});

describe("adaptadores y helpers puros", () => {
  it("normaliza fechas en ambos sentidos y rechaza fechas inexistentes", () => {
    expect(aISOFecha("25/11/2026")).toBe("2026-11-25");
    expect(aISOFecha("2026-11-25T09:00:00.000Z")).toBe("2026-11-25");
    expect(aISOFecha("31/02/2026")).toBeNull();
    expect(aFechaLegacy("2026-11-25")).toBe("25/11/2026");
  });

  it("serializarMinuta escribe campos viejos y nuevos a la vez", () => {
    const documento = serializarMinuta(
      { ...CUERPO_VALIDO, latitud: 19.5, longitud: -99.1, ubicacionTexto: "Planta Fersa" },
      { uid: "u1" },
      AHORA,
    );

    expect(documento).toMatchObject({
      cliente: "Fersa",
      clienteNombre: "Fersa",
      fecha: "25/11/2026",
      fechaISO: "2026-11-25",
      estatus: "Pendiente",
      creadoPor: "u1",
    });
    expect(documento.ubicacion).toEqual({
      latitud: 19.5,
      longitud: -99.1,
      texto: "Planta Fersa",
    });
  });

  it("normalizarMinuta lee documentos legacy sin campos nuevos", () => {
    const minuta = normalizarMinuta("legacy-1", {
      cliente: "Fersa",
      vendedor: "Bryan",
      fecha: "15/11/2026",
      hora: "10:30:00",
      detalles: "Visita",
      estatus: "Autorizado",
      actividades: { talachear: true },
      latitud: 19.5,
      longitud: -99.1,
      ubicacionTexto: "Planta",
    });

    expect(minuta).toMatchObject({
      id: "legacy-1",
      fechaISO: "2026-11-15",
      estatus: "Autorizado",
      fotoUrl: null,
    });
    expect(minuta.actividades.semaforear).toBe(false);
    expect(minuta.ubicacion?.latitud).toBe(19.5);
  });

  it("filtrar, ordenar y paginar funcionan sin repositorio", () => {
    const filtros: FiltrosMinutas = {
      page: 1,
      limit: 1,
      estatus: "Pendiente",
      orderBy: "fecha",
      order: "asc",
    };
    const items = [
      minutaBase("b", { fecha: "20/11/2026", fechaISO: "2026-11-20" }),
      minutaBase("a", { fecha: "15/11/2026", fechaISO: "2026-11-15" }),
    ];
    const resultado = paginarMinutas(
      ordenarMinutas(filtrarMinutas(items, filtros), filtros),
      filtros,
    );

    expect(resultado.items.map((m) => m.id)).toEqual(["a"]);
    expect(resultado.meta).toEqual({ page: 1, limit: 1, total: 2, totalPages: 2 });
  });
});

describe("POST /api/v1/minutas/:id/resumen", () => {
  it("sin token responde 401", async () => {
    const { generador, llamadas } = crearGeneradorFalso();
    const { app } = crearApp({ minutas: [minutaBase("m1")], generador });

    const res = await request(app).post("/api/v1/minutas/m1/resumen").send({});

    expect(res.status).toBe(401);
    expect(res.body.error.code).toBe("UNAUTHORIZED");
    expect(llamadas).toHaveLength(0);
  });

  it("forzar con un tipo invalido responde 400", async () => {
    const { generador, llamadas } = crearGeneradorFalso();
    const { app } = crearApp({ minutas: [minutaBase("m1")], generador });

    const res = await request(app)
      .post("/api/v1/minutas/m1/resumen")
      .set(BEARER)
      .send({ forzar: "si" });

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe("VALIDATION_ERROR");
    expect(llamadas).toHaveLength(0);
  });

  it("genera y persiste el resumen en la primera llamada", async () => {
    const { generador, llamadas } = crearGeneradorFalso();
    const { app, docs } = crearApp({ minutas: [minutaBase("m1")], generador });

    const res = await request(app)
      .post("/api/v1/minutas/m1/resumen")
      .set(BEARER)
      .send({});

    expect(res.status).toBe(200);
    expect(res.body.minuta.resumenIA).toBe("Se realizo la visita programada sin incidencias.");
    expect(res.body.minuta.resumenIAModelo).toBe("gemini-test");
    expect(res.body.minuta.resumenIAAt).toBe(AHORA);
    expect(llamadas).toHaveLength(1);
    expect(llamadas[0]).toMatchObject({
      clienteNombre: "Fersa",
      vendedorNombre: "Bryan",
      actividades: ["talacheo"],
    });
    // Persistencia real de los tres campos en el repositorio.
    expect(docs.get("m1")).toMatchObject({
      resumenIA: "Se realizo la visita programada sin incidencias.",
      resumenIAAt: AHORA,
      resumenIAModelo: "gemini-test",
    });
  });

  it("usa el resumen cacheado en la segunda llamada sin invocar al generador", async () => {
    const { generador, llamadas } = crearGeneradorFalso();
    const { app } = crearApp({ minutas: [minutaBase("m1")], generador });

    const primera = await request(app).post("/api/v1/minutas/m1/resumen").set(BEARER).send({});
    const segunda = await request(app).post("/api/v1/minutas/m1/resumen").set(BEARER).send({});

    expect(primera.status).toBe(200);
    expect(segunda.status).toBe(200);
    expect(segunda.body.minuta.resumenIA).toBe(primera.body.minuta.resumenIA);
    expect(llamadas).toHaveLength(1);
  });

  it("con forzar=true regenera el resumen", async () => {
    const { generador, llamadas } = crearGeneradorFalso();
    const { app } = crearApp({ minutas: [minutaBase("m1")], generador });

    await request(app).post("/api/v1/minutas/m1/resumen").set(BEARER).send({});
    const res = await request(app)
      .post("/api/v1/minutas/m1/resumen")
      .set(BEARER)
      .send({ forzar: true });

    expect(res.status).toBe(200);
    expect(llamadas).toHaveLength(2);
  });

  it("responde 404 si la minuta no existe", async () => {
    const { generador, llamadas } = crearGeneradorFalso();
    const { app } = crearApp({ generador });

    const res = await request(app).post("/api/v1/minutas/no-existe/resumen").set(BEARER).send({});

    expect(res.status).toBe(404);
    expect(res.body.error.code).toBe("NOT_FOUND");
    expect(llamadas).toHaveLength(0);
  });

  it("traduce el fallo del generador a 502 sin filtrar la respuesta cruda", async () => {
    const { generador } = crearGeneradorFalso({ falla: true });
    const { app, docs } = crearApp({ minutas: [minutaBase("m1")], generador });

    const res = await request(app).post("/api/v1/minutas/m1/resumen").set(BEARER).send({});

    expect(res.status).toBe(502);
    expect(res.body.error.code).toBe("AI_UNAVAILABLE");
    expect(res.body.error.message).not.toContain("Google");
    expect(docs.get("m1")?.resumenIA).toBeNull();
  });

  it("responde 502 si el generador devuelve texto vacio", async () => {
    const { generador } = crearGeneradorFalso({ texto: "   " });
    const { app } = crearApp({ minutas: [minutaBase("m1")], generador });

    const res = await request(app).post("/api/v1/minutas/m1/resumen").set(BEARER).send({});

    expect(res.status).toBe(502);
    expect(res.body.error.code).toBe("AI_UNAVAILABLE");
  });

  it("acepta un resumen previo guardado en Firestore sin llamar al generador", async () => {
    const { generador, llamadas } = crearGeneradorFalso();
    const { app } = crearApp({
      minutas: [minutaBase("m1", { resumenIA: "Resumen ya guardado.", resumenIAModelo: "previo" })],
      generador,
    });

    const res = await request(app).post("/api/v1/minutas/m1/resumen").set(BEARER).send({});

    expect(res.status).toBe(200);
    expect(res.body.minuta.resumenIA).toBe("Resumen ya guardado.");
    expect(llamadas).toHaveLength(0);
  });
});

describe("DELETE /api/v1/minutas/:id", () => {
  it("sin token responde 401", async () => {
    const { app } = crearApp({ minutas: [minutaBase("m1")], rol: "gerente" });
    const res = await request(app).delete("/api/v1/minutas/m1");

    expect(res.status).toBe(401);
  });

  it("un operador no puede eliminar (403) y no toca Storage", async () => {
    const { app, eliminadas, docs } = crearApp({ minutas: [minutaBase("m1")], rol: "operador" });
    const res = await request(app).delete("/api/v1/minutas/m1").set(BEARER);

    expect(res.status).toBe(403);
    expect(eliminadas).toHaveLength(0);
    expect(docs.has("m1")).toBe(true);
  });

  it("el gerente elimina la minuta y su documento desaparece", async () => {
    const { app, docs } = crearApp({ minutas: [minutaBase("m1")], rol: "gerente" });
    const res = await request(app).delete("/api/v1/minutas/m1").set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.minuta.id).toBe("m1");
    expect(docs.has("m1")).toBe(false);
  });

  it("si la minuta tiene foto, tambien se borra de Storage", async () => {
    const { app, eliminadas, docs } = crearApp({
      minutas: [
        minutaBase("m1", { fotoUrl: "https://storage.test/fotos/m1.jpg?alt=media" }),
      ],
      rol: "gerente",
    });

    const res = await request(app).delete("/api/v1/minutas/m1").set(BEARER);

    expect(res.status).toBe(200);
    expect(eliminadas).toEqual(["m1"]);
    expect(docs.has("m1")).toBe(false);
  });

  it("sin foto no se llama a Storage", async () => {
    const { app, eliminadas } = crearApp({ minutas: [minutaBase("m1")], rol: "gerente" });
    const res = await request(app).delete("/api/v1/minutas/m1").set(BEARER);

    expect(res.status).toBe(200);
    expect(eliminadas).toHaveLength(0);
  });

  it("id inexistente responde 404 y no toca Storage", async () => {
    const { app, eliminadas } = crearApp({ rol: "gerente" });
    const res = await request(app).delete("/api/v1/minutas/no-existe").set(BEARER);

    expect(res.status).toBe(404);
    expect(eliminadas).toHaveLength(0);
  });

  it("si Storage falla responde 502 y conserva la minuta", async () => {
    const { app, docs } = crearApp({
      minutas: [
        minutaBase("m1", { fotoUrl: "https://storage.test/fotos/m1.jpg?alt=media" }),
      ],
      rol: "gerente",
      fallaStorageAlEliminar: true,
    });

    const res = await request(app).delete("/api/v1/minutas/m1").set(BEARER);

    expect(res.status).toBe(502);
    expect(res.body.error.code).toBe("STORAGE_UNAVAILABLE");
    expect(docs.has("m1")).toBe(true);
  });
});
