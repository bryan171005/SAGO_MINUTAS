import type { DocumentSnapshot } from "firebase-admin/firestore";
import { getDb } from "../config/firebase";
import {
  normalizarCliente,
  serializarBajaCliente,
  serializarCambiosCliente,
  serializarCliente,
} from "./clientes.adapter";
import type { Cliente, ClientesRepository } from "./cliente.types";

export const COLECCION_CLIENTES = "clientes";

function desdeSnapshot(documento: DocumentSnapshot): Cliente {
  return normalizarCliente(documento.id, documento.data() ?? {});
}

export function crearClientesRepository(): ClientesRepository {
  return {
    async crear(datos, ahora) {
      const referencia = getDb().collection(COLECCION_CLIENTES).doc();
      const documento = serializarCliente(datos, ahora);
      await referencia.set(documento);
      return normalizarCliente(referencia.id, documento);
    },

    async obtenerPorId(id) {
      const documento = await getDb().collection(COLECCION_CLIENTES).doc(id).get();
      return documento.exists ? desdeSnapshot(documento) : null;
    },

    async listar() {
      // Devuelve todos; el servicio filtra los inactivos (logica pura y testeable).
      const respuesta = await getDb().collection(COLECCION_CLIENTES).get();
      return respuesta.docs.map(desdeSnapshot);
    },

    async actualizar(id, cambios, ahora) {
      const db = getDb();
      const referencia = db.collection(COLECCION_CLIENTES).doc(id);

      return db.runTransaction(async (transaccion) => {
        const documento = await transaccion.get(referencia);
        if (!documento.exists) {
          return null;
        }
        const parciales = serializarCambiosCliente(cambios, ahora);
        transaccion.update(referencia, parciales);
        return normalizarCliente(documento.id, {
          ...(documento.data() ?? {}),
          ...parciales,
        });
      });
    },

    async desactivar(id, ahora) {
      const db = getDb();
      const referencia = db.collection(COLECCION_CLIENTES).doc(id);

      return db.runTransaction(async (transaccion) => {
        const documento = await transaccion.get(referencia);
        if (!documento.exists) {
          return null;
        }
        const cambios = serializarBajaCliente(ahora);
        transaccion.update(referencia, cambios);
        return normalizarCliente(documento.id, {
          ...(documento.data() ?? {}),
          ...cambios,
        });
      });
    },
  };
}

export const clientesRepository: ClientesRepository = crearClientesRepository();