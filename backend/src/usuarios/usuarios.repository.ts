import type { DocumentData } from "firebase-admin/firestore";
import { getDb } from "../config/firebase";
import type { UsuarioPerfil, UsuarioPerfilExistente } from "./usuario.types";

export const COLECCION_USUARIOS = "usuarios";

export interface UsuariosRepository {
  obtenerPorUid(uid: string): Promise<UsuarioPerfilExistente | null>;

  /** Busca un perfil pre-registrado por un gerente con ese email (aun sin uid de Google). */
  obtenerPorEmail(email: string): Promise<UsuarioPerfilExistente | null>;

  guardar(uid: string, perfil: UsuarioPerfil): Promise<void>;

  /**
   * Vincula un perfil pre-registrado por email al uid real de Google. Se escribe el perfil
   * completo bajo el uid real y se borra el documento provisional para no dejar duplicados.
   */
  vincularUid(uid: string, uidProvisional: string, perfil: UsuarioPerfil): Promise<void>;
}

function normalizarPerfil(uid: string, datos: DocumentData): UsuarioPerfilExistente {
  return {
    uid,
    nombre: typeof datos.nombre === "string" ? datos.nombre : undefined,
    email: typeof datos.email === "string" ? datos.email : undefined,
    rol: datos.rol === "operador" || datos.rol === "gerente" ? datos.rol : undefined,
    activo: typeof datos.activo === "boolean" ? datos.activo : undefined,
    proveedor: datos.proveedor === "google" ? "google" : undefined,
    fechaAlta: typeof datos.fechaAlta === "string" ? datos.fechaAlta : undefined,
    ultimoAcceso: typeof datos.ultimoAcceso === "string" ? datos.ultimoAcceso : undefined,
  };
}

export function crearUsuariosRepository(): UsuariosRepository {
  return {
    async obtenerPorUid(uid: string): Promise<UsuarioPerfilExistente | null> {
      const snapshot = await getDb().collection(COLECCION_USUARIOS).doc(uid).get();

      if (!snapshot.exists) {
        return null;
      }

      return normalizarPerfil(uid, snapshot.data() ?? {});
    },

    async obtenerPorEmail(email: string): Promise<UsuarioPerfilExistente | null> {
      const limpio = email.trim();
      if (limpio.length === 0) {
        return null;
      }

      // Los perfiles creados por la API guardan el email en minusculas, pero los documentos
      // heredados pueden traerlo con mayusculas: se prueban ambas formas.
      const candidatos = [...new Set([limpio.toLowerCase(), limpio])];
      const coleccion = getDb().collection(COLECCION_USUARIOS);

      for (const candidato of candidatos) {
        const respuesta = await coleccion.where("email", "==", candidato).limit(1).get();
        const documento = respuesta.docs[0];
        if (documento) {
          return normalizarPerfil(documento.id, documento.data() ?? {});
        }
      }

      return null;
    },

    async guardar(uid: string, perfil: UsuarioPerfil): Promise<void> {
      await getDb()
        .collection(COLECCION_USUARIOS)
        .doc(uid)
        .set(perfil, { merge: true });
    },

    async vincularUid(uid: string, uidProvisional: string, perfil: UsuarioPerfil): Promise<void> {
      const db = getDb();
      const coleccion = db.collection(COLECCION_USUARIOS);

      await db.runTransaction(async (transaccion) => {
        transaccion.set(coleccion.doc(uid), perfil);
        if (uidProvisional !== uid) {
          transaccion.delete(coleccion.doc(uidProvisional));
        }
      });
    },
  };
}