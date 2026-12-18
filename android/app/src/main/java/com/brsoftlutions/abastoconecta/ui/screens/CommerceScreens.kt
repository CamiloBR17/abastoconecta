package com.brsoftlutions.abastoconecta.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.brsoftlutions.abastoconecta.R
import kotlinx.coroutines.launch
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import com.brsoftlutions.abastoconecta.data.remote.ApiClient
import com.brsoftlutions.abastoconecta.data.remote.ProductoDto
import com.brsoftlutions.abastoconecta.ui.theme.*
import com.brsoftlutions.abastoconecta.ui.viewmodel.AbastoState
import com.brsoftlutions.abastoconecta.ui.viewmodel.AbastoViewModel
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

private val Paper = Color(0xFFF1F0E8)
private val Line = Color(0xFFE0E2D8)
private val Muted = Color(0xFF54635B)
private val Deep = Color(0xFF0C251F)
private val White = Color.White
private val Green = Color(0xFF306749)
private val Soft = Color(0xFFE9F0E2)
private val Round = RoundedCornerShape(20.dp)
internal fun quantityLabel(products: Int, units: Int): String {
    val types = if (products == 1) "1 producto" else "$products productos"
    val amount = if (units == 1) "1 unidad" else "$units unidades"
    return "$types · $amount"
}

// Es un dato comparativo. El carrito siempre usa el precio de la presentación completa.
private val packAmount = Regex("""(?:^|\s)(\d+(?:[.,]\d+)?)\s*(piezas?|litros?|ml|l|g|kg)$""")
internal fun unitReference(price: String, pack: String): Pair<BigDecimal, String>? {
    val match = packAmount.find(normalizedText(pack)) ?: return null
    val priceValue = price.toBigDecimalOrNull() ?: return null
    val amount = match.groupValues[1].replace(',', '.').toBigDecimalOrNull() ?: return null
    if (priceValue.signum() < 0 || amount.signum() <= 0) return null
    val unit = match.groupValues[2]
    val label = when (unit) {
        "pieza", "piezas" -> "pieza"
        "l", "ml", "litro", "litros" -> "litro"
        "g", "kg" -> "kg"
        else -> return null
    }
    val quantity = if (unit == "ml" || unit == "g") amount.movePointLeft(3) else amount
    if (quantity.compareTo(BigDecimal.ONE) == 0) return null
    return priceValue.divide(quantity, 2, RoundingMode.HALF_UP) to label
}

private fun money(v: String) = money(v.toBigDecimalOrNull() ?: BigDecimal.ZERO)
private fun money(v: BigDecimal) = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(v)
private fun subtotal(p: ProductoDto, qty: Int) = (p.precio.toBigDecimalOrNull() ?: BigDecimal.ZERO).multiply(BigDecimal.valueOf(qty.toLong()))
internal fun cartTotal(s: AbastoState) = s.carrito.entries.fold(BigDecimal.ZERO) { t, (id, qty) -> t + (s.productos.firstOrNull { it.id == id }?.let { subtotal(it, qty) } ?: BigDecimal.ZERO) }
private fun norm(v: String) = normalizedText(v)

internal fun matchesSearch(p: ProductoDto, query: String): Boolean {
    val terms = normalizedText(query).split(' ').filter { it.isNotEmpty() }
    val label = normalizedText("${p.nombre} ${p.marca} ${p.presentacion}")
    return terms.all { term -> label.contains(term) }
}

private fun categoryKind(name: String): String = when {
    norm(name).contains("bebida") || norm(name).contains("refresco") -> "drink"
    norm(name).contains("lacteo") -> "milk"
    norm(name).contains("limpieza") -> "clean"
    norm(name).contains("abarrote") -> "grain"
    norm(name).contains("botana") -> "snack"
    norm(name).contains("higiene") -> "care"
    else -> "all"
}
private fun categoryColor(kind: String) = when(kind) {
    "drink" -> Color(0xFFE6EEDB)
    "milk" -> Color(0xFFE2E9F4)
    "clean" -> Color(0xFFDCEDE7)
    "grain" -> Color(0xFFF2E6D2)
    "snack" -> Color(0xFFF3E1D6)
    "care" -> Color(0xFFEDE3EC)
    else -> Soft
}

// Original vector pictograms; no icon fonts or network dependencies.
@Composable
private fun Glyph(kind: String, tint: Color = Bosque, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height; val sw = w * .065f
        fun pt(x:Float,y:Float) = Offset(x*w,y*h)
        fun l(a:Float,b:Float,c:Float,d:Float) = drawLine(tint,pt(a,b),pt(c,d),sw,StrokeCap.Round)
        fun r(x:Float,y:Float,ww:Float,hh:Float,rr:Float=.07f) = drawRoundRect(tint,pt(x,y),Size(ww*w,hh*h),CornerRadius(rr*w),style=Stroke(sw))
        fun c(x:Float,y:Float,rad:Float) = drawCircle(tint,rad*w,pt(x,y),style=Stroke(sw))
        fun poly(vararg a:Pair<Float,Float>) {
            val path=Path().apply { moveTo(a[0].first*w,a[0].second*h); a.drop(1).forEach { lineTo(it.first*w,it.second*h) }; close() }
            drawPath(path,tint,style=Stroke(sw,cap=StrokeCap.Round))
        }
        when(kind) {
            "search" -> { c(.42f,.42f,.27f); l(.63f,.63f,.86f,.86f) }
            "plus" -> { l(.5f,.22f,.5f,.78f); l(.22f,.5f,.78f,.5f) }
            "minus" -> l(.22f,.5f,.78f,.5f)
            "arrow" -> { l(.14f,.5f,.83f,.5f); l(.59f,.25f,.84f,.5f); l(.59f,.75f,.84f,.5f) }
            "check" -> { l(.2f,.51f,.43f,.74f); l(.43f,.74f,.82f,.26f) }
            "cart" -> { l(.06f,.15f,.22f,.15f); poly(.22f to .15f,.87f to .29f,.75f to .66f,.32f to .66f); c(.36f,.83f,.07f); c(.73f,.83f,.07f) }
            "all" -> { for(x in listOf(.15f,.56f)) for(y in listOf(.15f,.56f)) r(x,y,.29f,.29f) }
            "drink" -> { poly(.39f to .12f,.61f to .12f,.61f to .30f,.74f to .42f,.74f to .89f,.26f to .89f,.26f to .42f,.39f to .30f); l(.27f,.53f,.73f,.53f); l(.27f,.72f,.73f,.72f) }
            "milk" -> { poly(.23f to .38f,.39f to .13f,.65f to .13f,.78f to .38f,.78f to .88f,.23f to .88f); l(.23f,.38f,.78f,.38f); l(.56f,.38f,.56f,.88f) }
            "clean" -> { poly(.36f to .38f,.68f to .38f,.78f to .56f,.78f to .89f,.23f to .89f,.23f to .56f); r(.40f,.23f,.24f,.14f); l(.36f,.14f,.79f,.14f); l(.79f,.14f,.79f,.26f) }
            "grain" -> { poly(.29f to .16f,.71f to .16f,.80f to .83f,.20f to .83f); l(.31f,.29f,.69f,.29f); l(.50f,.45f,.50f,.72f); l(.36f,.45f,.5f,.56f); l(.64f,.51f,.5f,.63f) }
            "snack" -> { poly(.23f to .13f,.77f to .13f,.84f to .85f,.16f to .85f); l(.23f,.26f,.77f,.26f); l(.18f,.73f,.82f,.73f); c(.50f,.5f,.15f) }
            "care" -> { r(.28f,.34f,.44f,.52f); r(.40f,.18f,.20f,.15f); l(.50f,.18f,.50f,.08f); l(.50f,.08f,.76f,.08f); l(.40f,.58f,.60f,.58f) }
            else -> { poly(.5f to .08f,.91f to .3f,.91f to .74f,.5f to .95f,.09f to .74f,.09f to .3f); l(.09f,.3f,.5f,.51f); l(.91f,.3f,.5f,.51f); l(.5f,.51f,.5f,.95f) }
        }
    }
}

@Composable
internal fun CommerceBrand(modifier: Modifier = Modifier, inverted: Boolean = false) {
    val ink = if(inverted) White else Deep
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(if(inverted) Lima else Deep)) {
            val w = size.width; val h = size.height; val fg = if(inverted) Deep else Lima
            fun shape(vararg p: Pair<Float,Float>) { drawPath(Path().apply { moveTo(p[0].first*w,p[0].second*h); p.drop(1).forEach { lineTo(it.first*w,it.second*h) }; close() },fg) }
            shape(.17f to .47f,.43f to .2f,.66f to .2f,.40f to .47f,.66f to .74f,.43f to .74f)
            shape(.48f to .47f,.72f to .23f,.84f to .35f,.72f to .47f,.84f to .59f,.72f to .71f)
        }
        Column {
            Text("abastoconecta", color = ink, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("SUMINISTRO COMERCIAL", color = if(inverted) Lima else Muted, style = MaterialTheme.typography.labelSmall, maxLines=1)
        }
    }
}

// Artwork composed from the original, credited Marca Demo illustrations.
@Composable
private fun EditorialArt(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color(0xFF244D3D), size.minDimension * .49f)
            drawCircle(Color(0xFF648A58), size.minDimension * .39f, style = Stroke(1.dp.toPx()))
        }
        Surface(Modifier.align(Alignment.TopEnd).padding(top=8.dp,end=4.dp).size(76.dp),shape=RoundedCornerShape(18.dp),color=White) {
            Image(painterResource(R.drawable.abasto_editorial_leche),null,Modifier.fillMaxSize().padding(3.dp),contentScale=ContentScale.Fit)
        }
        Surface(Modifier.align(Alignment.BottomStart).padding(start=3.dp,bottom=9.dp).size(94.dp),shape=RoundedCornerShape(20.dp),color=White,shadowElevation=3.dp) {
            Image(painterResource(R.drawable.abasto_editorial_cola),null,Modifier.fillMaxSize().padding(3.dp),contentScale=ContentScale.Fit)
        }
        Surface(Modifier.align(Alignment.BottomEnd).padding(end=5.dp,bottom=1.dp).size(52.dp),shape=RoundedCornerShape(14.dp),color=White,shadowElevation=2.dp) {
            Image(painterResource(R.drawable.abasto_editorial_arroz),null,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
        }
    }
}

@Composable
private fun EditorialHero(count: Int, onBrowse: () -> Unit) {
    Surface(color = Deep, shape = RoundedCornerShape(22.dp)) {
        Box(
            Modifier.fillMaxWidth().clickable(
                role = Role.Button, onClickLabel = "Ver catálogo", onClick = onBrowse
            )
        ) {
            AsyncImage(
                model = R.drawable.abasto_portada,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.CenterEnd,
                modifier = Modifier.matchParentSize()
            )
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                0f to Deep, 0.39f to Deep.copy(alpha = 0.93f),
                0.61f to Deep.copy(alpha = 0.1f), 1f to Color.Transparent
            )))
            Column(
                modifier = Modifier.fillMaxWidth(0.55f).padding(start = 17.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Arma tu pedido", style = MaterialTheme.typography.headlineMedium, color = White)
                Text("$count productos", style = MaterialTheme.typography.bodyMedium, color = White)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ver catálogo", color = Lima, style = MaterialTheme.typography.labelLarge)
                    Glyph("arrow", Lima, Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun CatalogSkeleton() {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        repeat(2) {
            Surface(Modifier.weight(1f),shape=Round,color=White) {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(Soft))
                    Box(Modifier.fillMaxWidth(.75f).height(15.dp).clip(RoundedCornerShape(5.dp)).background(Line))
                    Box(Modifier.fillMaxWidth(.55f).height(12.dp).clip(RoundedCornerShape(5.dp)).background(Line))
                    Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(13.dp)).background(Soft))
                }
            }
        }
    }
}

@Composable
private fun Primary(label: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), accent: Boolean = false) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min=52.dp), shape = RoundedCornerShape(15.dp), colors=ButtonDefaults.buttonColors(containerColor=if(accent) Lima else Deep,contentColor=if(accent) Deep else White)) {
        Text(label, style=MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun Login(s: AbastoState, vm: AbastoViewModel) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    Scaffold(containerColor=Paper) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState())) {
            Column(Modifier.fillMaxWidth().background(Deep).padding(horizontal=24.dp,vertical=24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
                CommerceBrand(inverted=true)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                        Text("COMPRA B2B",color=Lima,style=MaterialTheme.typography.labelMedium)
                        Text("Abastece mejor.\nLlega más lejos.",color=White,style=MaterialTheme.typography.headlineLarge)
                        Text("Todo para tu comercio, en un solo lugar.",color=Color(0xFFD9E5D9),style=MaterialTheme.typography.bodyMedium)
                    }
                    EditorialArt(Modifier.width(128.dp).height(156.dp))
                }
            }
            Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Text("Accede a tu negocio",color=Deep,style=MaterialTheme.typography.headlineMedium)
                Text("Inicia sesión para consultar existencias y gestionar tus pedidos.",color=Muted,style=MaterialTheme.typography.bodyMedium)
                AnimatedVisibility(s.mensaje!=null) {
                    Surface(color=if(s.error) MaterialTheme.colorScheme.errorContainer else Soft,shape=RoundedCornerShape(12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(s.mensaje.orEmpty(),Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                            TextButton(onClick=vm::limpiarMensaje){Text("Cerrar")}
                        }
                    }
                }
                Text("Correo electrónico",style=MaterialTheme.typography.labelLarge,color=Deep)
                OutlinedTextField(email,{email=it},modifier=Modifier.fillMaxWidth(),placeholder={Text("nombre@comercio.mx")},singleLine=true,shape=RoundedCornerShape(14.dp),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),enabled=!s.busy)
                Text("Contraseña",style=MaterialTheme.typography.labelLarge,color=Deep)
                OutlinedTextField(password,{password=it},modifier=Modifier.fillMaxWidth(),placeholder={Text("Tu contraseña")},singleLine=true,shape=RoundedCornerShape(14.dp),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),visualTransformation=if(show) VisualTransformation.None else PasswordVisualTransformation(),trailingIcon={TextButton(onClick={show=!show}){Text(if(show) "Ocultar" else "Ver")}},enabled=!s.busy)
                Primary(if(s.busy) "Iniciando sesión…" else "Entrar a AbastoConecta",{vm.login(email,password)},!s.busy)
                if(s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Acceso para clientes registrados · Demostración local",color=Muted,style=MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ProductImage(p: ProductoDto, kind: String, modifier: Modifier) {
    val key = remember(p.nombre, p.marca, p.presentacion) { productKey(p) }
    val local = demoImage(key)
    val illustration = productArtwork[key]
    val remote = p.imagenUrl.orEmpty().trim().let {
        if (it.startsWith("/")) ApiClient.BASE_URL.trimEnd('/') + it else it
    }
    val context = LocalContext.current
    var failed by remember(key, remote) { mutableStateOf(false) }
    val sameArtwork = local != null && remote.substringAfterLast('/') == demoMediaFile(key)
    val source: Any? = if (remote.isNotEmpty() && !failed && !sameArtwork) remote else local
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(White),
        contentAlignment = Alignment.Center
    ) {
        if (source != null) {
            val request = remember(context, source) {
                ImageRequest.Builder(context).data(source).crossfade(160).build()
            }
            AsyncImage(
                model = request,
                contentDescription = p.nombre,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                onError = { if (source is String) failed = true }
            )
        } else if (illustration != null) {
            ArtworkCell(
                illustration,
                Modifier.fillMaxSize().padding(4.dp).semanticsDescription("Ilustración de " + p.nombre)
            )
        } else {
            // Los artículos nuevos nunca heredan ilustraciones de otro SKU.
            Box(
                Modifier.fillMaxSize().background(categoryColor(kind)),
                contentAlignment = Alignment.Center
            ) { Glyph(kind, Bosque, Modifier.size(36.dp)) }
        }
    }
}

@Composable
private fun CategoryTile(name: String, kind: String, selected: Boolean, onClick: () -> Unit) {
    val edge by animateColorAsState(if (selected) Deep else Line, label = "borde de categoría")
    val cell = categoryArtwork[kind]
    Column(
        Modifier.width(86.dp).clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick).padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            modifier = Modifier.size(66.dp),
            shape = RoundedCornerShape(18.dp),
            color = if (cell == null && selected) Deep else White,
            border = BorderStroke(if (selected) 2.dp else 1.dp, edge)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (cell != null) ArtworkCell(cell, Modifier.size(52.dp))
                else Glyph(kind, if (selected) Lima else Deep, Modifier.size(29.dp))
            }
        }
        Text(
            name, style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Deep else Muted, maxLines = 2, minLines = 2,
            overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun Stepper(qty: Int, minus: () -> Unit, plus: () -> Unit, enabled: Boolean, canAdd: Boolean, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    Surface(modifier=modifier,shape=RoundedCornerShape(13.dp),color=Soft) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            IconButton(onClick={ haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); minus() },enabled=enabled && qty>0,modifier=Modifier.size(48.dp)) { IconGlyph("minus", "Quitar una unidad", enabled && qty>0) }
            AnimatedContent(targetState=qty,label="cantidad") { value ->
                Text(value.toString(),style=MaterialTheme.typography.titleMedium,color=Deep)
            }
            IconButton(onClick={ haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); plus() },enabled=enabled && canAdd,modifier=Modifier.size(48.dp)) { IconGlyph("plus", "Agregar una unidad", enabled && canAdd) }
        }
    }
}

@Composable
private fun IconGlyph(kind:String, label:String, enabled:Boolean=true) {
    Glyph(kind,if(enabled) Deep else Muted.copy(alpha=.45f),Modifier.size(22.dp).semanticsDescription(label))
}

private fun Modifier.semanticsDescription(label:String):Modifier = this.semantics { contentDescription = label }

@Composable
private fun ProductTile(p: ProductoDto, kind: String, qty: Int, enabled: Boolean, open: () -> Unit, add: () -> Unit, remove: () -> Unit, favorito: Boolean, alternar: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Surface(shape=Round,color=White,border=BorderStroke(1.dp,Line)) {
        Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth().clickable(enabled=enabled,onClick=open),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Box {
                    ProductImage(p,kind,Modifier.fillMaxWidth().aspectRatio(1f))
                    if(p.stock==0) Surface(Modifier.align(Alignment.TopStart),color=MaterialTheme.colorScheme.errorContainer,shape=RoundedCornerShape(8.dp)){Text("Agotado",Modifier.padding(6.dp),style=MaterialTheme.typography.labelSmall)}
                }
                Text(p.marca.uppercase(Locale.ROOT),color=Muted,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(p.nombre,color=Deep,style=MaterialTheme.typography.titleMedium,maxLines=2,minLines=2,overflow=TextOverflow.Ellipsis)
                Text(p.presentacion,color=Muted,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(money(p.precio),color=Deep,style=MaterialTheme.typography.headlineSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(if(p.stock>0) Green else MaterialTheme.colorScheme.error))
                    Text(if(p.stock>0) "${p.stock} disponibles" else "Sin existencias",color=if(p.stock>0) Green else MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelSmall,maxLines=1)
                }
            }
            TextButton(onClick=alternar, enabled=enabled) { Text(if(favorito) "♥ Guardado" else "♡ Guardar") }
            Box(Modifier.fillMaxWidth().animateContentSize()) {
                if(qty>0) Stepper(qty,remove,add,enabled,qty<p.stock,Modifier.fillMaxWidth())
                else Primary(if(p.stock>0) "Agregar" else "Agotado",{haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);add()},enabled && p.stock>0,accent=true)
            }
        }
    }
}

@Composable
internal fun Catalogo(s: AbastoState, vm: AbastoViewModel, abrir: (Int)->Unit, abrirCarrito: ()->Unit) {
    var soloFavoritos by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<Int?>(null) }
    var sort by rememberSaveable { mutableStateOf("Relevancia") }
    var menu by remember { mutableStateOf(false) }
    val grid=rememberLazyGridState()
    val query=norm(search.trim())
    val filtered=remember(s.productos,category,query,sort,soloFavoritos,s.favoritos) {
        val list=s.productos.filter{ (category==null || it.categoriaId==category) && matchesSearch(it,query) && (!soloFavoritos || it.id in s.favoritos) }
        when(sort){"Menor precio"->list.sortedBy{it.precio.toBigDecimalOrNull() ?: BigDecimal.ZERO};"Mayor precio"->list.sortedByDescending{it.precio.toBigDecimalOrNull() ?: BigDecimal.ZERO};"Mayor stock"->list.sortedByDescending{it.stock};else->list}
    }
    val kinds=remember(s.categorias){s.categorias.associate{it.id to categoryKind(it.nombre)}}
    val home = query.isEmpty() && category == null && !soloFavoritos
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    // Conservar el desplazamiento al volver de una ficha con los mismos filtros.
    val criteria = "$category|$sort|$query|$soloFavoritos"
    var lastCriteria by rememberSaveable { mutableStateOf(criteria) }
    LaunchedEffect(criteria) {
        if (criteria != lastCriteria) {
            lastCriteria = criteria
            grid.scrollToItem(0)
        }
    }
    Column(Modifier.fillMaxSize().background(Paper)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it; if (it.isNotBlank()) category = null },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Busca producto, marca o tamaño") },
            leadingIcon = { Glyph("search", Muted) },
            trailingIcon = {
                if (search.isNotEmpty()) TextButton(onClick = { search = ""; focus.clearFocus() }) {
                    Text("Borrar")
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            singleLine = true, shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = White, unfocusedContainerColor = White, unfocusedBorderColor = Line
            )
        )
        TextButton(onClick={soloFavoritos=!soloFavoritos; category=null; search=""},modifier=Modifier.padding(horizontal=16.dp)){Text(if(soloFavoritos) "Ver todos los productos" else "Mis favoritos (${s.favoritos.size})")}
        LazyVerticalGrid(columns=GridCells.Adaptive(150.dp),state=grid,modifier=Modifier.weight(1f),contentPadding=PaddingValues(start=16.dp,end=16.dp,bottom=18.dp,top=4.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(home && s.productos.isNotEmpty()) item(span={GridItemSpan(maxLineSpan)}) {
                EditorialHero(s.productos.size) {
                    focus.clearFocus()
                    scope.launch { grid.animateScrollToItem(2) }
                }
            }
            item(span={GridItemSpan(maxLineSpan)}) {
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                        Text("Categorías",style=MaterialTheme.typography.titleLarge,color=Deep,modifier=Modifier.weight(1f))
                        if (category != null || query.isNotEmpty()) {
                            TextButton(onClick = { category = null; search = ""; focus.clearFocus() }) {
                                Text("Ver todo", color = Green)
                            }
                        }
                    }
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                        item { CategoryTile("Todos","all",category==null){category=null;search="";focus.clearFocus()} }
                        items(s.categorias,key={it.id}){c->CategoryTile(c.nombre,kinds[c.id] ?: "all",category==c.id){category=c.id;search="";focus.clearFocus()}}
                    }
                }
            }
            item(span={GridItemSpan(maxLineSpan)}) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if(query.isNotEmpty()) "Resultados" else s.categorias.firstOrNull{it.id==category}?.nombre ?: "Todos los productos",style=MaterialTheme.typography.titleLarge,color=Deep)
                        Text(if(filtered.size==1) "1 producto" else "${filtered.size} productos",color=Muted,style=MaterialTheme.typography.bodySmall)
                    }
                    Box {
                        TextButton(onClick={menu=true}){Text(if(sort == "Relevancia") "Ordenar ▾" else "$sort ▾",color=Deep)}
                        DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                            listOf("Relevancia","Menor precio","Mayor precio","Mayor stock").forEach{v->DropdownMenuItem(text={Text(if(v==sort) "✓ $v" else v)},onClick={sort=v;menu=false})}
                        }
                    }
                }
            }
            if(filtered.isEmpty()) item(span={GridItemSpan(maxLineSpan)}) {
                Column(Modifier.fillMaxWidth().padding(vertical=30.dp,horizontal=12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    if(s.busy) { CatalogSkeleton(); Text("Consultando catálogo…",color=Muted,style=MaterialTheme.typography.bodySmall) }
                    else {
                        Glyph("search",Muted,Modifier.size(42.dp))
                        Text(if(s.error && s.productos.isEmpty()) "No pudimos cargar el catálogo" else "No encontramos productos",style=MaterialTheme.typography.titleLarge,color=Deep)
                        Text("Prueba otro término o vuelve a consultar el catálogo.",color=Muted,style=MaterialTheme.typography.bodyMedium)
                        Primary(if(query.isNotEmpty()||category!=null||soloFavoritos) "Ver todos los productos" else "Actualizar catálogo",{if(query.isNotEmpty()||category!=null||soloFavoritos){search="";category=null;soloFavoritos=false}else vm.catalogo()})
                    }
                }
            } else items(filtered,key={it.id}){p->
                ProductTile(p,kinds[p.categoriaId] ?: "all",s.carrito[p.id] ?: 0,!s.busy&&!s.pendiente,{abrir(p.id)},{vm.cantidad(p.id,1)},{vm.cantidad(p.id,-1)},p.id in s.favoritos,{vm.alternarFavorito(p.id)})
            }
        }
        AnimatedVisibility(s.carrito.isNotEmpty()) {
            Surface(color=Deep,shape=RoundedCornerShape(19.dp),modifier=Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp).clickable(enabled=!s.busy,onClick=abrirCarrito)) {
                Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Glyph("cart",Lima,Modifier.size(28.dp))
                    Column(Modifier.weight(1f)) { Text(if(s.carrito.values.sum()==1) "1 unidad en carrito" else "${s.carrito.values.sum()} unidades en carrito",color=White,style=MaterialTheme.typography.labelLarge);Text("Ver carrito",color=Lima,style=MaterialTheme.typography.labelSmall) }
                    AnimatedContent(targetState=money(cartTotal(s)),label="total carrito") { value -> Text(value,color=White,style=MaterialTheme.typography.titleMedium) }
                    Glyph("arrow",Lima,Modifier.size(21.dp))
                }
            }
        }
    }
}

@Composable
internal fun DetalleProducto(s: AbastoState,id:Int,vm:AbastoViewModel,carrito:()->Unit) {
    val p=s.detalleProducto?.takeIf{it.id==id} ?: s.productos.firstOrNull{it.id==id}
    if(p==null){Column(Modifier.fillMaxSize().padding(24.dp)){if(s.busy)CircularProgressIndicator() else Text("Producto no disponible")};return}
    val qty=s.carrito[p.id] ?: 0
    val category=s.categorias.firstOrNull{it.id==p.categoriaId}?.nombre.orEmpty()
    Column(Modifier.fillMaxSize().background(Paper)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            val smallArt = p.imagenUrl.isNullOrBlank() && demoImage(productKey(p)) == null
            if (smallArt) {
                Surface(color = White, shape = Round) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ProductImage(p, categoryKind(category), Modifier.size(112.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(category.uppercase(Locale.ROOT), color = Green, style = MaterialTheme.typography.labelSmall)
                            Text(p.nombre, color = Deep, style = MaterialTheme.typography.titleLarge)
                            Text(p.marca, color = Muted, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ProductImage(
                        p, categoryKind(category),
                        Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f)
                    )
                }
                Text(category.uppercase(Locale.ROOT), color = Green, style = MaterialTheme.typography.labelMedium)
                Text(p.nombre, color = Deep, style = MaterialTheme.typography.headlineLarge)
                Text(p.marca, color = Muted, style = MaterialTheme.typography.bodyLarge)
            }
            Text("Imagen de referencia. El empaque puede variar.", style = MaterialTheme.typography.bodySmall, color = Muted)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(p.presentacion, style = MaterialTheme.typography.bodyMedium, color = Muted)
                Text(money(p.precio), color = Deep, style = MaterialTheme.typography.displaySmall)
                unitReference(p.precio, p.presentacion)?.let { (value, label) ->
                    Text("≈ " + money(value) + " por " + label, color = Green, style = MaterialTheme.typography.titleSmall)
                }
            }
            Surface(color=White,shape=Round,border=BorderStroke(1.dp,Line)) {
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text("Información del producto",style=MaterialTheme.typography.titleMedium,color=Deep)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Existencias",color=Muted);Text("${p.stock} unidades",color=if(p.stock>0) Green else MaterialTheme.colorScheme.error)}
                    HorizontalDivider(color=Line)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Moneda",color=Muted);Text("MXN",color=Deep)}
                }
            }
        }
        Surface(color=White,shadowElevation=5.dp) {
            Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)){Text("Cantidad en carrito",style=MaterialTheme.typography.labelMedium,color=Muted);Text(money(subtotal(p,qty)),style=MaterialTheme.typography.titleLarge,color=Deep)}
                    Stepper(qty,{vm.cantidad(id,-1)},{vm.cantidad(id,1)},!s.busy&&!s.pendiente,qty<p.stock,Modifier.width(144.dp))
                }
                Primary(if(qty==0) "Agregar al carrito" else "Ver carrito · $qty",{if(qty==0)vm.cantidad(id,1) else carrito()},!s.busy && (qty>0 || (!s.pendiente && p.stock>0)),accent=true)
            }
        }
    }
}

@Composable
internal fun Carrito(s: AbastoState,vm:AbastoViewModel,historial:()->Unit,catalogo:()->Unit) {
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Paper).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Tu pedido",style=MaterialTheme.typography.headlineLarge,color=Deep)
        Text(quantityLabel(s.carrito.size, s.carrito.values.sum()), style=MaterialTheme.typography.bodyMedium, color=Muted)
        if(s.pendiente) Surface(color=MaterialTheme.colorScheme.errorContainer,shape=Round){Text("Confirmación pendiente. Reintenta el mismo pedido; las cantidades permanecen bloqueadas para evitar duplicados.",Modifier.padding(14.dp),color=MaterialTheme.colorScheme.onErrorContainer,style=MaterialTheme.typography.bodyMedium)}
        if(s.carrito.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp,Alignment.CenterVertically)) {
                Box(Modifier.size(96.dp).clip(CircleShape).background(Soft),contentAlignment=Alignment.Center){Glyph("cart",Deep,Modifier.size(46.dp))}
                Text("Tu carrito está vacío",style=MaterialTheme.typography.headlineMedium,color=Deep)
                Text("Agrega productos desde Inicio para preparar tu pedido.",style=MaterialTheme.typography.bodyMedium,color=Muted)
                Primary("Explorar catálogo",catalogo,!s.busy,accent=true)
                TextButton(onClick=historial,enabled=!s.busy){Text("Consultar mis pedidos")}
            }
        } else {
            LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                items(s.carrito.entries.toList(),key={it.key}){(id,qty)->
                    val p=s.productos.firstOrNull{it.id==id}
                    val kind=categoryKind(s.categorias.firstOrNull{it.id==p?.categoriaId}?.nombre.orEmpty())
                    Surface(shape=Round,color=White,border=BorderStroke(1.dp,Line)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                if(p!=null) ProductImage(p,kind,Modifier.size(80.dp))
                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                    Text(p?.nombre ?: "Producto #$id",color=Deep,style=MaterialTheme.typography.titleMedium)
                                    Text(p?.presentacion.orEmpty(),color=Muted,style=MaterialTheme.typography.bodySmall)
                                    Text(p?.let{money(it.precio)} ?: "Precio por consultar",color=Muted,style=MaterialTheme.typography.bodySmall)
                                }
                            }
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Stepper(qty,{vm.cantidad(id,-1)},{vm.cantidad(id,1)},!s.busy&&!s.pendiente,p!=null&&qty<p.stock,Modifier.width(144.dp))
                                Spacer(Modifier.weight(1f));Text(p?.let{money(subtotal(it,qty))} ?: "—",color=Deep,style=MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
            Surface(color=Deep,shape=RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Resumen del pedido",color=White,style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f));Text("MXN",color=Lima,style=MaterialTheme.typography.labelSmall)}
                    HorizontalDivider(color=Color(0xFF416257))
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Total estimado",color=White,modifier=Modifier.weight(1f));Text(money(cartTotal(s)),color=White,style=MaterialTheme.typography.headlineMedium)}
                    Text("Precio y existencias se verifican al confirmar.",color=Color(0xFFDCE8DF),style=MaterialTheme.typography.bodySmall)
                    Primary(if(s.pendiente) "Reintentar confirmación" else "Confirmar pedido",{confirm=true},!s.busy,accent=true)
                }
            }
            TextButton(onClick=historial,enabled=!s.busy,modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Consultar mis pedidos")}
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Confirmar pedido")},text={Column(Modifier.verticalScroll(rememberScrollState())) { s.carrito.forEach { (id, qty) -> val p=s.productos.firstOrNull { it.id==id }; Text("$qty × ${p?.nombre ?: "Producto #$id"}: ${p?.let { money(subtotal(it,qty)) } ?: "—"}") }; Text("Total estimado: ${money(cartTotal(s))}"); Text("El servidor verificará precio y existencias.") }},confirmButton={TextButton(onClick={confirm=false;vm.confirmar()}){Text("Confirmar")}},dismissButton={TextButton(onClick={confirm=false}){Text("Volver")}})
}
