import type { Cliente, DatosActualizarCliente, DatosNuevoCliente } from "./cliente.types";

type Datos = Record<string, unknown>;

function texto(valor: unknown): string | undefined {
  if (typeof valor !== "string") {
    return undefined;
  }
  const limpio = valor.trim();
  return limpio.length > 0 ? limpio : undefined;
}

function numero(valor: unknown): number | null {
  return typeof valor === "number" && Number.isFinite(valor) ? valor : null;
}

/** Lee primero el campo objetivo; si no existe, cae al campo legacy. */
export function normalizarCliente(id: string, datos: Datos): Cliente {
  const nombre = texto(datos.nombre) ?? texto(datos.nombreEmpresa) ?? "";
  const direccion = texto(datos.direccion) ?? texto(datos.ciudad) ?? "";
  const contacto = texto(datos.contacto) ?? texto(datos.contactoPrincipal) ?? "";

  return {
    id,
    nombre,
    direccion,
    contacto,
    telefono: texto(datos.telefono) ?? null,
    activo: typeof datos.activo === "boolean" ? datos.activo : true,
    nombreEmpresa: texto(datos.nombreEmpresa) ?? nombre,
    ciudad: texto(datos.ciudad) ?? direccion,
    contactoPrincipal: texto(datos.contactoPrincipal) ?? contacto,
    unidadesTotales: numero(datos.unidadesTotales),
    fechaRegistro: texto(datos.fechaRegistro) ?? texto(datos.createdAt) ?? "",
    createdAt: texto(datos.createdAt) ?? "",
    updatedAt: texto(datos.updatedAt) ?? texto(datos.createdAt) ?? "",
  };
}

/** ALTA: escribe objetivo + legacy en el mismo documento. */
export function serializarCliente(datos: DatosNuevoCliente, ahora: string): Datos {
  const nombre = datos.nombre.trim();
  const direccion = datos.direccion.trim();
  const contacto = datos.contacto.trim();

  return {
    // Campos objetivo (Fase 2).
    nombre,
    direccion,
    contacto,
    telefono: datos.telefono?.trim() || null,
    activo: true,
    unidadesTotales: datos.unidadesTotales ?? null,
    fechaRegistro: ahora,
    createdAt: ahora,
    updatedAt: ahora,
    // Campos legacy (Android/web los leen directo de Firestore).
    nombreEmpresa: nombre,
    ciudad: direccion,
    contactoPrincipal: contacto,
  };
}

/** PATCH: solo escribe lo que llegó, pero siempre duplica cada campo. */
export function serializarCambiosCliente(
  cambios: DatosActualizarCliente,
  ahora: string,
): Datos {
  const documento: Datos = { updatedAt: ahora };

  if (cambios.nombre !== undefined) {
    const nombre = cambios.nombre.trim();
    documento.nombre = nombre;
    documento.nombreEmpresa = nombre;
  }
  if (cambios.direccion !== undefined) {
    const direccion = cambios.direccion.trim();
    documento.direccion = direccion;
    documento.ciudad = direccion;
  }
  if (cambios.contacto !== undefined) {
    const contacto = cambios.contacto.trim();
    documento.contacto = contacto;
    documento.contactoPrincipal = contacto;
  }
  if (cambios.telefono !== undefined) {
    documento.telefono = cambios.telefono?.trim() || null;
  }
  if (cambios.unidadesTotales !== undefined) {
    documento.unidadesTotales = cambios.unidadesTotales;
  }

  return documento;
}

/** BAJA lógica: nunca delete(), solo activo: false. */
export function serializarBajaCliente(ahora: string): Datos {
  return { activo: false, updatedAt: ahora };
}