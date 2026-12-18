package com.brsoftlutions.abastoconecta.ui.screens

import com.brsoftlutions.abastoconecta.data.remote.ProductoDto
import com.brsoftlutions.abastoconecta.ui.viewmodel.AbastoState
import com.brsoftlutions.abastoconecta.ui.viewmodel.CargaHistorial
import org.junit.Assert.*
import org.junit.Test

class ComercioV205Test {
    private val soda = ProductoDto(32, 1, "Refresco de limón", "Sprite", "", "Botella 600 mL", "18.90", 36)

    @Test fun totalPorIdentificadorSinDuplicarProductos() {
        val s = AbastoState(productos = listOf(soda, soda), carrito = mapOf(soda.id to 3))
        assertEquals("56.70", cartTotal(s).toPlainString())
    }

    @Test fun mismasImagenesTrasRecrearLaBase() {
        val original = productArtwork.getValue(productKey(soda))
        val nuevo = soda.copy(id = 600, categoriaId = 80, marca = " SPRITE ", nombre = "REFRESCO DE LIMON")
        assertEquals(1, original)
        assertEquals(original, productArtwork.getValue(productKey(nuevo)))
    }

    @Test fun preservaLaPresentacionYLaMarca() {
        assertNull(productArtwork[productKey(soda.copy(presentacion = "Botella 2 L"))])
        assertNull(productArtwork[productKey(soda.copy(marca = "Otra"))])
    }

    @Test fun lasSeisCategoriasNoSeConfundenConProductos() {
        assertEquals((0..25).toSet(), productArtwork.values.toSet())
        assertEquals((26..31).toSet(), categoryArtwork.values.toSet())
        assertEquals(26, productArtwork.size)
        assertEquals(6, categoryArtwork.size)
    }

    @Test fun busquedaPorTerminosSinAcentos() {
        assertTrue(matchesSearch(soda, "  SPRITE  limon 600 "))
        assertTrue(matchesSearch(soda, "600 ml limón"))
        assertFalse(matchesSearch(soda, "limon 700"))
    }

    @Test fun unFalloNoEsUnHistorialVacio() {
        val s = AbastoState()
        assertFalse(s.historialConfirmado())
        assertFalse(s.copy(cargaHistorial = CargaHistorial.ACTUALIZANDO).historialConfirmado())
        assertFalse(s.copy(cargaHistorial = CargaHistorial.ERROR).historialConfirmado())
        assertTrue(s.copy(cargaHistorial = CargaHistorial.LISTO).historialConfirmado())
    }

    @Test fun productosYUnidadesSonDiferentes() {
        assertEquals("1 producto · 1 unidad", quantityLabel(1, 1))
        assertEquals("1 producto · 2 unidades", quantityLabel(1, 2))
        assertEquals("2 productos · 3 unidades", quantityLabel(2, 3))
    }

    @Test fun precioDeReferenciaPorPiezaLitroOKilo() {
        assertEquals("15.83", unitReference("189.90", "Caja 12 piezas")?.first?.toPlainString())
        assertEquals("24.13", unitReference("289.50", "Caja 12 litros")?.first?.toPlainString())
        assertEquals("31.50", unitReference("18.90", "Botella 600 mL")?.first?.toPlainString())
        assertEquals("54.50", unitReference("10.90", "Bolsa 200 g")?.first?.toPlainString())
        assertEquals("pieza", unitReference("189.90", "Caja 12 piezas")?.second)
    }

    @Test fun omitePreciosDeReferenciaAmbiguosOInnecesarios() {
        assertNull(unitReference("29.80", "Bolsa 1 kg"))
        assertNull(unitReference("9.00", "Bolsa 0 g"))
        assertNull(unitReference("10.50", "Caja surtida"))
        assertNull(unitReference("s/d", "Botella 600 mL"))
    }

    @Test fun cuatroRecursosDeDemostracion() {
        val keys = listOf(
            "refresco de cola|marca demo|caja 12 piezas",
            "leche entera|marca demo|caja 12 litros",
            "detergente|marca demo|bolsa 1 kg",
            "arroz|marca demo|bolsa 1 kg"
        )
        assertEquals(4, keys.mapNotNull { demoMediaFile(it) }.toSet().size)
        assertTrue(keys.none { it in productArtwork })
    }
}
