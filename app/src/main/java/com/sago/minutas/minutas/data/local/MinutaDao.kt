package com.sago.minutas.minutas.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MinutaDao {

    /** Historial del operador: minutas cuyo vendedor coincide con su nombre. */
    @Query("SELECT * FROM minutas WHERE vendedorNombre = :vendedor ORDER BY createdAt DESC")
    fun observarPorVendedor(vendedor: String): Flow<List<MinutaEntity>>

    /** Bandeja del gerente: minutas en un estatus concreto (normalmente `Pendiente`). */
    @Query("SELECT * FROM minutas WHERE estatus = :estatus ORDER BY createdAt DESC")
    fun observarPendientes(estatus: String): Flow<List<MinutaEntity>>

    /** Lista offline-first con filtros opcionales (vendedor y/o estatus). */
    @Query(
        "SELECT * FROM minutas " +
            "WHERE (:vendedor IS NULL OR vendedorNombre = :vendedor) " +
            "AND (:estatus IS NULL OR estatus = :estatus) " +
            "ORDER BY createdAt DESC",
    )
    fun observar(vendedor: String?, estatus: String?): Flow<List<MinutaEntity>>

    @Query("SELECT * FROM minutas WHERE id = :id")
    fun observarPorId(id: String): Flow<MinutaEntity?>

    @Query("SELECT * FROM minutas WHERE id = :id")
    suspend fun obtenerPorId(id: String): MinutaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(minuta: MinutaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(minutas: List<MinutaEntity>)

    @Query("SELECT * FROM minutas WHERE pendienteSync = 1 ORDER BY createdAt ASC")
    suspend fun pendientesDeSync(): List<MinutaEntity>

    /** Ids de las filas que aun no confirma el servidor; el refresco no debe pisarlas. */
    @Query("SELECT id FROM minutas WHERE pendienteSync = 1")
    suspend fun idsPendientesDeSync(): List<String>

    /** Pendientes que el sincronizador debe subir (excluye las que ya fallaron sin reintento). */
    @Query("SELECT * FROM minutas WHERE pendienteSync = 1 AND errorSync IS NULL ORDER BY createdAt ASC")
    suspend fun pendientesParaSincronizar(): List<MinutaEntity>

    /** Rechazo no recuperable del servidor (4xx distinto de 401): la fila queda visible con el motivo. */
    @Query("UPDATE minutas SET errorSync = :error, intentosSync = intentosSync + 1 WHERE id = :id")
    suspend fun marcarError(id: String, error: String)

    /** Reintento manual: las filas con error vuelven a la cola del sincronizador. */
    @Query("UPDATE minutas SET errorSync = NULL WHERE errorSync IS NOT NULL")
    suspend fun limpiarErrores()

    /**
     * Marca la fila como ya confirmada por el servidor y copia los datos que
     * devolvio la API. Conserva la foto local y su flag.
     */
    @Query(
        "UPDATE minutas SET pendienteSync = 0, estatus = :estatus, fotoUrl = :fotoUrl, " +
            "createdAt = :createdAt, updatedAt = :updatedAt, intentosSync = :intentosSync, " +
            "errorSync = NULL WHERE id = :id",
    )
    suspend fun marcarSincronizada(
        id: String,
        estatus: String,
        fotoUrl: String?,
        createdAt: String?,
        updatedAt: String?,
        intentosSync: Int,
    )

    @Query("UPDATE minutas SET fotoUrl = :url, fotoPendiente = 0 WHERE id = :id")
    suspend fun marcarFotoSubida(id: String, url: String)

    /** Deja constancia de la foto local: se pinta de inmediato y el worker la subira. */
    @Query("UPDATE minutas SET fotoLocal = :ruta, fotoPendiente = 1, errorSync = NULL WHERE id = :id")
    suspend fun registrarFotoLocal(id: String, ruta: String)

    /** Guarda el resumen IA que devolvio la API (WP23). */
    @Query("UPDATE minutas SET resumenIA = :resumen, resumenIAAt = :resumenAt WHERE id = :id")
    suspend fun guardarResumen(id: String, resumen: String?, resumenAt: String?)

    /** Filas ya sincronizadas cuya foto aun no esta en el servidor (WP18). */
    @Query(
        "SELECT * FROM minutas WHERE pendienteSync = 0 AND fotoPendiente = 1 " +
            "AND fotoLocal IS NOT NULL AND errorSync IS NULL ORDER BY createdAt ASC",
    )
    suspend fun fotosPendientes(): List<MinutaEntity>

    /** Reintento manual de la foto: limpia el error y vuelve a encolarla. */
    @Query("UPDATE minutas SET errorSync = NULL, fotoPendiente = 1 WHERE id = :id")
    suspend fun reintentarFoto(id: String)

    @Query("UPDATE minutas SET intentosSync = intentosSync + 1 WHERE id = :id")
    suspend fun incrementarIntentos(id: String)

    @Query("DELETE FROM minutas WHERE id = :id")
    suspend fun eliminar(id: String)

    @Query("SELECT COUNT(*) FROM minutas")
    suspend fun contar(): Int
}
