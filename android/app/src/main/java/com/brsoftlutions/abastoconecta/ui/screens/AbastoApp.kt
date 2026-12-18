package com.brsoftlutions.abastoconecta.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
private fun moneda(valor: BigDecimal): String = NumberFormat.getCurrencyInstance(Locale("es", "MX")).format(valor)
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
            if (principal) NavigationBar(containerColor = Color.White) {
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
            NavHost(navController = nav, startDestination = "catalogo", modifier = Modifier.weight(1f)) {
                composable("catalogo") { Catalogo(s, vm, { nav.navigate("producto/$it") }) }
                composable("producto/{id}") { e ->
                    val id = e.arguments?.getString("id")?.toIntOrNull() ?: -1
                    LaunchedEffect(id) { if (id > 0) vm.producto(id) }
                    DetalleProducto(s, id, vm) { nav.navigate("carrito") { popUpTo("catalogo") } }
                }
                composable("carrito") { Carrito(s, vm) { nav.navigate("pedidos") { popUpTo("catalogo") } } }
                composable("pedidos") {
                    LaunchedEffect(Unit) { vm.historial() }
                    Historial(s, vm) { nav.navigate("pedido/$it") }
                }
                composable("pedido/{id}") { e ->
                    val id = e.arguments?.getString("id")?.toIntOrNull() ?: -1
                    LaunchedEffect(id) { if (id > 0) vm.pedido(id) }
                    DetallePedido(s, id, vm)
                }
                composable("cuenta") { Cuenta(s, vm) }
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
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(if (invertida) Lima else Bosque), contentAlignment = Alignment.Center) {
            LineIcon("caja", if (invertida) Bosque else Lima, Modifier.size(25.dp))
        }
        Text("abastoconecta", color = if (invertida) Color.White else Bosque, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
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
private fun Login(s: AbastoState, vm: AbastoViewModel) {
    var correo by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    Scaffold(containerColor = Marfil) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Surface(color = Bosque, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Marca(invertida = true)
                    Text("TU NEGOCIO · TU RITMO", color = Lima, style = MaterialTheme.typography.labelLarge)
                    Text("Abastece.\nCrece. Conecta.", color = Color.White, style = MaterialTheme.typography.headlineLarge)
                    Text("Los productos que tu negocio necesita, en un solo lugar.", color = Color(0xFFD9E4DA), style = MaterialTheme.typography.bodyLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { LineIcon("caja", Lima, Modifier.size(74.dp)) }
                }
            }
            Text("Bienvenido a AbastoConecta", style = MaterialTheme.typography.headlineMedium, color = Bosque)
            Text("Ingresa a tu cuenta de cliente para gestionar tus compras.", color = TextoSecundario)
            Mensaje(s, vm::limpiarMensaje)
            OutlinedTextField(value = correo, onValueChange = { correo = it }, label = { Text("Correo electrónico") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = !s.busy)
            OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Contraseña") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(), trailingIcon = { TextButton(onClick = { visible = !visible }) { Text(if (visible) "Ocultar" else "Ver") } }, singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = !s.busy)
            Accion(if (s.busy) "Iniciando sesión…" else "Iniciar sesión", { vm.login(correo, password) }, !s.busy)
            if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Acceso para clientes registrados · Entorno de demostración", color = TextoSecundario, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Foto(p: ProductoDto, modifier: Modifier) {
    val url = p.imagenUrl.orEmpty().let { if (it.startsWith("/")) "http://10.0.2.2:8000$it" else it }
    var fallo by remember(url) { mutableStateOf(false) }
    Box(modifier.clip(RoundedCornerShape(13.dp)).background(VerdeSuave), contentAlignment = Alignment.Center) {
        if (url.isNotBlank() && !fallo) {
            AsyncImage(model = url, contentDescription = p.nombre, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp), onError = { fallo = true })
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                LineIcon("caja", Color(0xFF769180), Modifier.size(42.dp))
                Text("Sin fotografía", style = MaterialTheme.typography.labelSmall, color = TextoSecundario)
            }
        }
    }
}

@Composable
private fun Catalogo(s: AbastoState, vm: AbastoViewModel, abrir: (Int) -> Unit) {
    var buscar by rememberSaveable { mutableStateOf("") }
    var categoria by rememberSaveable { mutableStateOf<Int?>(null) }
    val consulta = buscar.trim()
    val gridState = rememberLazyGridState()
    val normalizar: (String) -> String = { texto ->
        Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
    }
    val filtrados = s.productos.filter { p ->
        (categoria == null || p.categoriaId == categoria) &&
            normalizar("${p.nombre} ${p.marca} ${p.presentacion}").contains(normalizar(consulta))
    }
    LaunchedEffect(consulta, categoria) {
        if (filtrados.isNotEmpty()) gridState.scrollToItem(0)
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(color = Bosque, shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("ABASTO PARA TU NEGOCIO", color = Lima, style = MaterialTheme.typography.labelMedium)
                        Text("Tu negocio, siempre abastecido.", color = Color.White, style = MaterialTheme.typography.titleLarge)
                        Text("Consulta precios y existencias.", color = Color(0xFFD9E4DA), style = MaterialTheme.typography.bodyMedium)
                    }
                    LineIcon("caja", Lima, Modifier.size(48.dp))
                }
            }
            OutlinedTextField(
                value = buscar,
                onValueChange = { buscar = it; if (it.isNotBlank()) categoria = null },
                label = { Text("Buscar en todo el catálogo") },
                trailingIcon = { if (buscar.isNotEmpty()) TextButton(onClick = { buscar = "" }) { Text("Borrar") } },
                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)
            )
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            item { FilterChip(selected = categoria == null, onClick = { categoria = null; buscar = "" }, label = { Text("Todos") }) }
            items(s.categorias, key = { it.id }) { c -> FilterChip(selected = categoria == c.id, onClick = { categoria = c.id; buscar = "" }, label = { Text(c.nombre) }) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Catálogo", style = MaterialTheme.typography.titleLarge, color = Bosque, modifier = Modifier.weight(1f))
            Text("${filtrados.size} productos", color = TextoSecundario, style = MaterialTheme.typography.bodyMedium)
        }
        if (filtrados.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
                if (s.busy) {
                    CircularProgressIndicator()
                    Text("Cargando productos…", color = TextoSecundario)
                } else {
                    Text(if (s.error && s.productos.isEmpty()) "No pudimos cargar el catálogo" else "No encontramos productos", style = MaterialTheme.typography.titleLarge, color = Bosque)
                    Text("Prueba otra búsqueda o vuelve a consultar el catálogo.", color = TextoSecundario)
                    if (consulta.isNotEmpty() || categoria != null) {
                        TextButton(onClick = { buscar = ""; categoria = null }) { Text("Ver todos los productos") }
                    } else {
                        TextButton(onClick = vm::catalogo) { Text("Actualizar catálogo") }
                    }
                }
            }
        } else
        LazyVerticalGrid(columns = GridCells.Fixed(2), state = gridState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtrados, key = { it.id }) { p ->
                Card(shape = forma, colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Column(Modifier.clickable(enabled = !s.busy) { abrir(p.id) }, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Foto(p, Modifier.fillMaxWidth().aspectRatio(1.15f))
                            Text(p.marca, color = TextoSecundario, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                            Text(p.nombre, fontWeight = FontWeight.SemiBold, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(p.presentacion, color = TextoSecundario, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(moneda(p.precio), style = MaterialTheme.typography.titleMedium, color = Bosque)
                            Text(if (p.stock > 0) "${p.stock} disponibles" else "Agotado", color = if (p.stock > 0) TextoSecundario else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                        }
                        val qty = s.carrito[p.id] ?: 0
                        Accion(if (qty > 0) "Agregar · $qty" else "Agregar", { vm.cantidad(p.id, 1) }, !s.busy && !s.pendiente && qty < p.stock)
                    }
                }
            }
        }
    }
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
private fun DetalleProducto(s: AbastoState, id: Int, vm: AbastoViewModel, carrito: () -> Unit) {
    val p = s.detalleProducto?.takeIf { it.id == id } ?: s.productos.firstOrNull { it.id == id }
    if (p == null) { Text("Producto no disponible", Modifier.padding(20.dp)); return }
    val qty = s.carrito[p.id] ?: 0
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Foto(p, Modifier.fillMaxWidth().height(250.dp))
        Text(p.marca, color = TextoSecundario)
        Text(p.nombre, style = MaterialTheme.typography.headlineLarge, color = Bosque)
        Text(p.presentacion, style = MaterialTheme.typography.bodyLarge)
        Text(moneda(p.precio), style = MaterialTheme.typography.headlineMedium, color = Bosque)
        Text("${p.stock} unidades disponibles · MXN", color = TextoSecundario)
        HorizontalDivider()
        Text("Cantidad en carrito", style = MaterialTheme.typography.titleMedium)
        Cantidad(qty, { vm.cantidad(p.id,-1) }, { vm.cantidad(p.id,1) }, !s.busy && !s.pendiente, qty < p.stock)
        Accion("Ver carrito", carrito, !s.busy)
    }
}

@Composable
private fun Carrito(s: AbastoState, vm: AbastoViewModel, historial: () -> Unit) {
    var confirmar by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Tu carrito", style = MaterialTheme.typography.headlineLarge, color = Bosque)
        Text("${s.carrito.values.sum()} unidades · ${s.carrito.size} productos", color = TextoSecundario)
        if (s.pendiente) Text("Confirmación pendiente. Reintenta el mismo pedido; las cantidades permanecen bloqueadas para evitar duplicados.", color = MaterialTheme.colorScheme.error)
        if (s.carrito.isEmpty()) Text("Tu carrito está vacío. Agrega productos desde el catálogo.", color = TextoSecundario)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(s.carrito.entries.toList(), key = { it.key }) { (id, qty) ->
                val p = s.productos.firstOrNull { it.id == id }
                Surface(color = Color.White, shape = forma) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (p != null) Foto(p, Modifier.size(64.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p?.nombre ?: "Producto #$id", style = MaterialTheme.typography.titleMedium)
                                Text(p?.presentacion.orEmpty(), color = TextoSecundario)
                                Text(p?.let { moneda(it.precio) } ?: "Precio por consultar", color = Bosque)
                            }
                        }
                        Cantidad(qty, { vm.cantidad(id,-1) }, { vm.cantidad(id,1) }, !s.busy && !s.pendiente, p != null && qty < p.stock)
                    }
                }
            }
        }
        Surface(color = Bosque, shape = forma) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Total estimado · MXN", color = Color(0xFFD9E4DA))
                Text(moneda(total(s.productos,s.carrito)), style = MaterialTheme.typography.headlineLarge, color = Color.White)
                Text("El servidor verifica el precio y las existencias al confirmar.", color = Color(0xFFD9E4DA), style = MaterialTheme.typography.bodySmall)
                Accion(if (s.pendiente) "Reintentar confirmación" else "Confirmar pedido", { confirmar = true }, !s.busy && s.carrito.isNotEmpty())
            }
        }
        TextButton(onClick = historial, enabled = !s.busy, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Consultar mis pedidos") }
    }
    if (confirmar) AlertDialog(onDismissRequest = { confirmar = false }, title = { Text("Confirmar pedido") }, text = { Text("Se registrará tu pedido y se actualizarán las existencias. El servidor calculará el total definitivo.") }, confirmButton = { TextButton(onClick = { confirmar = false; vm.confirmar() }) { Text("Confirmar") } }, dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Volver") } })
}

@Composable
private fun EstadoPedido(p: PedidoDto) {
    Surface(color = if (p.estado == "CONFIRMADO") VerdeSuave else Color(0xFFF0ECE8), shape = RoundedCornerShape(8.dp)) {
        Text(p.estado.lowercase().replaceFirstChar { it.uppercase() }, color = if (p.estado == "CONFIRMADO") Bosque else TextoSecundario, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Historial(s: AbastoState, vm: AbastoViewModel, abrir: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mis pedidos", style = MaterialTheme.typography.headlineMedium, color = Bosque, modifier = Modifier.weight(1f))
            TextButton(onClick = vm::historial, enabled = !s.busy) { Text("Actualizar") }
        }
        Text("Consulta y administra tus pedidos registrados.", color = TextoSecundario)
        if (s.pedidos.isEmpty() && !s.busy) Text("No hay pedidos para mostrar.", color = TextoSecundario)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(s.pedidos, key = { it.id }) { p ->
                Card(onClick = { abrir(p.id) }, enabled = !s.busy, shape = forma, colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Pedido #${p.id}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            EstadoPedido(p)
                        }
                        Text(p.fecha?.take(10).orEmpty(), color = TextoSecundario)
                        Text("${p.articulos.sumOf { it.cantidad }} unidades", color = TextoSecundario)
                        Text(moneda(p.total), style = MaterialTheme.typography.titleLarge, color = Bosque)
                        Text("Ver detalle", color = Bosque, fontWeight = FontWeight.SemiBold)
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
        Text(pedido.fecha?.take(10).orEmpty(), color = TextoSecundario)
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
        Text("${if (edicion == null) "Total registrado" else "Total anterior"}: ${moneda(pedido.total)} MXN", style = MaterialTheme.typography.titleLarge, color = Bosque)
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
private fun Cuenta(s: AbastoState, vm: AbastoViewModel) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Mi cuenta", style = MaterialTheme.typography.headlineLarge, color = Bosque)
        Surface(shape = forma, color = Color.White) {
            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LineIcon("cuenta", Bosque, Modifier.size(42.dp))
                Column(Modifier.weight(1f)) { Text("Cliente registrado", fontWeight = FontWeight.SemiBold); Text(s.correo.orEmpty(), color = TextoSecundario) }
            }
        }
        Text("AbastoConecta · Plataforma de preventa B2B", color = TextoSecundario)
        Text("Entorno local de demostración", color = TextoSecundario)
        if (s.pendiente) Text("Resuelve la confirmación pendiente en el carrito antes de cerrar sesión.", color = MaterialTheme.colorScheme.error)
        Accion("Cerrar sesión", vm::logout, !s.busy && !s.pendiente)
    }
}
