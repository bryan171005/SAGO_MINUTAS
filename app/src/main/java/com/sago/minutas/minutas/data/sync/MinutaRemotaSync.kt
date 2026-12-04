package com.sago.minutas.minutas.data.sync

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.network.map
import com.sago.minutas.core.network.safeApiCall
import com.sago.minutas.minutas.data.remote.MinutaApi
import com.sago.minutas.minutas.data.remote.dto.NuevaMinutaDto
import com.sago.minutas.minutas.data.remote.dto.toDomain
import com.sago.minutas.minutas.domain.Minuta
import javax.inject.Inject

/** Creacion en el servidor de una minuta local; separado de Retrofit para poder probarlo. */
interface MinutaRemotaSync {
    suspend fun crear(dto: NuevaMinutaDto): ApiResult<Minuta>
}

class MinutaApiRemotaSync @Inject constructor(
    private val minutaApi: MinutaApi,
) : MinutaRemotaSync {

    override suspend fun crear(dto: NuevaMinutaDto): ApiResult<Minuta> =
        safeApiCall { minutaApi.crear(body = dto) }.map { it.minuta.toDomain() }
}
