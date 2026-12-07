package com.sago.minutas.minutas.data.remote

import com.sago.minutas.minutas.data.remote.dto.CambioEstatusDto
import com.sago.minutas.minutas.data.remote.dto.ListaMinutasDto
import com.sago.minutas.minutas.data.remote.dto.MinutaEnvelope
import com.sago.minutas.minutas.data.remote.dto.NuevaMinutaDto
import com.sago.minutas.minutas.data.remote.dto.ResumenRequestDto
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface MinutaApi {

    @GET("minutas")
    suspend fun listar(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("estatus") estatus: String? = null,
        @Query("cliente") cliente: String? = null,
        @Query("vendedor") vendedor: String? = null,
        // Deben coincidir con backend/src/minutas/minutas.schemas.ts (orderBy/order).
        @Query("orderBy") ordenarPor: String? = null,
        @Query("order") orden: String? = null,
    ): Response<ListaMinutasDto>

    @GET("minutas/{id}")
    suspend fun obtener(@Path("id") id: String): Response<MinutaEnvelope>

    @POST("minutas")
    suspend fun crear(@Body body: NuevaMinutaDto): Response<MinutaEnvelope>

    @PATCH("minutas/{id}/estatus")
    suspend fun cambiarEstatus(
        @Path("id") id: String,
        @Body body: CambioEstatusDto,
    ): Response<MinutaEnvelope>

    @Multipart
    @POST("minutas/{id}/foto")
    suspend fun subirFoto(
        @Path("id") id: String,
        @Part foto: MultipartBody.Part,
    ): Response<MinutaEnvelope>

    @POST("minutas/{id}/resumen")
    suspend fun generarResumen(
        @Path("id") id: String,
        @Body body: ResumenRequestDto,
    ): Response<MinutaEnvelope>
}
