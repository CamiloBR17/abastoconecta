package com.brsoftlutions.abastoconecta.data.repository

import com.brsoftlutions.abastoconecta.data.remote.*

class AbastoRepository(private val api: AbastoApi = ApiClient.api) {
    private var token: String? = null
    private fun auth(): String = "Bearer ${checkNotNull(token) { "Sesión no disponible" }}"

    suspend fun login(correo: String, contrasena: String): AccesoResponse =
        api.iniciarSesion(AccesoRequest(correo, contrasena)).also { token = it.accessToken }

    fun logout() { token = null }
    suspend fun categorias() = api.categorias()
    suspend fun productos(): List<ProductoDto> {
        val resultado = mutableListOf<ProductoDto>()
        var offset = 0
        do {
            val pagina = api.productos(limite = 100, offset = offset)
            resultado.addAll(pagina)
            offset += pagina.size
        } while (pagina.size == 100)
        return resultado.distinctBy { it.id }
    }
    suspend fun producto(id: Int) = api.producto(id)
    suspend fun pedidos() = api.pedidos(auth())
    suspend fun pedido(id: Int) = api.pedido(auth(), id)
    suspend fun crear(lineas: Map<Int, Int>, clave: String) =
        api.crearPedido(auth(), clave, cuerpo(lineas))
    suspend fun modificar(id: Int, lineas: Map<Int, Int>) =
        api.modificarPedido(auth(), id, cuerpo(lineas))
    suspend fun cancelar(id: Int) = api.cancelarPedido(auth(), id)
    private fun cuerpo(lineas: Map<Int, Int>) = PedidoRequest(
        lineas.toSortedMap().map { (id, cantidad) -> ArticuloRequest(id, cantidad) }
    )
}
