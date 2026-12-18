package com.brsoftlutions.abastoconecta.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.brsoftlutions.abastoconecta.data.remote.*
import com.brsoftlutions.abastoconecta.data.repository.AbastoRepository
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import com.google.gson.JsonParser
import java.io.IOException

enum class CargaHistorial { INICIAL, ACTUALIZANDO, LISTO, ERROR }

data class AbastoState(
    val correo: String? = null,
    val categorias: List<CategoriaDto> = emptyList(),
    val productos: List<ProductoDto> = emptyList(),
    val detalleProducto: ProductoDto? = null,
    val carrito: Map<Int, Int> = emptyMap(),
    val favoritos: Set<Int> = emptySet(),
    val pedidos: List<PedidoDto> = emptyList(),
    val detallePedido: PedidoDto? = null,
    val edicion: Map<Int, Int>? = null,
    val busy: Boolean = false,
    val pendiente: Boolean = false,
    val mensaje: String? = null,
    val error: Boolean = false,
    val cargaHistorial: CargaHistorial = CargaHistorial.INICIAL,
    val avisoHistorial: String? = null
)

class AbastoViewModel : ViewModel() {
    private val repo = AbastoRepository()
    private val _state = MutableStateFlow(AbastoState())
    val state = _state.asStateFlow()
    private var clavePendiente: String? = null

    private fun informar(texto: String, error: Boolean = false) {
        _state.update { it.copy(mensaje = texto, error = error) }
    }
    fun limpiarMensaje() { _state.update { it.copy(mensaje = null) } }
    private fun ejecutar(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, mensaje = null) }
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (e is HttpException && e.code() == 401 && _state.value.correo != null) {
                    val pendiente = _state.value.pendiente
                    repo.logout()
                    clavePendiente = null
                    _state.value = AbastoState(mensaje = if (pendiente)
                        "Sesión vencida. Revisa tus pedidos antes de volver a confirmar." else
                        "Tu sesión terminó. Inicia sesión nuevamente.", error = true)
                } else informar(describir(e), true)
            } finally { _state.update { it.copy(busy = false) } }
        }
    }
    private fun describir(e: Exception): String {
        if (e is IOException) return "No se pudo comunicar con el servidor. Revisa tu conexión e inténtalo de nuevo."
        if (e is HttpException) {
            val detalle = runCatching {
                val json = JsonParser.parseString(e.response()?.errorBody()?.string().orEmpty()).asJsonObject
                json.get("detail")?.takeIf { it.isJsonPrimitive }?.asString
            }.getOrNull()
            return when (e.code()) {
                401 -> "Correo o contraseña incorrectos."
                403 -> "No tienes permisos para esta operación."
                404, 409 -> detalle ?: "La operación no está disponible (${e.code()})."
                422 -> "Revisa los datos y las cantidades ingresadas."
                in 500..599 -> "El servidor no pudo completar la solicitud. Intenta nuevamente."
                else -> "No se pudo completar la operación (HTTP ${e.code()})."
            }
        }
        return "No se pudo procesar la respuesta. Intenta nuevamente."
    }
    fun login(correo: String, contrasena: String) {
        if (correo.isBlank() || contrasena.isBlank()) {
            informar("Completa tu correo y contraseña.", true); return
        }
        ejecutar {
            repo.login(correo.trim(), contrasena)
            _state.update { it.copy(correo = correo.trim()) }
            cargarCatalogo()
        }
    }
    fun logout() {
        if (_state.value.busy || _state.value.pendiente) return
        repo.logout(); clavePendiente = null; _state.value = AbastoState()
    }
    private suspend fun cargarCatalogo() {
        val categorias = repo.categorias()
        val productos = repo.productos()
        _state.update { it.copy(categorias = categorias, productos = productos) }
    }
    fun catalogo() = ejecutar { cargarCatalogo() }
    fun producto(id: Int) = ejecutar {
        val producto = repo.producto(id)
        _state.update { s -> s.copy(detalleProducto = producto,
            productos = s.productos.map { if (it.id == id) producto else it }) }
    }
    fun cantidad(id: Int, delta: Int) {
        val s = _state.value
        if (s.busy || s.pendiente) return
        val producto = s.productos.firstOrNull { it.id == id } ?: return
        val anterior = s.carrito[id] ?: 0
        val nueva = (anterior + delta).coerceAtLeast(0)
        if (delta > 0 && (nueva > minOf(producto.stock, 10000) || (anterior == 0 && s.carrito.size >= 50))) {
            informar("Cantidad superior a las existencias o al límite del pedido.", true); return
        }
        _state.update { it.copy(carrito = if (nueva == 0) it.carrito - id else it.carrito + (id to nueva)) }
    }
    fun alternarFavorito(id: Int) {
        _state.update { s -> s.copy(favoritos = if (id in s.favoritos) s.favoritos - id else s.favoritos + id) }
    }
    fun recomprar(pedido: PedidoDto) {
        if (_state.value.busy || _state.value.pendiente) return
        ejecutar {
            cargarCatalogo()
            val s = _state.value
            val nuevo = s.carrito.toMutableMap()
            var omitidos = 0
            for (a in pedido.articulos) {
                val p = s.productos.firstOrNull { it.id == a.productoId }
                val actual = nuevo[a.productoId] ?: 0
                if (p == null || actual + a.cantidad > minOf(p.stock, 10000) || (actual == 0 && nuevo.size >= 50)) {
                    omitidos++
                } else nuevo[a.productoId] = actual + a.cantidad
            }
            _state.update { it.copy(carrito = nuevo) }
            informar(if (omitidos == 0) "Artículos agregados. Revisa tu carrito." else "Revisa tu carrito: $omitidos artículos omitidos por disponibilidad o límites.")
        }
    }
    fun confirmar() {
        val lineas = _state.value.carrito.toMap()
        if (lineas.isEmpty()) return
        ejecutar {
            val clave = clavePendiente ?: UUID.randomUUID().toString().also { clavePendiente = it }
            _state.update { it.copy(pendiente = true) }
            val pedido = try { repo.crear(lineas, clave) }
            catch (e: HttpException) {
                // El servidor rechazó explícitamente el contenido, no un fallo de transporte.
                if (e.code() in listOf(400, 404, 409, 422)) {
                    clavePendiente = null
                    _state.update { it.copy(pendiente = false) }
                }
                throw e
            }
            clavePendiente = null
            _state.update { it.copy(carrito = emptyMap(), pendiente = false,
                pedidos = listOf(pedido) + it.pedidos.filterNot { p -> p.id == pedido.id }) }
            actualizarTrasCambio("Pedido #${pedido.id} confirmado correctamente.")
        }
    }
    private suspend fun actualizarTrasCambio(mensaje: String) {
        try { cargarCatalogo(); informar(mensaje) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { informar("$mensaje Actualiza el catálogo para consultar las existencias.") }
    }
    // Sólo una lectura completa de la API permite afirmar que hay cero pedidos.
    // Conservamos la lista anterior si falla la actualización de esta sesión.
    fun historial() = ejecutar {
        _state.update { it.copy(cargaHistorial = CargaHistorial.ACTUALIZANDO, avisoHistorial = null) }
        try {
            val pedidos = repo.pedidos()
            _state.update {
                it.copy(
                    pedidos = pedidos, cargaHistorial = CargaHistorial.LISTO,
                    avisoHistorial = null, error = false
                )
            }
        } catch (e: CancellationException) {
            _state.update { it.copy(cargaHistorial = CargaHistorial.INICIAL) }
            throw e
        } catch (e: Exception) {
            // La ruta común gestiona el vencimiento de la sesión y su limpieza.
            if (e is HttpException && e.code() == 401) throw e
            val aviso = if (e is IOException) {
                "Revisa tu conexión y vuelve a intentarlo."
            } else {
                describir(e)
            }
            _state.update { it.copy(cargaHistorial = CargaHistorial.ERROR, avisoHistorial = aviso) }
        }
    }
    fun pedido(id: Int) = ejecutar {
        val pedido = repo.pedido(id)
        _state.update { it.copy(detallePedido = pedido, edicion = null) }
    }
    fun iniciarEdicion() {
        val s = _state.value
        val pedido = s.detallePedido ?: return
        if (s.busy || pedido.estado != "CONFIRMADO") return
        _state.update { it.copy(edicion = pedido.articulos.associate { a -> a.productoId to a.cantidad }) }
    }
    fun descartarEdicion() { if (!_state.value.busy) _state.update { it.copy(edicion = null) } }
    fun editarCantidad(id: Int, delta: Int) {
        val s = _state.value
        val edicion = s.edicion ?: return
        if (s.busy) return
        val anterior = edicion[id] ?: 0
        val nueva = (anterior + delta).coerceAtLeast(0)
        val reservada = s.detallePedido?.articulos?.firstOrNull { it.productoId == id }?.cantidad ?: 0
        val stock = s.productos.firstOrNull { it.id == id }?.stock ?: 0
        if (delta > 0 && (nueva > minOf(stock + reservada, 10000) || (anterior == 0 && edicion.size >= 50))) {
            informar("No hay existencias suficientes o se alcanzó el límite del pedido.", true); return
        }
        _state.update { it.copy(edicion = if (nueva == 0) edicion - id else edicion + (id to nueva)) }
    }
    private fun guardarEnEstado(pedido: PedidoDto) {
        _state.update { it.copy(detallePedido = pedido, edicion = null,
            pedidos = (listOf(pedido) + it.pedidos.filterNot { p -> p.id == pedido.id }).sortedByDescending { p -> p.id }) }
    }
    fun modificar() {
        val s = _state.value
        val id = s.detallePedido?.id ?: return
        val lineas = s.edicion ?: return
        if (lineas.isEmpty()) { informar("Conserva al menos un artículo o cancela el pedido.", true); return }
        ejecutar { guardarEnEstado(repo.modificar(id, lineas)); actualizarTrasCambio("Pedido #$id actualizado.") }
    }
    fun cancelar(id: Int) = ejecutar {
        guardarEnEstado(repo.cancelar(id)); actualizarTrasCambio("Pedido #$id cancelado. Inventario restituido.")
    }
}
