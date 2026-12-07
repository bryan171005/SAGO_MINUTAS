import express from "express";
import type { Express } from "express";
import request from "supertest";
import { describe, expect, it } from "vitest";
import type { TokenVerificado } from "../src/auth/auth.service";
import {
  normalizarCliente,
  serializarBajaCliente,
  serializarCambiosCliente,
  serializarCliente,
} from "../src/clientes/clientes.adapter";
import { crearClientesController } from "../src/clientes/clientes.controller";
import { crearClientesRouter } from "../src/clientes/clientes.routes";
import {
  crearClientesService,
  filtrarActivos as filtrarClientesActivos,
} from "../src/clientes/clientes.service";
import type { Cliente, ClientesRepository } from "../src/clientes/cliente.types";
import { crearMiddlewareAuth, crearRequiereRol } from "../src/middlewares/auth";
import { errorHandler } from "../src/middlewares/error";
import { crearMetricasController } from "../src/metricas/metricas.controller";
import { crearMetricasRouter } from "../src/metricas/metricas.routes";
import {
  calcularMetricas,
  crearMetricasService,
} from "../src/metricas/metricas.service";
import type { Minuta, MinutasRepository } from "../src/minutas/minuta.types";
import type { UsuariosRepository } from "../src/usuarios/usuarios.repository";
import type { RolUsuario, UsuarioPerfilExistente } from "../src/usuarios/usuario.types";
import { crearUsuariosCatalogoController } from "../src/usuarios/usuarios.catalogo.controller";
import { crearUsuariosCatalogoRouter } from "../src/usuarios/usuarios.catalogo.routes";
import {
  crearUsuariosCatalogoService,
  filtrarActivos as filtrarUsuariosActivos,
} from "../src/usuarios/usuarios.catalogo.service";
import type {
  UsuarioListado,
  UsuariosCatalogoRepository,
} from "../src/usuarios/usuarios.catalogo.types";

const AHORA = "2026-11-28T12:00:00.000Z";
const TOKEN = "token-valido-de-prueba";
const BEARER = { Authorization: `Bearer ${TOKEN}` };
const VERIFICADO: TokenVerificado = {
  uid: "gerente-1",
  email: "gerente@test.com",
  name: "Gerente",
};

async function verificar(token: string): Promise<TokenVerificado> {
  if (token !== TOKEN) {
    throw new Error("token invalido");
  }
  return VERIFICADO;
}

/** Repositorio de Fase 1 falso: solo sirve para que requireRol consulte el rol. */
function crearUsuariosAuthFalso(
  rol: RolUsuario | undefined,
  activo = true,
): UsuariosRepository {
  const perfil: UsuarioPerfilExistente = {
    uid: VERIFICADO.uid,
    email: VERIFICADO.email,
    rol,
    activo,
  };

  return {
    async obtenerPorUid(uid) {
      return uid === VERIFICADO.uid ? { ...perfil } : null;
    },
    async obtenerPorEmail(email) {
      return email.trim().toLowerCase() === VERIFICADO.email.toLowerCase() ? { ...perfil } : null;
    },
    async guardar() {},
    async vincularUid() {},
  };
}

function middlewares(rol: RolUsuario | undefined) {
  return {
    requiereAuth: crearMiddlewareAuth({ verificarIdToken: verificar }),
    requireRol: crearRequiereRol({ usuarios: crearUsuariosAuthFalso(rol) }),
  };
}

/* ------------------------------------------------------------------ */
/* Clientes                                                            */
/* ------------------------------------------------------------------ */

function clienteBase(id: string, cambios: Partial<Cliente> = {}): Cliente {
  return {
    id,
    nombre: "Fersa",
    direccion: "CDMX",
    contacto: "Juan",
    telefono: null,
    activo: true,
    nombreEmpresa: "Fersa",
    ciudad: "CDMX",
    contactoPrincipal: "Juan",
    unidadesTotales: 12,
    fechaRegistro: AHORA,
    createdAt: AHORA,
    updatedAt: AHORA,
    ...cambios,
  };
}

function crearClientesRepoFalso(inicial: Cliente[] = []) {
  const docs = new Map(inicial.map((cliente) => [cliente.id, { ...cliente }]));
  const escrituras = { crear: 0, actualizar: 0, baja: 0 };
  let contador = 0;

  const repo: ClientesRepository = {
    async crear(datos, ahora) {
      escrituras.crear += 1;
      const id = `c${++contador}`;
      const guardado = normalizarCliente(id, serializarCliente(datos, ahora));
      docs.set(id, guardado);
      return guardado;
    },
    async obtenerPorId(id) {
      const cliente = docs.get(id);
      return cliente ? { ...cliente } : null;
    },
    async listar() {
      return [...docs.values()].map((cliente) => ({ ...cliente }));
    },
    async actualizar(id, cambios, ahora) {
      const actual = docs.get(id);
      if (!actual) {
        return null;
      }
      escrituras.actualizar += 1;
      const parciales = serializarCambiosCliente(cambios, ahora);
      const actualizado = normalizarCliente(id, { ...actual, ...parciales });
      docs.set(id, actualizado);
      return actualizado;
    },
    async desactivar(id, ahora) {
      const actual = docs.get(id);
      if (!actual) {
        return null;
      }
      escrituras.baja += 1;
      const cambios = serializarBajaCliente(ahora);
      const actualizado = normalizarCliente(id, { ...actual, ...cambios });
      docs.set(id, actualizado);
      return actualizado;
    },
  };

  return { repo, docs, escrituras };
}

interface OpcionesClientes {
  clientes?: Cliente[];
  rol?: RolUsuario;
}

function crearAppClientes(opciones: OpcionesClientes = {}) {
  const falso = crearClientesRepoFalso(opciones.clientes);
  const service = crearClientesService({
    repositorio: falso.repo,
    ahora: () => AHORA,
  });
  const controller = crearClientesController({ service });
  const router = crearClientesRouter({
    ...middlewares(opciones.rol ?? "gerente"),
    controller,
  });

  const app: Express = express();
  app.use(express.json());
  app.use("/api/v1/clientes", router);
  app.use(errorHandler);

  return { app, ...falso };
}

const CUERPO_CLIENTE = {
  nombre: "Fersa",
  direccion: "CDMX",
  contacto: "Juan",
  unidadesTotales: 12,
};

describe("API de clientes", () => {
  it("GET sin token responde 401", async () => {
    const { app, escrituras } = crearAppClientes();
    const res = await request(app).get("/api/v1/clientes");

    expect(res.status).toBe(401);
    expect(res.body.error.code).toBe("UNAUTHORIZED");
    expect(escrituras.crear).toBe(0);
  });

  it("GET con operador esta permitido y oculta los dados de baja", async () => {
    const { app } = crearAppClientes({
      rol: "operador",
      clientes: [clienteBase("c1"), clienteBase("c2", { activo: false })],
    });
    const res = await request(app).get("/api/v1/clientes").set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.clientes.map((cliente: Cliente) => cliente.id)).toEqual(["c1"]);
  });

  it("GET a un id inexistente responde 404", async () => {
    const { app } = crearAppClientes();
    const res = await request(app).get("/api/v1/clientes/no-existe").set(BEARER);

    expect(res.status).toBe(404);
    expect(res.body.error).toEqual({ code: "NOT_FOUND", message: "Cliente no encontrado" });
  });

  it("POST de gerente crea con campos nuevos y legacy a la vez", async () => {
    const { app, escrituras } = crearAppClientes();
    const res = await request(app)
      .post("/api/v1/clientes")
      .set(BEARER)
      .send(CUERPO_CLIENTE);

    expect(res.status).toBe(201);
    expect(res.body.cliente).toMatchObject({
      nombre: "Fersa",
      nombreEmpresa: "Fersa",
      direccion: "CDMX",
      ciudad: "CDMX",
      contacto: "Juan",
      contactoPrincipal: "Juan",
      activo: true,
    });
    expect(escrituras.crear).toBe(1);
  });

  it("POST de operador responde 403 y no escribe", async () => {
    const { app, escrituras } = crearAppClientes({ rol: "operador" });
    const res = await request(app)
      .post("/api/v1/clientes")
      .set(BEARER)
      .send(CUERPO_CLIENTE);

    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe("FORBIDDEN");
    expect(escrituras.crear).toBe(0);
  });

  it("POST con nombre vacio responde 400 y no escribe", async () => {
    const { app, escrituras } = crearAppClientes();
    const res = await request(app)
      .post("/api/v1/clientes")
      .set(BEARER)
      .send({ ...CUERPO_CLIENTE, nombre: "   " });

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe("VALIDATION_ERROR");
    expect(escrituras.crear).toBe(0);
  });

  it("PATCH de gerente duplica cada campo actualizado", async () => {
    const { app, docs, escrituras } = crearAppClientes({
      clientes: [clienteBase("c1")],
    });
    const res = await request(app)
      .patch("/api/v1/clientes/c1")
      .set(BEARER)
      .send({ nombre: "Fersa 2", direccion: "Guadalajara", contacto: "Ana" });

    expect(res.status).toBe(200);
    expect(res.body.cliente).toMatchObject({
      nombre: "Fersa 2",
      nombreEmpresa: "Fersa 2",
      direccion: "Guadalajara",
      ciudad: "Guadalajara",
      contacto: "Ana",
      contactoPrincipal: "Ana",
    });
    expect(docs.get("c1")?.nombre).toBe("Fersa 2");
    expect(escrituras.actualizar).toBe(1);
  });

  it("PATCH sin campos responde 400", async () => {
    const { app, escrituras } = crearAppClientes({ clientes: [clienteBase("c1")] });
    const res = await request(app).patch("/api/v1/clientes/c1").set(BEARER).send({});

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe("VALIDATION_ERROR");
    expect(escrituras.actualizar).toBe(0);
  });

  it("DELETE hace baja logica y el cliente deja de listarse", async () => {
    const { app, docs, escrituras } = crearAppClientes({
      clientes: [clienteBase("c1")],
    });
    const baja = await request(app).delete("/api/v1/clientes/c1").set(BEARER);

    expect(baja.status).toBe(200);
    expect(baja.body.cliente.activo).toBe(false);
    expect(docs.get("c1")?.activo).toBe(false); // el documento sigue existiendo
    expect(escrituras.baja).toBe(1);

    const listado = await request(app).get("/api/v1/clientes").set(BEARER);
    expect(listado.body.clientes).toHaveLength(0);
  });

  it("DELETE a un id inexistente responde 404", async () => {
    const { app } = crearAppClientes();
    const res = await request(app).delete("/api/v1/clientes/no-existe").set(BEARER);

    expect(res.status).toBe(404);
    expect(res.body.error.code).toBe("NOT_FOUND");
  });
});

/* ------------------------------------------------------------------ */
/* Usuarios (catalogo)                                                 */
/* ------------------------------------------------------------------ */

function usuarioBase(id: string, cambios: Partial<UsuarioListado> = {}): UsuarioListado {
  return {
    uid: id,
    nombre: "Maria",
    email: `${id}@test.com`,
    rol: "operador",
    activo: true,
    proveedor: "google",
    fechaAlta: AHORA,
    ...cambios,
  };
}

function crearUsuariosCatalogoRepoFalso(inicial: UsuarioListado[] = []) {
  const docs = new Map(inicial.map((usuario) => [usuario.uid, { ...usuario }]));
  const escrituras = { crear: 0, baja: 0 };

  const repo: UsuariosCatalogoRepository = {
    async listar() {
      return [...docs.values()].map((usuario) => ({ ...usuario }));
    },
    async crear(datos, uid, ahora) {
      escrituras.crear += 1;
      const perfil: UsuarioListado = {
        uid,
        nombre: datos.nombre,
        email: datos.email,
        rol: datos.rol,
        activo: true,
        proveedor: datos.uid ? "google" : "legacy",
        fechaAlta: ahora,
      };
      docs.set(uid, perfil);
      return perfil;
    },
    async desactivar(uid) {
      const actual = docs.get(uid);
      if (!actual) {
        return null;
      }
      escrituras.baja += 1;
      const actualizado = { ...actual, activo: false };
      docs.set(uid, actualizado);
      return actualizado;
    },
  };

  return { repo, docs, escrituras };
}

interface OpcionesUsuarios {
  usuarios?: UsuarioListado[];
  rol?: RolUsuario;
  uidGenerado?: string;
}

function crearAppUsuarios(opciones: OpcionesUsuarios = {}) {
  const falso = crearUsuariosCatalogoRepoFalso(opciones.usuarios);
  const service = crearUsuariosCatalogoService({
    repositorio: falso.repo,
    ahora: () => AHORA,
    generarUid: () => opciones.uidGenerado ?? "uid-generado",
  });
  const controller = crearUsuariosCatalogoController({ service });
  const router = crearUsuariosCatalogoRouter({
    ...middlewares(opciones.rol ?? "gerente"),
    controller,
  });

  const app: Express = express();
  app.use(express.json());
  app.use("/api/v1/usuarios", router);
  app.use(errorHandler);

  return { app, ...falso };
}

const CUERPO_USUARIO = {
  nombre: "Maria",
  email: "MARIA@Test.com",
  rol: "operador",
};

describe("API de usuarios (catalogo)", () => {
  it("GET sin token responde 401", async () => {
    const { app } = crearAppUsuarios();
    const res = await request(app).get("/api/v1/usuarios");

    expect(res.status).toBe(401);
    expect(res.body.error.code).toBe("UNAUTHORIZED");
  });

  it("operador recibe 403 en GET, POST y DELETE", async () => {
    const { app, escrituras } = crearAppUsuarios({ rol: "operador" });
    const get = await request(app).get("/api/v1/usuarios").set(BEARER);
    const post = await request(app).post("/api/v1/usuarios").set(BEARER).send(CUERPO_USUARIO);
    const del = await request(app).delete("/api/v1/usuarios/u1").set(BEARER);

    expect(get.status).toBe(403);
    expect(post.status).toBe(403);
    expect(del.status).toBe(403);
    expect(escrituras.crear).toBe(0);
    expect(escrituras.baja).toBe(0);
  });

  it("GET de gerente lista solo usuarios activos", async () => {
    const { app } = crearAppUsuarios({
      usuarios: [usuarioBase("u1"), usuarioBase("u2", { activo: false })],
    });
    const res = await request(app).get("/api/v1/usuarios").set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.usuarios.map((usuario: UsuarioListado) => usuario.uid)).toEqual(["u1"]);
  });

  it("POST sin uid genera uno y guarda proveedor legacy", async () => {
    const { app, docs, escrituras } = crearAppUsuarios();
    const res = await request(app)
      .post("/api/v1/usuarios")
      .set(BEARER)
      .send(CUERPO_USUARIO);

    expect(res.status).toBe(201);
    expect(res.body.usuario).toMatchObject({
      uid: "uid-generado",
      email: "maria@test.com",
      rol: "operador",
      activo: true,
      proveedor: "legacy",
    });
    expect(docs.get("uid-generado")?.proveedor).toBe("legacy");
    expect(escrituras.crear).toBe(1);
  });

  it("POST con uid existente en Auth guarda proveedor google", async () => {
    const { app } = crearAppUsuarios({ uidGenerado: "no-usado" });
    const res = await request(app)
      .post("/api/v1/usuarios")
      .set(BEARER)
      .send({ ...CUERPO_USUARIO, uid: "abc123", email: "bryan@test.com" });

    expect(res.status).toBe(201);
    expect(res.body.usuario.uid).toBe("abc123");
    expect(res.body.usuario.proveedor).toBe("google");
  });

  it("POST con email repetido responde 409 CONFLICT y no escribe", async () => {
    const { app, escrituras } = crearAppUsuarios({
      usuarios: [usuarioBase("u1", { email: "maria@test.com" })],
    });
    const res = await request(app)
      .post("/api/v1/usuarios")
      .set(BEARER)
      .send(CUERPO_USUARIO);

    expect(res.status).toBe(409);
    expect(res.body.error.code).toBe("CONFLICT");
    expect(escrituras.crear).toBe(0);
  });

  it("POST con email invalido responde 400", async () => {
    const { app, escrituras } = crearAppUsuarios();
    const res = await request(app)
      .post("/api/v1/usuarios")
      .set(BEARER)
      .send({ ...CUERPO_USUARIO, email: "no-es-email" });

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe("VALIDATION_ERROR");
    expect(escrituras.crear).toBe(0);
  });

  it("DELETE hace baja logica y el usuario deja de listarse", async () => {
    const { app, docs, escrituras } = crearAppUsuarios({
      usuarios: [usuarioBase("u1")],
    });
    const baja = await request(app).delete("/api/v1/usuarios/u1").set(BEARER);

    expect(baja.status).toBe(200);
    expect(baja.body.usuario.activo).toBe(false);
    expect(docs.get("u1")?.activo).toBe(false);
    expect(escrituras.baja).toBe(1);

    const listado = await request(app).get("/api/v1/usuarios").set(BEARER);
    expect(listado.body.usuarios).toHaveLength(0);
  });

  it("DELETE a un uid inexistente responde 404", async () => {
    const { app } = crearAppUsuarios();
    const res = await request(app).delete("/api/v1/usuarios/no-existe").set(BEARER);

    expect(res.status).toBe(404);
    expect(res.body.error.code).toBe("NOT_FOUND");
  });
});

/* ------------------------------------------------------------------ */
/* Metricas                                                            */
/* ------------------------------------------------------------------ */

function minutaBase(id: string, cambios: Partial<Minuta> = {}): Minuta {
  return {
    id,
    cliente: "Fersa",
    vendedor: "Bryan",
    clienteId: null,
    clienteNombre: "Fersa",
    vendedorId: null,
    vendedorNombre: "Bryan",
    fecha: "25/11/2026",
    fechaISO: "2026-11-25",
    hora: "10:00:00",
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

function crearMinutasRepoFalso(minutas: Minuta[] = []): MinutasRepository {
  return {
    async crear() {
      throw new Error("no se usa en metricas");
    },
    async obtenerPorId() {
      return null;
    },
    async listar() {
      return [...minutas];
    },
    async actualizarEstatus() {
      return null;
    },
    async guardarFotoUrl() {
      return null;
    },
    async guardarResumenIA() {
      return null;
    },
  };
}

function crearAppMetricas(opciones: { minutas?: Minuta[]; rol?: RolUsuario } = {}) {
  const service = crearMetricasService({
    minutas: crearMinutasRepoFalso(opciones.minutas),
  });
  const controller = crearMetricasController({ service });
  const router = crearMetricasRouter({
    ...middlewares(opciones.rol ?? "gerente"),
    controller,
  });

  const app: Express = express();
  app.use(express.json());
  app.use("/api/v1/metricas", router);
  app.use(errorHandler);

  return { app };
}

const MINUTAS_METRICAS = [
  minutaBase("m1"),
  minutaBase("m2", { estatus: "Autorizado" }),
  minutaBase("m3", {
    cliente: "ViejoCliente",
    clienteNombre: null,
    fechaISO: "2026-11-26",
    fecha: "26/11/2026",
    estatus: "Rechazado",
  }),
  minutaBase("m4", {
    cliente: "Acme",
    clienteNombre: "Acme",
    fechaISO: "2026-11-24",
    fecha: "24/11/2026",
    estatus: "Autorizado",
  }),
];

describe("GET /api/v1/metricas/resumen", () => {
  it("sin token responde 401", async () => {
    const { app } = crearAppMetricas();
    const res = await request(app).get("/api/v1/metricas/resumen");

    expect(res.status).toBe(401);
    expect(res.body.error.code).toBe("UNAUTHORIZED");
  });

  it("operador recibe 403 (verificacion explicita del plan)", async () => {
    const { app } = crearAppMetricas({ rol: "operador" });
    const res = await request(app).get("/api/v1/metricas/resumen").set(BEARER);

    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe("FORBIDDEN");
    expect(res.body.error.message).toBe("Rol insuficiente");
  });

  it("gerente recibe totales exactos y ordenados", async () => {
    const { app } = crearAppMetricas({ minutas: MINUTAS_METRICAS });
    const res = await request(app).get("/api/v1/metricas/resumen").set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.total).toBe(4);
    expect(res.body.porEstatus).toEqual([
      { estatus: "Pendiente", total: 1 },
      { estatus: "Autorizado", total: 2 },
      { estatus: "Rechazado", total: 1 },
    ]);
    expect(res.body.porCliente).toEqual([
      { cliente: "Fersa", total: 2 },
      { cliente: "Acme", total: 1 },
      { cliente: "ViejoCliente", total: 1 },
    ]);
    expect(res.body.porDia).toEqual([
      { fecha: "2026-11-24", total: 1 },
      { fecha: "2026-11-25", total: 2 },
      { fecha: "2026-11-26", total: 1 },
    ]);
  });

  it("sin minutas devuelve los tres estatus en cero", async () => {
    const { app } = crearAppMetricas();
    const res = await request(app).get("/api/v1/metricas/resumen").set(BEARER);

    expect(res.status).toBe(200);
    expect(res.body.total).toBe(0);
    expect(res.body.porEstatus).toEqual([
      { estatus: "Pendiente", total: 0 },
      { estatus: "Autorizado", total: 0 },
      { estatus: "Rechazado", total: 0 },
    ]);
    expect(res.body.porCliente).toEqual([]);
    expect(res.body.porDia).toEqual([]);
  });
});

describe("funciones puras de compatibilidad y metricas", () => {
  it("normalizarCliente lee campos legacy y activo ausente", () => {
    const cliente = normalizarCliente("legacy", {
      nombreEmpresa: "Fersa",
      ciudad: "CDMX",
      contactoPrincipal: "Juan",
    });

    expect(cliente).toMatchObject({
      id: "legacy",
      nombre: "Fersa",
      direccion: "CDMX",
      contacto: "Juan",
      nombreEmpresa: "Fersa",
      ciudad: "CDMX",
      contactoPrincipal: "Juan",
      activo: true,
    });
  });

  it("serializarCliente escribe los seis campos duplicados", () => {
    const documento = serializarCliente(
      { nombre: "Fersa", direccion: "CDMX", contacto: "Juan" },
      AHORA,
    );

    expect(documento).toMatchObject({
      nombre: "Fersa",
      nombreEmpresa: "Fersa",
      direccion: "CDMX",
      ciudad: "CDMX",
      contacto: "Juan",
      contactoPrincipal: "Juan",
    });
  });

  it("filtrarActivos funciona para clientes y usuarios sin Firebase", () => {
    expect(
      filtrarClientesActivos([clienteBase("c1"), clienteBase("c2", { activo: false })]).map(
        (cliente) => cliente.id,
      ),
    ).toEqual(["c1"]);
    expect(
      filtrarUsuariosActivos([usuarioBase("u1"), usuarioBase("u2", { activo: false })]).map(
        (usuario) => usuario.uid,
      ),
    ).toEqual(["u1"]);
  });

  it("calcularMetricas usa cliente legado y fecha dd/mm/yyyy", () => {
    const resumen = calcularMetricas([
      minutaBase("legacy", {
        clienteNombre: null,
        cliente: "ViejoCliente",
        fechaISO: null,
        fecha: "25/11/2026",
      }),
      minutaBase("sin-datos", {
        clienteNombre: null,
        cliente: null,
        fechaISO: null,
        fecha: "no-es-fecha",
      }),
    ]);

    expect(resumen.total).toBe(2);
    expect(resumen.porCliente).toEqual([
      { cliente: "Sin cliente", total: 1 },
      { cliente: "ViejoCliente", total: 1 },
    ]);
    expect(resumen.porDia).toEqual([
      { fecha: "2026-11-25", total: 1 },
      { fecha: "sin-fecha", total: 1 },
    ]);
  });
});


