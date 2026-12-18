package com.brsoftlutions.abastoconecta.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.brsoftlutions.abastoconecta.R
import com.brsoftlutions.abastoconecta.data.remote.ProductoDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale

// Las claves del inventario pueden variar entre instalaciones de PostgreSQL.
// 0..25 son productos ilustrados. 26..31 se reservan para las seis categorías.
private val marks = Regex("\\p{M}+")
internal fun normalizedText(value: String): String =
    Normalizer.normalize(value.trim(), Normalizer.Form.NFD).replace(marks, "").lowercase(Locale.ROOT)

internal fun productKey(p: ProductoDto) = listOf(p.nombre, p.marca, p.presentacion)
    .joinToString("|") { normalizedText(it) }

internal val productArtwork = mapOf(
    "agua natural|bonafont|botella 1 l" to 0,
    "refresco de limon|sprite|botella 600 ml" to 1,
    "refresco de naranja|fanta|botella 600 ml" to 2,
    "nectar de mango|jumex|envase 1 l" to 3,
    "leche deslactosada|lala|envase 1 l" to 4,
    "leche evaporada|carnation|lata 360 g" to 5,
    "leche condensada|la lechera|lata 387 g" to 6,
    "media crema|nestle|lata 225 g" to 7,
    "limpiador multiusos|fabuloso|botella 1 l" to 8,
    "cloro domestico|cloralex|botella 950 ml" to 9,
    "lavatrastes liquido|axion|botella 750 ml" to 10,
    "suavizante de telas|suavitel|botella 850 ml" to 11,
    "frijol negro|verde valle|bolsa 1 kg" to 12,
    "aceite vegetal|nutrioli|botella 850 ml" to 13,
    "espagueti|la moderna|bolsa 200 g" to 14,
    "atun en agua|dolores|lata 140 g" to 15,
    "papas saladas|sabritas|bolsa 45 g" to 16,
    "totopos sabor nacho|doritos|bolsa 58 g" to 17,
    "galletas de chocolate|oreo|paquete 114 g" to 18,
    "chocolate con cacahuate|snickers|barra 52 g" to 19,
    "galletas marias|gamesa|paquete 170 g" to 20,
    "jabon de tocador|dove|barra 90 g" to 21,
    "pasta dental|colgate|tubo 100 ml" to 22,
    "champu anticaspa|head & shoulders|botella 375 ml" to 23,
    "desodorante aerosol|rexona|envase 150 ml" to 24,
    "jabon antibacterial|escudo|barra 100 g" to 25,
)
internal val categoryArtwork = mapOf(
    "drink" to 26, "milk" to 27, "clean" to 28,
    "grain" to 29, "snack" to 30, "care" to 31
)

// Las cuatro referencias de Marca Demo usan las imágenes cuadradas V2.04.
internal fun demoImage(key: String): Int? = when (key) {
    "refresco de cola|marca demo|caja 12 piezas" -> R.drawable.demo_v204_cola
    "leche entera|marca demo|caja 12 litros" -> R.drawable.demo_v204_leche
    "detergente|marca demo|bolsa 1 kg" -> R.drawable.demo_v204_detergente
    "arroz|marca demo|bolsa 1 kg" -> R.drawable.demo_v204_arroz
    else -> null
}

// Cuando el servidor indica exactamente el hash de un recurso empaquetado,
// se evita una segunda descarga. Cualquier nueva URL conserva su prioridad.
internal fun demoMediaFile(key: String): String? = when (key) {
    "refresco de cola|marca demo|caja 12 piezas" -> "dde29c81d05bc3ec7cd9908d8aca2009ce0e4e41e74a38ab5aa82996a254cc84.webp"
    "leche entera|marca demo|caja 12 litros" -> "17cfa7f40b94d9cdf79c61d5e46a2d11e503e52302613f22fc482d00c019dc6e.webp"
    "detergente|marca demo|bolsa 1 kg" -> "60b7193f2baf26f01770dc7d9f0e2fe0aa266f97b70875b0fe504ff5cbbfc84b.webp"
    "arroz|marca demo|bolsa 1 kg" -> "baa747216f2c1bb7ae647a1530666de124f167da26fc4bfe003a5b1aeaf19dfe.webp"
    else -> null
}

// Dos hojas de 1254 px. Se decodifican una vez, fuera del hilo de interfaz.
// Solo se guardan bitmaps, sin referencias a la actividad ni a la sesión.
private object ArtworkCache {
    private val lock = Mutex()
    private val sheets = mutableMapOf<Int, ImageBitmap>()
    suspend fun sheet(resources: android.content.res.Resources, id: Int): ImageBitmap? =
        withContext(Dispatchers.IO) {
            lock.withLock {
                sheets[id] ?: BitmapFactory.decodeResource(resources, id)
                    ?.asImageBitmap()?.also { sheets[id] = it }
            }
        }
}

@Composable
internal fun ArtworkCell(index: Int, modifier: Modifier = Modifier) {
    if (index !in 0..31) return
    val id = if (index < 16) R.drawable.abasto_despensa else R.drawable.abasto_cuidado
    val resources = LocalContext.current.applicationContext.resources
    val sheet by produceState<ImageBitmap?>(initialValue = null, key1 = id) {
        value = null
        value = ArtworkCache.sheet(resources, id)
    }
    val image = sheet ?: return
    val col = index % 4
    val row = (index % 16) / 4
    val left = image.width * col / 4
    val top = image.height * row / 4
    val width = image.width * (col + 1) / 4 - left
    val height = image.height * (row + 1) / 4 - top
    Canvas(modifier) {
        val side = size.minDimension.toInt()
        if (side > 0) {
            drawImage(
                image = image,
                srcOffset = IntOffset(left, top),
                srcSize = IntSize(width, height),
                dstOffset = IntOffset(
                    ((size.width - side) / 2).toInt(),
                    ((size.height - side) / 2).toInt()
                ),
                dstSize = IntSize(side, side)
            )
        }
    }
}
