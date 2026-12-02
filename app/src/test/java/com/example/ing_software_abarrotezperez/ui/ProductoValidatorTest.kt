package com.example.ing_software_abarrotezperez.ui

import com.example.ing_software_abarrotezperez.ui.ProductoValidator.Campo
import com.example.ing_software_abarrotezperez.ui.ProductoValidator.ResultadoFecha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProductoValidatorTest {

    private val hoy = LocalDate.of(2026, 12, 2)

    @Test
    fun caducidad_rechazaVacia() {
        assertEquals(ResultadoFecha.Vacia, ProductoValidator.validarFechaCaducidad("   ", hoy))
    }

    @Test
    fun caducidad_rechazaFormatoInvalidoYFechaInexistente() {
        assertEquals(ResultadoFecha.FormatoInvalido, ProductoValidator.validarFechaCaducidad("12/05", hoy))
        assertEquals(ResultadoFecha.FormatoInvalido, ProductoValidator.validarFechaCaducidad("31/02/27", hoy))
        assertEquals(ResultadoFecha.FormatoInvalido, ProductoValidator.validarFechaCaducidad("29/02/27", hoy))
        assertEquals(ResultadoFecha.FormatoInvalido, ProductoValidator.validarFechaCaducidad("00/12/26", hoy))
        assertEquals(ResultadoFecha.FormatoInvalido, ProductoValidator.validarFechaCaducidad("15/13/26", hoy))
    }

    @Test
    fun caducidad_rechazaFechaPasadaYHoy() {
        assertEquals(ResultadoFecha.NoPosteriorAHoy, ProductoValidator.validarFechaCaducidad("01/12/26", hoy))
        assertEquals(ResultadoFecha.NoPosteriorAHoy, ProductoValidator.validarFechaCaducidad("02/12/26", hoy))
        assertEquals(ResultadoFecha.NoPosteriorAHoy, ProductoValidator.validarFechaCaducidad("15/05/25", hoy))
    }

    @Test
    fun caducidad_aceptaFechaEstrictamentePosterior() {
        val resManana = ProductoValidator.validarFechaCaducidad("03/12/26", hoy)
        assertTrue(resManana is ResultadoFecha.Valida)
        assertEquals(LocalDate.of(2026, 12, 3), (resManana as ResultadoFecha.Valida).fecha)

        val resBisiesto = ProductoValidator.validarFechaCaducidad("29/02/28", hoy)
        assertTrue(resBisiesto is ResultadoFecha.Valida)
        assertEquals(LocalDate.of(2028, 2, 29), (resBisiesto as ResultadoFecha.Valida).fecha)
    }

    @Test
    fun formulario_bloqueaPerecederoConFechaPasadaOHoy() {
        val errPasada = ProductoValidator.validarFormularioProducto(
            codigo = "750123",
            esPerecedero = true,
            nombre = "Leche entera",
            stockTexto = "5",
            caducidadTexto = "01/12/26",
            precioCompraTexto = "18.00",
            precioVentaTexto = "24.00",
            hoy = hoy
        )
        assertNotNull(errPasada)
        assertEquals(Campo.CADUCIDAD, errPasada?.campo)

        val errHoy = ProductoValidator.validarFormularioProducto(
            codigo = "750123",
            esPerecedero = true,
            nombre = "Leche entera",
            stockTexto = "5",
            caducidadTexto = "02/12/26",
            precioCompraTexto = "18.00",
            precioVentaTexto = "24.00",
            hoy = hoy
        )
        assertNotNull(errHoy)
        assertEquals(Campo.CADUCIDAD, errHoy?.campo)
    }

    @Test
    fun formulario_aceptaNoPerecederoSinCaducidad() {
        val err = ProductoValidator.validarFormularioProducto(
            codigo = "750123",
            esPerecedero = false,
            nombre = "Escoba",
            stockTexto = "10",
            caducidadTexto = "",
            precioCompraTexto = "35.00",
            precioVentaTexto = "50.00",
            hoy = hoy
        )
        assertNull(err)
    }

    @Test
    fun formulario_rechazaCamposObligatoriosYValoresNoPositivos() {
        assertEquals(
            Campo.CODIGO,
            ProductoValidator.validarFormularioProducto("", true, "Pan", "5", "10/12/26", "10", "15", hoy)?.campo
        )
        assertEquals(
            Campo.TIPO,
            ProductoValidator.validarFormularioProducto("123", null, "Pan", "5", "10/12/26", "10", "15", hoy)?.campo
        )
        assertEquals(
            Campo.NOMBRE,
            ProductoValidator.validarFormularioProducto("123", true, "   ", "5", "10/12/26", "10", "15", hoy)?.campo
        )
        assertEquals(
            Campo.STOCK,
            ProductoValidator.validarFormularioProducto("123", true, "Pan", "", "10/12/26", "10", "15", hoy)?.campo
        )
        assertEquals(
            Campo.STOCK,
            ProductoValidator.validarFormularioProducto("123", true, "Pan", "0", "10/12/26", "10", "15", hoy)?.campo
        )
        assertEquals(
            Campo.STOCK,
            ProductoValidator.validarFormularioProducto("123", true, "Pan", "-2", "10/12/26", "10", "15", hoy)?.campo
        )
        assertEquals(
            Campo.PRECIO_COMPRA,
            ProductoValidator.validarFormularioProducto("123", true, "Pan", "5", "10/12/26", "0", "15", hoy)?.campo
        )
        assertEquals(
            Campo.PRECIO_VENTA,
            ProductoValidator.validarFormularioProducto("123", true, "Pan", "5", "10/12/26", "10", "0", hoy)?.campo
        )
        assertEquals(
            Campo.PRECIO_VENTA,
            ProductoValidator.validarFormularioProducto("123", true, "Pan", "5", "10/12/26", "15", "15", hoy)?.campo
        )
        assertEquals(
            Campo.PRECIO_VENTA,
            ProductoValidator.validarFormularioProducto("123", true, "Pan", "5", "10/12/26", "18", "15", hoy)?.campo
        )
    }

    @Test
    fun formulario_aceptaDecimalConComaYFechaFutura() {
        val err = ProductoValidator.validarFormularioProducto(
            codigo = "750123",
            esPerecedero = true,
            nombre = "Yogurt",
            stockTexto = "3",
            caducidadTexto = "03/12/26",
            precioCompraTexto = "12,50",
            precioVentaTexto = "16,00",
            hoy = hoy
        )
        assertNull(err)
    }

    @Test
    fun precioPromocion_validaEntradaYCosto() {
        assertNotNull(ProductoValidator.validarPrecioPromocion("", 10.0))
        assertNotNull(ProductoValidator.validarPrecioPromocion(".", 10.0))
        assertNotNull(ProductoValidator.validarPrecioPromocion("0", 0.0))
        assertNotNull(ProductoValidator.validarPrecioPromocion("-5", 0.0))
        assertNotNull(ProductoValidator.validarPrecioPromocion("9.99", 10.0))
        assertNull(ProductoValidator.validarPrecioPromocion("10.00", 10.0))
        assertNull(ProductoValidator.validarPrecioPromocion("12,50", 10.0))
    }
}
