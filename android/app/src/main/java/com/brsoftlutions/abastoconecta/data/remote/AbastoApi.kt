package com.brsoftlutions.abastoconecta.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.*

data class EstadoApi(
    val estado: String,
    val nombre: String
)

data class CategoriaDto(
    val id: Int,
    val nombre: String
)

data class ProductoDto(
    val id: Int,
    @SerializedName("categoria_id")
    val categoriaId: Int,
    val nombre: String,
    val marca: String,
    @SerializedName("imagen_url")
    val imagenUrl: String,
    val presentacion: String,
    val precio: String,
    val stock: Int
)

data class AccesoRequest(
    val correo: String,
    val contrasena: String
)

data class AccesoResponse(
    @SerializedName("access_token")
    val accessToken: String,
    @SerializedName("token_type")
    val tokenType: String,
    @SerializedName("cliente_id")
    val clienteId: Int
)

data class ArticuloRequest(
    @SerializedName("producto_id")
    val productoId: Int,
    val cantidad: Int
)

data class PedidoRequest(
    val articulos: List<ArticuloRequest>
)

data class ArticuloPedidoDto(
    @SerializedName("producto_id")
    val productoId: Int,
    val cantidad: Int,
    @SerializedName("precio_unitario")
    val precioUnitario: String
)

data class PedidoDto(
    val id: Int,
    @SerializedName("cliente_id")
    val clienteId: Int,
    val estado: String,
    val total: String,
    val fecha: String?,
    val articulos: List<ArticuloPedidoDto>
)

interface AbastoApi {

    @GET("health")
    suspend fun estado(): EstadoApi

    @POST("api/v1/auth/login")
    suspend fun iniciarSesion(
        @Body datos: AccesoRequest
    ): AccesoResponse

    @GET("api/v1/categorias")
    suspend fun categorias(): List<CategoriaDto>

    @GET("api/v1/productos")
    suspend fun productos(
        @Query("categoria_id") categoriaId: Int? = null,
        @Query("limite") limite: Int = 50,
        @Query("offset") offset: Int = 0
    ): List<ProductoDto>

    @GET("api/v1/productos/{id}")
    suspend fun producto(
        @Path("id") id: Int
    ): ProductoDto

    @POST("api/v1/pedidos")
    suspend fun crearPedido(
        @Header("Authorization") autorizacion: String,
        @Header("Idempotency-Key") clave: String,
        @Body pedido: PedidoRequest
    ): PedidoDto

    @GET("api/v1/pedidos")
    suspend fun pedidos(
        @Header("Authorization") autorizacion: String
    ): List<PedidoDto>

    @GET("api/v1/pedidos/{id}")
    suspend fun pedido(
        @Header("Authorization") autorizacion: String,
        @Path("id") id: Int
    ): PedidoDto

    @PATCH("api/v1/pedidos/{id}")
    suspend fun modificarPedido(
        @Header("Authorization") autorizacion: String,
        @Path("id") id: Int,
        @Body cambios: PedidoRequest
    ): PedidoDto

    @DELETE("api/v1/pedidos/{id}")
    suspend fun cancelarPedido(
        @Header("Authorization") autorizacion: String,
        @Path("id") id: Int
    ): PedidoDto
}
