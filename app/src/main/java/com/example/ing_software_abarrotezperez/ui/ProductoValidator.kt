package com.example.ing_software_abarrotezperez.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.temporal.ChronoField
import java.util.Locale

/**
 * Validaciones compartidas para alta, edición y ajuste de precio de productos.
 */
object ProductoValidator {

    enum class Campo {
        CODIGO,
        TIPO,
        NOMBRE,
        STOCK,
        CADUCIDAD,
        PRECIO_COMPRA,
        PRECIO_VENTA
    }

    data class ErrorValidacion(
        val campo: Campo,
        val titulo: String,
        val detalle: String,
        val errorCampo: String? = null
    )

    sealed class ResultadoFecha {
        data class Valida(val fecha: LocalDate) : ResultadoFecha()
        data object Vacia : ResultadoFecha()
        data object FormatoInvalido : ResultadoFecha()
        data object NoPosteriorAHoy : ResultadoFecha()
    }

    private val REGEX_DD_MM_AA = Regex("^\\d{2}/\\d{2}/\\d{2}$")

    // Formato fijo dd/MM/yy en el siglo 2000-2099 (consistente con AssistantSql) y calendario estricto.
    private val FORMATO_CADUCIDAD: DateTimeFormatter = DateTimeFormatterBuilder()
        .appendValue(ChronoField.DAY_OF_MONTH, 2)
        .appendLiteral('/')
        .appendValue(ChronoField.MONTH_OF_YEAR, 2)
        .appendLiteral('/')
        .appendValueReduced(ChronoField.YEAR, 2, 2, 2000)
        .toFormatter(Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

    private val FORMATO_DD_MM_YYYY: DateTimeFormatter = DateTimeFormatterBuilder()
        .appendValue(ChronoField.DAY_OF_MONTH, 2)
        .appendLiteral('/')
        .appendValue(ChronoField.MONTH_OF_YEAR, 2)
        .appendLiteral('/')
        .appendValue(ChronoField.YEAR, 4)
        .toFormatter(Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

    private val FORMATO_ISO: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    /**
     * Parsea una fecha de caducidad guardada en formatos dd/MM/yy, dd/MM/yyyy o yyyy-MM-dd.
     * Devuelve null si no es válida o está vacía.
     */
    fun parsearFechaCaducidad(texto: String?): LocalDate? {
        val limpio = texto?.trim().orEmpty()
        if (limpio.isEmpty()) return null

        try {
            return LocalDate.parse(limpio, FORMATO_CADUCIDAD)
        } catch (_: Exception) {}

        try {
            return LocalDate.parse(limpio, FORMATO_DD_MM_YYYY)
        } catch (_: Exception) {}

        try {
            return LocalDate.parse(limpio, FORMATO_ISO)
        } catch (_: Exception) {}

        return null
    }

    /** Parsea un precio aceptando punto o coma decimal. Devuelve null si es vacío, inválido o no finito. */
    fun parsearPrecio(texto: String?): Double? {
        val limpio = texto?.trim()?.replace(',', '.') ?: return null
        if (limpio.isEmpty()) return null
        val valor = limpio.toDoubleOrNull() ?: return null
        return if (valor.isFinite()) valor else null
    }

    /**
     * Valida que la fecha de caducidad tenga formato dd/mm/aa real
     * y sea estrictamente posterior a [hoy].
     */
    fun validarFechaCaducidad(texto: String?, hoy: LocalDate = LocalDate.now()): ResultadoFecha {
        val limpio = texto?.trim().orEmpty()
        if (limpio.isEmpty()) return ResultadoFecha.Vacia
        if (!REGEX_DD_MM_AA.matches(limpio)) return ResultadoFecha.FormatoInvalido

        val fecha = try {
            LocalDate.parse(limpio, FORMATO_CADUCIDAD)
        } catch (_: DateTimeParseException) {
            return ResultadoFecha.FormatoInvalido
        }

        return if (fecha.isAfter(hoy)) {
            ResultadoFecha.Valida(fecha)
        } else {
            ResultadoFecha.NoPosteriorAHoy
        }
    }

    /**
     * Valida todos los campos obligatorios del formulario de producto antes de guardar.
     * Devuelve null si todo es válido, o el primer [ErrorValidacion] encontrado.
     */
    fun validarFormularioProducto(
        codigo: String?,
        esPerecedero: Boolean?,
        nombre: String?,
        stockTexto: String?,
        caducidadTexto: String?,
        precioCompraTexto: String?,
        precioVentaTexto: String?,
        hoy: LocalDate = LocalDate.now()
    ): ErrorValidacion? {
        if (codigo.isNullOrBlank()) {
            return ErrorValidacion(
                campo = Campo.CODIGO,
                titulo = "Falta el código",
                detalle = "Escanea el producto antes de guardar."
            )
        }

        if (esPerecedero == null) {
            return ErrorValidacion(
                campo = Campo.TIPO,
                titulo = "Tipo requerido",
                detalle = "Selecciona si el producto es perecedero o no perecedero."
            )
        }

        if (nombre.isNullOrBlank()) {
            return ErrorValidacion(
                campo = Campo.NOMBRE,
                titulo = "Nombre requerido",
                detalle = "Ingresa el nombre del producto.",
                errorCampo = "Nombre requerido"
            )
        }

        val stockLimpio = stockTexto?.trim().orEmpty()
        if (stockLimpio.isEmpty()) {
            return ErrorValidacion(
                campo = Campo.STOCK,
                titulo = "Stock requerido",
                detalle = "Ingresa la cantidad en inventario.",
                errorCampo = "Stock requerido"
            )
        }
        val stock = stockLimpio.toIntOrNull()
        if (stock == null || stock <= 0) {
            return ErrorValidacion(
                campo = Campo.STOCK,
                titulo = "Stock inválido",
                detalle = "El stock debe ser mayor a 0.",
                errorCampo = "Debe ser mayor a 0"
            )
        }

        if (esPerecedero) {
            when (validarFechaCaducidad(caducidadTexto, hoy)) {
                ResultadoFecha.Vacia -> return ErrorValidacion(
                    campo = Campo.CADUCIDAD,
                    titulo = "Falta la caducidad",
                    detalle = "Ingresa la fecha de caducidad en formato dd/mm/aa.",
                    errorCampo = "Fecha requerida"
                )
                ResultadoFecha.FormatoInvalido -> return ErrorValidacion(
                    campo = Campo.CADUCIDAD,
                    titulo = "Fecha de caducidad inválida",
                    detalle = "Usa una fecha real en formato dd/mm/aa.",
                    errorCampo = "Fecha inválida"
                )
                ResultadoFecha.NoPosteriorAHoy -> return ErrorValidacion(
                    campo = Campo.CADUCIDAD,
                    titulo = "Caducidad inválida",
                    detalle = "La fecha de caducidad debe ser posterior a hoy.",
                    errorCampo = "Debe ser posterior a hoy"
                )
                is ResultadoFecha.Valida -> Unit
            }
        }

        val compraLimpio = precioCompraTexto?.trim().orEmpty()
        if (compraLimpio.isEmpty()) {
            return ErrorValidacion(
                campo = Campo.PRECIO_COMPRA,
                titulo = "Falta precio de compra",
                detalle = "Ingresa el precio de compra.",
                errorCampo = "Precio requerido"
            )
        }
        val precioCompra = parsearPrecio(compraLimpio)
        if (precioCompra == null || precioCompra <= 0.0) {
            return ErrorValidacion(
                campo = Campo.PRECIO_COMPRA,
                titulo = "Precio de compra inválido",
                detalle = "El precio de compra debe ser mayor a 0.",
                errorCampo = "Debe ser mayor a 0"
            )
        }

        val ventaLimpio = precioVentaTexto?.trim().orEmpty()
        if (ventaLimpio.isEmpty()) {
            return ErrorValidacion(
                campo = Campo.PRECIO_VENTA,
                titulo = "Falta precio de venta",
                detalle = "Ingresa el precio de venta.",
                errorCampo = "Precio requerido"
            )
        }
        val precioVenta = parsearPrecio(ventaLimpio)
        if (precioVenta == null || precioVenta <= 0.0) {
            return ErrorValidacion(
                campo = Campo.PRECIO_VENTA,
                titulo = "Precio de venta inválido",
                detalle = "El precio de venta debe ser mayor a 0.",
                errorCampo = "Debe ser mayor a 0"
            )
        }

        if (precioCompra >= precioVenta) {
            return ErrorValidacion(
                campo = Campo.PRECIO_VENTA,
                titulo = "Precios inválidos",
                detalle = "La venta debe ser mayor a la compra (${String.format(Locale.US, "$%.2f", precioCompra)}).",
                errorCampo = "Debe ser mayor a la compra"
            )
        }

        return null
    }

    /**
     * Valida el nuevo precio ingresado en el diálogo rápido de precio/promoción.
     * Devuelve null si es válido, o un mensaje claro de error.
     */
    fun validarPrecioPromocion(precioTexto: String?, precioCompra: Double): String? {
        val limpio = precioTexto?.trim().orEmpty()
        if (limpio.isEmpty()) return "Ingresa el nuevo precio de venta."

        val nuevoPrecio = parsearPrecio(limpio)
            ?: return "Ingresa un precio numérico válido."

        if (nuevoPrecio <= 0.0) return "El precio debe ser mayor a 0."

        if (nuevoPrecio < precioCompra) {
            return "No puede ser menor a la compra: ${String.format(Locale.US, "$%.2f", precioCompra)}"
        }

        return null
    }
}
