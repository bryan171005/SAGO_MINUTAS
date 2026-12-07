import type { DocumentSnapshot } from "firebase-admin/firestore";
import { getDb } from "../config/firebase";
import type { RolUsuario } from "./usuario.types";
import type {
  DatosNuevoUsuario,
  UsuarioListado,
  UsuariosCatalogoRepository,
} from "./usuarios.catalogo.types";

export const COLECCION_USUARIOS_CATALOGO = "usuarios";

function texto(valor: unknown): string | undefined {
  return typeof valor === "string" && valor.trim().length > 0 ? valor.trim() : undefined;
}

/** Normaliza documentos reales (pueden tener campos ausentes o de otro tipo). */
function desdeSnapshot(documento: DocumentSnapshot): UsuarioListado {
  const datos = documento.data() ?? {};
  const rol: RolUsuario = datos.rol === "gerente" ? "gerente" : "operador";

  return {
    uid: documento.id,
    nombre: texto(datos.nombre) ?? "",
    email: (texto(datos.email) ?? "").toLowerCase(),
    rol,
    activo: typeof datos.activo === "boolean" ? datos.activo : true,
    proveedor: datos.proveedor === "google" ? "google" : "legacy",
    fechaAlta: texto(datos.fechaAlta) ?? "",
  };
}

export function crearUsuariosCatalogoRepository(): UsuariosCatalogoRepository {
  return {
    async listar() {
      // Sin filtro: el servicio decide qué es "activo" (logica pura y testeable).
      const respuesta = await getDb().collection(COLECCION_USUARIOS_CATALOGO).get();
      return respuesta.docs.map(desdeSnapshot);
    },

    async crear(datos, uid, ahora) {
      const documento = {
        uid,
        nombre: datos.nombre,
        email: datos.email,
        rol: datos.rol,
        activo: true,
        proveedor: datos.uid ? ("google" as const) : ("legacy" as const),
        fechaAlta: ahora,
      };

      await getDb()
        .collection(COLECCION_USUARIOS_CATALOGO)
        .doc(uid)
        .set(documento, { merge: true });

      return {
        ...documento,
      };
    },

    async desactivar(uid, ahora) {
      const db = getDb();
      const referencia = db.collection(COLECCION_USUARIOS_CATALOGO).doc(uid);

      return db.runTransaction(async (transaccion) => {
        const documento = await transaccion.get(referencia);
        if (!documento.exists) {
          return null;
        }

        // Baja logica: nunca delete() y nunca deshabilitamos Firebase Auth.
        transaccion.set(
          referencia,
          { activo: false, ultimoAcceso: ahora },
          { merge: true },
        );

        const actual = desdeSnapshot(documento);
        return { ...actual, activo: false };
      });
    },
  };
}

export const usuariosCatalogoRepository: UsuariosCatalogoRepository =
  crearUsuariosCatalogoRepository();