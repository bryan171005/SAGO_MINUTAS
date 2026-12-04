package com.sago.minutas.minutas.data.sync

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.network.map
import com.sago.minutas.core.network.safeApiCall
import com.sago.minutas.minutas.data.remote.MinutaApi
import com.sago.minutas.minutas.data.remote.dto.NuevaMinutaDto
import com.sago.minutas.minutas.data.remote.dto.toDomain
import com.sago.minutas.minutas.domain.Minuta
import okhttp3.MultipartBody
import javax.inject.Inject

/** Operaciones remotas de sincronizacion; separadas de Retrofit para poder probarlas. */
interface MinutaRemotaSync {
    suspend fun crear(dto: NuevaMinutaDto): ApiResult<Minuta>

    suspend fun subirFoto(id: String, foto: MultipartBody.Part): ApiResult<Minuta>
}

class MinutaApiRemotaSync @Inject constructor(
    private val minutaApi: MinutaApi,
) : MinutaRemotaSync {

    override suspend fun crear(dto: NuevaMinutaDto): ApiResult<Minuta> =
        safeApiCall { minutaApi.crear(body = dto) }.map { it.minuta.toDomain() }

    override suspend fun subirFoto(id: String, foto: MultipartBody.Part): ApiResult<Minuta> =
        safeApiCall { minutaApi.subirFoto(id = id, foto = foto) }.map { it.minuta.toDomain() }
}
