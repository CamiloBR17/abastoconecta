package com.brsoftlutions.abastoconecta.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.brsoftlutions.abastoconecta.data.remote.*
import com.brsoftlutions.abastoconecta.ui.theme.*
import com.brsoftlutions.abastoconecta.ui.viewmodel.*
import java.text.Normalizer
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

private val forma = RoundedCornerShape(18.dp)
private fun moneda(valor: String): String = moneda(valor.toBigDecimalOrNull() ?: BigDecimal.ZERO)
private fun moneda(valor: BigDecimal): String = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(valor)
private fun total(productos: List<ProductoDto>, carrito: Map<Int, Int>): BigDecimal = carrito.entries.fold(BigDecimal.ZERO) { acc, (id, qty) ->
    val precio = productos.firstOrNull { it.id == id }?.precio?.toBigDecimalOrNull() ?: BigDecimal.ZERO
    acc + precio.multiply(BigDecimal.valueOf(qty.toLong()))
}

@Composable
fun AbastoApp(vm: AbastoViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    if (s.correo == null) {
        Login(s, vm)
        return
    }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val ruta = entry?.destination?.route ?: "catalogo"
    val tabs = listOf("catalogo" to "Inicio", "carrito" to "Carrito", "pedidos" to "Pedidos", "cuenta" to "Cuenta")
    val principal = tabs.any { it.first == ruta }
    Scaffold(
        containerColor = Marfil,
        topBar = {
            Surface(color = Marfil) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!principal) TextButton(onClick = { nav.popBackStack() }, enabled = !s.busy) { Text("Volver") }
                    Marca(Modifier.weight(1f))
                    if (s.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else if (ruta == "catalogo") TextButton(onClick = vm::catalogo) { Text("Actualizar") }
                }
            }
        },
        bottomBar = {
            if (principal) NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                tabs.forEach { (destino, etiqueta) ->
                    NavigationBarItem(
                        selected = ruta == destino,
                        enabled = !s.busy,
                        onClick = {
                            if (ruta != destino) nav.navigate(destino) {
                                popUpTo("catalogo") { saveState = false }
                                launchSingleTop = true
                            }
                        },
                        icon = { Box {
                            LineIcon(destino, if (ruta == destino) Bosque else TextoSecundario)
                            if (destino == "carrito" && s.carrito.isNotEmpty()) {
                                Badge(Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-4).dp)) { Text(s.carrito.values.sum().toString()) }
                            }
                        } },
                        label = { Text(etiqueta) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Lima, selectedTextColor = Bosque, unselectedTextColor = TextoSecundario)
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            AnimatedVisibility(s.mensaje != null) { Mensaje(s, vm::limpiarMensaje) }
            if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            NavHost(
                navController = nav, startDestination = "catalogo", modifier = Modifier.weight(1f),
                enterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(240)) { it / 14 } },
                exitTransition = { fadeOut(tween(140)) },
                popEnterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(240)) { -it / 14 } },
                popExitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { it / 14 } }
            ) {
                composable("catalogo") { Catalogo(s, vm, { nav.navigate("producto/$it") }, { nav.navigate("carrito") { popUpTo("catalogo"); launchSingleTop = true } }) }
                composable("producto/{id}") { e ->
                    val id = e.arguments?.getString("id")?.toIntOrNull() ?: -1
                    LaunchedEffect(id) { if (id > 0) vm.producto(id) }
                    DetalleProducto(s, id, vm) { nav.navigate("carrito") { popUpTo("catalogo") } }
                }
                composable("carrito") { Carrito(s, vm, { nav.navigate("pedidos") { popUpTo("catalogo"); launchSingleTop = true } }, { nav.popBackStack("catalogo", false) }) }
                composable("pedidos") {
                    // Al volver con una solicitud aún activa, esperar a que se libere.
                    var solicitar by remember { mutableStateOf(true) }
                    LaunchedEffect(s.busy) {
                        if (solicitar && !s.busy) {
                            solicitar = false
                            vm.historial()
                        }
                    }
                    Historial(s, vm, { nav.navigate("pedido/$it") }, { nav.popBackStack("catalogo", false) })
                }
                composable("pedido/{id}") { e ->
                    val id = e.arguments?.getString("id")?.toIntOrNull() ?: -1
                    LaunchedEffect(id) { if (id > 0) vm.pedido(id) }
                    DetallePedido(s, id, vm)
                }
                composable("cuenta") { Cuenta(s, vm) { destino ->
                    nav.navigate(destino) { popUpTo("catalogo"); launchSingleTop = true }
                } }
            }
        }
    }
}

@Composable
private fun LineIcon(kind: String, tint: Color, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height; val sw = w * .075f
        fun line(a: Float, b: Float, c: Float, d: Float) = drawLine(tint, Offset(w*a,h*b),Offset(w*c,h*d),sw,StrokeCap.Round)
        fun box(a: Float,b: Float,c: Float,d: Float) = drawRect(tint,Offset(w*a,h*b),Size(w*c,h*d),style=Stroke(sw))
        fun circle(x: Float,y: Float,r: Float) = drawCircle(tint,w*r,Offset(w*x,h*y),style=Stroke(sw))
        when(kind) {
            "catalogo" -> { line(.1f,.44f,.5f,.12f); line(.5f,.12f,.9f,.44f); line(.22f,.42f,.22f,.86f); line(.78f,.42f,.78f,.86f); line(.22f,.86f,.78f,.86f); box(.43f,.62f,.14f,.24f) }
            "carrito" -> { line(.08f,.18f,.22f,.18f); line(.22f,.18f,.33f,.66f); line(.33f,.66f,.78f,.66f); line(.78f,.66f,.9f,.3f); line(.9f,.3f,.25f,.3f); circle(.37f,.84f,.07f); circle(.74f,.84f,.07f) }
            "pedidos" -> { box(.22f,.12f,.56f,.76f); line(.35f,.33f,.66f,.33f); line(.35f,.5f,.66f,.5f); line(.35f,.67f,.56f,.67f) }
            "cuenta" -> { circle(.5f,.31f,.17f); drawArc(tint,180f,180f,false,Offset(w*.15f,h*.55f),Size(w*.7f,h*.54f),style=Stroke(sw,cap=StrokeCap.Round)) }
            else -> {
                val p = Path().apply { moveTo(w*.5f,h*.07f); lineTo(w*.91f,h*.29f); lineTo(w*.91f,h*.73f); lineTo(w*.5f,h*.95f); lineTo(w*.09f,h*.73f); lineTo(w*.09f,h*.29f); close() }
                drawPath(p,tint,style=Stroke(sw,join=StrokeJoin.Round)); line(.09f,.29f,.5f,.51f); line(.91f,.29f,.5f,.51f); line(.5f,.51f,.5f,.95f); line(.3f,.18f,.7f,.40f)
            }
        }
    }
}

@Composable
private fun Marca(modifier: Modifier = Modifier, invertida: Boolean = false) {
    CommerceBrand(modifier, invertida)
}

@Composable
private fun Mensaje(s: AbastoState, cerrar: () -> Unit) {
    val mensaje = s.mensaje ?: return
    Surface(color = if (s.error) MaterialTheme.colorScheme.errorContainer else VerdeSuave, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(mensaje, Modifier.weight(1f).padding(vertical = 10.dp), color = if (s.error) MaterialTheme.colorScheme.onErrorContainer else Bosque, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = cerrar) { Text("Cerrar") }
        }
    }
}

@Composable
private fun Accion(texto: String, accion: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth()) {
    Button(onClick = accion, enabled = enabled, modifier = modifier.heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Lima, contentColor = Bosque)) { Text(texto, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun Cantidad(qty: Int, quitar: () -> Unit, sumar: () -> Unit, enabled: Boolean, puedeSumar: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(onClick = quitar, enabled = enabled && qty > 0, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(48.dp), shape = RoundedCornerShape(12.dp)) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text(qty.toString(), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 3.dp))
        OutlinedButton(onClick = sumar, enabled = enabled && puedeSumar, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(48.dp), shape = RoundedCornerShape(12.dp)) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}

@Composable
private fun EstadoPedido(p: PedidoDto) {
    val confirmado = p.estado == "CONFIRMADO"
    val cancelado = p.estado == "CANCELADO"
    val tint = if (confirmado) Color(0xFF275C3E) else if (cancelado) Color(0xFF963B33) else TextoSecundario
    Surface(color = if (confirmado) VerdeSuave else if (cancelado) Color(0xFFF8E9E4) else Color(0xFFF0ECE8), shape = RoundedCornerShape(50.dp)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(tint))
            Text(p.estado.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() }, color = tint, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun fechaComercial(valor: String?): String {
    val iso = valor?.take(10).orEmpty()
    return runCatching { java.time.LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern("d MMM uuuu", Locale.forLanguageTag("es-MX"))) }.getOrDefault(iso)
}

internal fun AbastoState.historialConfirmado() = cargaHistorial == CargaHistorial.LISTO

@Composable
private fun Historial(s: AbastoState, vm: AbastoViewModel, abrir: (Int) -> Unit, catalogo: () -> Unit) {
    var filtro by rememberSaveable { mutableStateOf("Todos") }
    val datosActuales = s.historialConfirmado()
    val fallo = s.cargaHistorial == CargaHistorial.ERROR
    val hayAnteriores = s.pedidos.isNotEmpty()
    val activos = s.pedidos.count { it.estado == "CONFIRMADO" }
    val cancelados = s.pedidos.count { it.estado == "CANCELADO" }
    val visibles = s.pedidos.filter { filtro == "Todos" || (filtro == "Confirmados" && it.estado == "CONFIRMADO") || (filtro == "Cancelados" && it.estado == "CANCELADO") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("GESTIÓN COMERCIAL", style = MaterialTheme.typography.labelMedium, color = Color(0xFF306749))
                    Text("Mis pedidos", style = MaterialTheme.typography.headlineLarge, color = Bosque)
                }
                if (datosActuales) {
                    TextButton(onClick = vm::historial, enabled = !s.busy) { Text("Actualizar") }
                }
            }
        }
        if (!datosActuales) {
            item {
                Surface(
                    shape = forma, color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE0E2D8))
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (fallo) {
                            Text(
                                "No se pudo actualizar el historial",
                                style = MaterialTheme.typography.titleLarge, color = Bosque
                            )
                            Text(
                                s.avisoHistorial ?: "Vuelve a intentarlo.",
                                style = MaterialTheme.typography.bodyMedium, color = TextoSecundario
                            )
                            Accion("Reintentar", vm::historial, enabled = !s.busy)
                        } else {
                            Text("Consultando pedidos…", style = MaterialTheme.typography.titleMedium, color = Bosque)
                        }
                        if (hayAnteriores) {
                            Text(
                                "Se muestran los últimos pedidos disponibles de esta sesión.",
                                style = MaterialTheme.typography.bodySmall, color = TextoSecundario
                            )
                        }
                    }
                }
            }
            if (!hayAnteriores) return@LazyColumn
        } else {
            item {
                Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF0C251F)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("TU ACTIVIDAD", color = Lima, style = MaterialTheme.typography.labelMedium)
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(s.pedidos.size.toString(), color = Color.White, style = MaterialTheme.typography.displayMedium)
                            Text(if (s.pedidos.size == 1) "pedido registrado" else "pedidos registrados", color = Color(0xFFD9E5D9), modifier = Modifier.padding(bottom = 7.dp))
                        }
                        HorizontalDivider(color = Color(0xFF416257))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Column(Modifier.weight(1f)) { Text(activos.toString(), color = Lima, style = MaterialTheme.typography.headlineMedium); Text("Confirmados", color = Color.White, style = MaterialTheme.typography.bodySmall) }
                            Column(Modifier.weight(1f)) { Text(cancelados.toString(), color = Color.White, style = MaterialTheme.typography.headlineMedium); Text("Cancelados", color = Color(0xFFD9E5D9), style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Todos", "Confirmados", "Cancelados")) { opcion ->
                    FilterChip(selected = filtro == opcion, onClick = { filtro = opcion }, label = { Text(opcion) })
                }
            }
        }
        if (visibles.isEmpty()) item {
            Surface(color = Color.White, shape = forma, border = BorderStroke(1.dp, Color(0xFFE0E2D8))) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(VerdeSuave), contentAlignment = Alignment.Center) {
                        LineIcon("pedidos", Bosque, Modifier.size(34.dp))
                    }
                    val filtrado = filtro != "Todos"
                    Text(
                        if (filtrado) "Sin resultados en este filtro" else "Tu historial empieza aquí",
                        style = MaterialTheme.typography.titleLarge, color = Bosque,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        if (filtrado) "Prueba con todos los estados." else "Tus pedidos aparecerán aquí cuando los confirmes.",
                        color = TextoSecundario, style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Accion(
                        if (filtrado) "Ver todos" else "Explorar catálogo",
                        { if (filtrado) filtro = "Todos" else catalogo() }, enabled = !s.busy
                    )
                }
            }
        } else items(visibles, key = { it.id }) { p ->
            Card(onClick = { abrir(p.id) }, enabled = !s.busy, shape = forma, colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Color(0xFFE0E2D8))) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(VerdeSuave), contentAlignment = Alignment.Center) { LineIcon("pedidos", Bosque) }
                        Column(Modifier.weight(1f)) { Text("Pedido #${p.id}", style = MaterialTheme.typography.titleMedium, color = Bosque); Text(fechaComercial(p.fecha), color = TextoSecundario, style = MaterialTheme.typography.bodySmall) }
                        EstadoPedido(p)
                    }
                    HorizontalDivider(color = Color(0xFFE0E2D8))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(quantityLabel(p.articulos.size, p.articulos.sumOf { it.cantidad }), color = TextoSecundario, style = MaterialTheme.typography.bodySmall); Text("Ver detalle →", color = Bosque, style = MaterialTheme.typography.labelLarge) }
                        Text(moneda(p.total), style = MaterialTheme.typography.headlineSmall, color = Bosque)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetallePedido(s: AbastoState, id: Int, vm: AbastoViewModel) {
    val pedido = s.detallePedido?.takeIf { it.id == id }
    var cancelar by remember { mutableStateOf(false) }
    if (pedido == null) {
        Column(Modifier.padding(16.dp)) { Text("Consultando pedido #$id"); TextButton(onClick = { vm.pedido(id) }, enabled = !s.busy) { Text("Volver a consultar") } }
        return
    }
    val edicion = s.edicion
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Pedido #$id", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f), color = Bosque)
            EstadoPedido(pedido)
        }
        Text(fechaComercial(pedido.fecha), color = TextoSecundario)
        Text(if (edicion == null) "Artículos del pedido" else "Edita las cantidades o agrega productos", style = MaterialTheme.typography.titleMedium)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (edicion == null) {
                items(pedido.articulos, key = { it.productoId }) { a ->
                    Surface(shape = forma, color = Color.White) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(s.productos.firstOrNull { it.id == a.productoId }?.nombre ?: "Producto #${a.productoId}", fontWeight = FontWeight.SemiBold)
                            Text("${a.cantidad} × ${moneda(a.precioUnitario)}", color = TextoSecundario)
                        }
                    }
                }
            } else {
                val ids = (pedido.articulos.map { it.productoId } + s.productos.map { it.id }).distinct()
                items(ids, key = { it }) { pid ->
                    val p = s.productos.firstOrNull { it.id == pid }
                    val reservado = pedido.articulos.firstOrNull { it.productoId == pid }?.cantidad ?: 0
                    val qty = edicion[pid] ?: 0
                    Surface(shape = forma, color = Color.White) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(p?.nombre ?: "Producto #$pid", fontWeight = FontWeight.SemiBold)
                            Text("${(p?.stock ?: 0) + reservado} máximo disponible", color = TextoSecundario)
                            Cantidad(qty, { vm.editarCantidad(pid,-1) }, { vm.editarCantidad(pid,1) }, !s.busy, qty < (p?.stock ?: 0) + reservado)
                        }
                    }
                }
            }
        }
        Surface(shape = forma, color = Color(0xFF0C251F)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (edicion == null) "Total registrado" else "Total anterior", color = Color(0xFFD9E5D9), modifier = Modifier.weight(1f))
                Text(moneda(pedido.total), style = MaterialTheme.typography.headlineMedium, color = Color.White)
            }
        }
        if (edicion == null) OutlinedButton(onClick = { vm.recomprar(pedido) }, enabled = !s.busy && !s.pendiente, modifier = Modifier.fillMaxWidth()) { Text("Volver a comprar") }
        if (edicion != null) {
            Accion("Guardar cambios", vm::modificar, !s.busy && edicion.isNotEmpty())
            OutlinedButton(onClick = vm::descartarEdicion, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) { Text("Descartar cambios") }
        } else if (pedido.estado == "CONFIRMADO") {
            Accion("Modificar pedido", vm::iniciarEdicion, !s.busy)
            OutlinedButton(onClick = { cancelar = true }, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) { Text("Cancelar pedido", color = MaterialTheme.colorScheme.error) }
        } else Text("El pedido cancelado se conserva en tu historial.", color = TextoSecundario)
    }
    if (cancelar) AlertDialog(onDismissRequest = { cancelar = false }, title = { Text("¿Cancelar este pedido?") }, text = { Text("El pedido quedará cancelado y sus existencias serán restituidas. Esta acción no se puede deshacer desde la aplicación.") }, confirmButton = { TextButton(onClick = { cancelar = false; vm.cancelar(id) }) { Text("Cancelar pedido", color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton(onClick = { cancelar = false }) { Text("Conservar pedido") } })
}

@Composable
private fun Cuenta(s: AbastoState, vm: AbastoViewModel, navegar: (String) -> Unit) {
    var salir by remember { mutableStateOf(false) }
    val inicial = s.correo.orEmpty().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text("ESPACIO DE TRABAJO", color = Color(0xFF306749), style = MaterialTheme.typography.labelMedium)
            Text("Mi cuenta", style = MaterialTheme.typography.headlineLarge, color = Bosque)
        }
        item {
            Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF0C251F)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)).background(Lima), contentAlignment = Alignment.Center) { Text(inicial, color = Bosque, style = MaterialTheme.typography.headlineMedium) }
                        Column(Modifier.weight(1f)) {
                            Text("Cliente registrado", color = Color.White, style = MaterialTheme.typography.titleLarge)
                            Text(s.correo.orEmpty(), color = Color(0xFFD9E5D9), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider(color = Color(0xFF416257))
                    Text("CUENTA COMERCIAL B2B", color = Lima, style = MaterialTheme.typography.labelMedium)
                    Text("Tu espacio de abastecimiento", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            Text("Accesos rápidos", style = MaterialTheme.typography.titleLarge, color = Bosque)
            Spacer(Modifier.height(9.dp))
            Surface(shape = forma, color = Color.White, border = BorderStroke(1.dp, Color(0xFFE0E2D8))) {
                Column {
                    CuentaAcceso("pedidos", "Mis pedidos", "Consulta tu historial", !s.busy) { navegar("pedidos") }
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = Color(0xFFE0E2D8))
                    CuentaAcceso("carrito", "Mi carrito", "${s.carrito.values.sum()} unidades en el carrito", !s.busy) { navegar("carrito") }
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = Color(0xFFE0E2D8))
                    CuentaAcceso("catalogo", "Catálogo", "Explora los productos disponibles", !s.busy) { navegar("catalogo") }
                }
            }
        }
        item {
            Text("Sesión", style = MaterialTheme.typography.titleLarge, color = Bosque)
            Spacer(Modifier.height(9.dp))
            if (s.pendiente) Text("Resuelve la confirmación pendiente en el carrito antes de cerrar sesión.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { salir = true }, enabled = !s.busy && !s.pendiente, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp)) { Text("Cerrar sesión", color = if (!s.busy && !s.pendiente) MaterialTheme.colorScheme.error else TextoSecundario) }
            Spacer(Modifier.height(12.dp))
            Text("AbastoConecta · Entorno de demostración", color = TextoSecundario, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (salir) AlertDialog(onDismissRequest = { salir = false }, title = { Text("¿Cerrar sesión?") }, text = { Text("Se cerrará tu sesión y se limpiará el carrito de esta sesión.") }, confirmButton = { TextButton(onClick = { salir = false; vm.logout() }, enabled = !s.busy && !s.pendiente) { Text("Cerrar sesión", color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton(onClick = { salir = false }) { Text("Continuar aquí") } })
}

@Composable
private fun CuentaAcceso(icono: String, titulo: String, detalle: String, habilitado: Boolean, accion: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(enabled = habilitado, onClick = accion).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(VerdeSuave), contentAlignment = Alignment.Center) { LineIcon(icono, Bosque) }
        Column(Modifier.weight(1f)) { Text(titulo, color = Bosque, style = MaterialTheme.typography.titleMedium); Text(detalle, color = TextoSecundario, style = MaterialTheme.typography.bodySmall) }
        Text("›", color = Bosque, style = MaterialTheme.typography.headlineMedium)
    }
}
