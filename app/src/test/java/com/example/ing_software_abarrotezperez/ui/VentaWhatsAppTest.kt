package com.example.ing_software_abarrotezperez.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class VentaWhatsAppTest {

    @Test
    fun limpiarDigitosTelefono_eliminaSimbolosYEspacios() {
        assertEquals("9511234567", VentaActivity.limpiarDigitosTelefono("(951) 123-4567"))
        assertEquals("529511234567", VentaActivity.limpiarDigitosTelefono("+52 951 123 4567"))
    }

    @Test
    fun extraerTelefonoLocal_normalizaLada52Y521() {
        assertEquals("9511234567", VentaActivity.extraerTelefonoLocal("9511234567"))
        assertEquals("9511234567", VentaActivity.extraerTelefonoLocal("+52 951 123 4567"))
        assertEquals("9511234567", VentaActivity.extraerTelefonoLocal("5219511234567"))
        assertEquals("95112", VentaActivity.extraerTelefonoLocal("951-12"))
        assertEquals("", VentaActivity.extraerTelefonoLocal(""))
    }

    @Test
    fun construirUrlWhatsApp_rechazaLongitudDistintaDe10() {
        assertNull(VentaActivity.construirUrlWhatsApp("", "Ticket"))
        assertNull(VentaActivity.construirUrlWhatsApp("951123456", "Ticket"))
        assertNull(VentaActivity.construirUrlWhatsApp("529511234567", "Ticket"))
    }

    @Test
    fun construirUrlWhatsApp_agrega52YCodificaTicket() {
        val ticket = "ABARROTES PÉREZ\n2 x Leche $48.00\nTOTAL: $48.00"
        val url = VentaActivity.construirUrlWhatsApp("951-123-4567", ticket)

        assertNotNull(url)
        assertTrue(url!!.startsWith("https://wa.me/529511234567?text="))
        assertFalse(url.contains("+"))

        val queryEncoded = url.substringAfter("?text=")
        assertEquals(ticket, URLDecoder.decode(queryEncoded, "UTF-8"))
    }
}
