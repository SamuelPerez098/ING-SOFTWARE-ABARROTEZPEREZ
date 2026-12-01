package com.example.ing_software_abarrotezperez.ai.tools

import com.example.ing_software_abarrotezperez.ai.config.AssistantConfig
import com.example.ing_software_abarrotezperez.ai.interpreter.ProductClassifier
import com.example.ing_software_abarrotezperez.ai.interpreter.TextNormalizer
import com.example.ing_software_abarrotezperez.ai.models.AssistantIntent
import com.example.ing_software_abarrotezperez.ai.models.AssistantResponse
import com.example.ing_software_abarrotezperez.ai.models.QueryParameters
import com.example.ing_software_abarrotezperez.ai.models.ResultTable
import com.example.ing_software_abarrotezperez.ai.models.TimePeriod
import com.example.ing_software_abarrotezperez.ai.repository.AssistantRepository

class InventoryTools(
    private val repo: AssistantRepository,
    private val config: AssistantConfig,
    private val clock: Clock = { java.time.LocalDate.now() }
) {
    private val excl get() = config.excludeTestProducts

    private fun filterTag(p: QueryParameters): String = listOfNotNull(
        p.brand?.let { "de marca $it" },
        p.category?.let { "en $it" }
    ).joinToString(" ")

    fun lowStock(p: QueryParameters): AssistantResponse {
        val t = Params.threshold(p, config.lowStockThreshold)
        val limit = Params.limit(p, 15)
        val hasFilter = p.brand != null || p.category != null
        val r = repo.productosPocoStock(t, if (hasFilter) 200 else limit, excl)
        val filtered = if (hasFilter) {
            r.items.filter { ProductClassifier.matchesFilter(it.nombre, p.brand, p.category) }
        } else r.items
        val total = if (hasFilter) filtered.size else r.total
        val shown = filtered.take(limit)
        val tag = filterTag(p).let { if (it.isNotEmpty()) " $it" else "" }

        if (total == 0) return AssistantResponse(
            AssistantIntent.LOW_STOCK, "No tienes productos$tag con pocas existencias (entre 1 y $t unidades)."
        )
        val partial = if (total > shown.size) " Te muestro los ${shown.size} con menos stock." else ""
        return AssistantResponse(
            AssistantIntent.LOW_STOCK,
            "Tienes $total ${Fmt.plural(total, "producto", "productos")}$tag con pocas existencias " +
                    "(de 1 a $t unidades).$partial",
            ResultTable(listOf("Producto", "Stock"), shown.map { listOf(it.nombre, it.stock.toString()) })
        )
    }

    fun outOfStock(p: QueryParameters): AssistantResponse {
        val limit = Params.limit(p, 20)
        val hasFilter = p.brand != null || p.category != null
        val r = repo.productosAgotados(if (hasFilter) 200 else limit, excl)
        val filtered = if (hasFilter) {
            r.items.filter { ProductClassifier.matchesFilter(it.nombre, p.brand, p.category) }
        } else r.items
        val total = if (hasFilter) filtered.size else r.total
        val shown = filtered.take(limit)
        val tag = filterTag(p).let { if (it.isNotEmpty()) " $it" else "" }

        if (total == 0) return AssistantResponse(AssistantIntent.OUT_OF_STOCK, "No tienes productos agotados$tag.")
        val partial = if (total > shown.size) " Te muestro los primeros ${shown.size}." else ""
        return AssistantResponse(
            AssistantIntent.OUT_OF_STOCK,
            "Hay $total ${Fmt.plural(total, "producto agotado", "productos agotados")}$tag.$partial",
            ResultTable(listOf("Producto", "Precio venta"), shown.map { listOf(it.nombre, Fmt.money(it.precioVenta)) })
        )
    }

    fun inventoryValue(@Suppress("UNUSED_PARAMETER") p: QueryParameters): AssistantResponse {
        val v = repo.valorInventario(excl)
        val notes = mutableListOf<String>()
        if (v.sinCosto > 0) notes += "${v.sinCosto} ${Fmt.plural(v.sinCosto, "producto no tiene", "productos no tienen")} " +
                "precio de compra registrado, así que el valor real podría ser mayor."
        if (v.productosPrueba > 0) notes += if (excl)
            "Excluí ${v.productosPrueba} productos de prueba (código PRUEBA-…)."
        else "Incluye ${v.productosPrueba} productos de prueba (código PRUEBA-…)."
        return AssistantResponse(
            AssistantIntent.INVENTORY_VALUE,
            "Tu inventario tiene un costo de ${Fmt.money(v.costo)} en ${v.productos} " +
                    "${Fmt.plural(v.productos, "producto", "productos")} (${v.unidades} unidades). " +
                    "A precio de venta valdría ${Fmt.money(v.ventaPotencial)}.",
            ResultTable(
                listOf("Concepto", "Valor"),
                listOf(
                    listOf("Costo del inventario", Fmt.money(v.costo)),
                    listOf("Valor a precio de venta", Fmt.money(v.ventaPotencial)),
                    listOf("Ganancia potencial", Fmt.money(v.ventaPotencial - v.costo)),
                    listOf("Productos con existencias", v.productos.toString()),
                    listOf("Unidades en total", v.unidades.toString())
                )
            ),
            notes
        )
    }

    fun searchProduct(p: QueryParameters): AssistantResponse {
        val q = p.productQuery?.trim().orEmpty()
        val hasFilter = p.brand != null || p.category != null

        if (!hasFilter && q.length < 2) return AssistantResponse(
            AssistantIntent.SEARCH_PRODUCT, "¿Qué producto, marca o tipo quieres buscar?", needsClarification = true
        )

        val byFilter = repo.listarProductos(excl).filter {
            ProductClassifier.matchesFilter(it.nombre, p.brand, p.category)
        }

        val ordered = if (q.length >= 2) {
            val tokens = TextNormalizer.words(q).map { TextNormalizer.stem(it) }
            val all = byFilter.map { it to TextNormalizer.normalize(it.nombre) }
            var hits = all.filter { (prod, name) ->
                tokens.all { name.contains(it) } || prod.codigo == q
            }
            if (hits.isEmpty()) hits = all.filter { (_, name) -> tokens.any { it.length >= 3 && name.contains(it) } }
            hits.sortedWith(compareBy({ !it.second.startsWith(tokens.first()) }, { it.second.length })).map { it.first }
        } else {
            byFilter.sortedBy { it.nombre }
        }

        val desc = listOfNotNull(
            q.takeIf { it.length >= 2 }?.let { "\"$it\"" },
            p.brand?.let { "marca $it" },
            p.category?.let { "tipo $it" }
        ).joinToString(" · ")

        if (ordered.isEmpty()) return AssistantResponse(
            AssistantIntent.SEARCH_PRODUCT, "No encontré productos para $desc."
        )
        val shown = ordered.take(Params.limit(p, 15))
        val partial = if (ordered.size > shown.size) " Te muestro los primeros ${shown.size}." else ""
        return AssistantResponse(
            AssistantIntent.SEARCH_PRODUCT,
            "Encontré ${ordered.size} ${Fmt.plural(ordered.size, "producto", "productos")} ($desc).$partial",
            ResultTable(
                listOf("Producto", "Marca", "Tipo", "Stock", "Precio"),
                shown.map {
                    val cls = ProductClassifier.classify(it.nombre)
                    listOf(it.nombre, cls.brand, cls.category, it.stock.toString(), Fmt.money(it.precioVenta))
                }
            )
        )
    }

    fun groupByBrand(p: QueryParameters): AssistantResponse {
        // Si pidió una marca en específico (ej. "clasifica los productos de Sabritas"), mostramos el detalle.
        if (p.brand != null) return searchProduct(p)

        val products = repo.listarProductos(excl)
        if (products.isEmpty()) return AssistantResponse(
            AssistantIntent.GROUP_BY_BRAND, "No tienes productos registrados para clasificar por marca."
        )

        val groups = products.groupBy { ProductClassifier.classify(it.nombre).brand }
            .map { (brand, items) ->
                BrandSummary(
                    brand = brand,
                    count = items.size,
                    units = items.sumOf { it.stock.coerceAtLeast(0) },
                    value = items.sumOf { it.stock.coerceAtLeast(0) * it.precioVenta }
                )
            }
            .sortedWith(
                compareBy<BrandSummary> { it.brand == ProductClassifier.UNKNOWN_BRAND }
                    .thenByDescending { it.units }
                    .thenByDescending { it.count }
            )

        val limit = Params.limit(p, 20)
        val shown = groups.take(limit)
        val knownBrands = groups.count { it.brand != ProductClassifier.UNKNOWN_BRAND }
        val notes = mutableListOf<String>()
        if (groups.size > shown.size) notes += "Mostrando las primeras ${shown.size} de ${groups.size} marcas."
        notes += "Puedes preguntar por una marca en específico, por ejemplo: \"qué productos de Sabritas tengo\"."

        return AssistantResponse(
            AssistantIntent.GROUP_BY_BRAND,
            "Clasifiqué tus ${products.size} ${Fmt.plural(products.size, "producto", "productos")} en " +
                    "$knownBrands ${Fmt.plural(knownBrands, "marca identificada", "marcas identificadas")}.",
            ResultTable(
                listOf("Marca", "Prod.", "Stock", "Valor venta"),
                shown.map { listOf(it.brand, it.count.toString(), it.units.toString(), Fmt.money(it.value)) }
            ),
            notes
        )
    }

    fun groupByCategory(p: QueryParameters): AssistantResponse {
        // Si pidió un tipo en específico (ej. "clasifica los refrescos"), mostramos sus productos.
        if (p.category != null) return searchProduct(p)

        val products = repo.listarProductos(excl)
        if (products.isEmpty()) return AssistantResponse(
            AssistantIntent.GROUP_BY_CATEGORY, "No tienes productos registrados para clasificar por tipo."
        )

        val groups = products.groupBy { ProductClassifier.classify(it.nombre).category }
            .map { (cat, items) ->
                BrandSummary(
                    brand = cat,
                    count = items.size,
                    units = items.sumOf { it.stock.coerceAtLeast(0) },
                    value = items.sumOf { it.stock.coerceAtLeast(0) * it.precioVenta }
                )
            }
            .sortedWith(
                compareBy<BrandSummary> { it.brand == ProductClassifier.UNKNOWN_CATEGORY }
                    .thenByDescending { it.units }
                    .thenByDescending { it.count }
            )

        val limit = Params.limit(p, 20)
        val shown = groups.take(limit)
        val notes = listOf(
            "La categoría se detecta automáticamente por el nombre del producto.",
            "Puedes filtrar cualquier consulta por tipo, por ejemplo: \"qué refrescos tengo\" o \"botanas más vendidas\"."
        )

        return AssistantResponse(
            AssistantIntent.GROUP_BY_CATEGORY,
            "Clasifiqué tus ${products.size} ${Fmt.plural(products.size, "producto", "productos")} en " +
                    "${groups.size} ${Fmt.plural(groups.size, "categoría", "categorías")}.",
            ResultTable(
                listOf("Tipo / Categoría", "Prod.", "Stock", "Valor venta"),
                shown.map { listOf(it.brand, it.count.toString(), it.units.toString(), Fmt.money(it.value)) }
            ),
            notes
        )
    }

    fun restockNeeds(p: QueryParameters): AssistantResponse {
        val dias = Params.days(p, 30)
        val umbral = Params.threshold(p, config.lowStockThreshold)
        val periodo = TimePeriod.lastDays(dias, clock())
        val limit = Params.limit(p, 15)
        val hasFilter = p.brand != null || p.category != null
        val r = repo.reabastecer(
            periodo.from.toString(), periodo.toExclusive.toString(), dias, umbral, TARGET_COVER_DAYS,
            if (hasFilter) 200 else limit, excl
        )
        val filtered = if (hasFilter) {
            r.items.filter { ProductClassifier.matchesFilter(it.nombre, p.brand, p.category) }
        } else r.items
        val total = if (hasFilter) filtered.size else r.total
        val shown = filtered.take(limit)
        val tag = filterTag(p).let { if (it.isNotEmpty()) " $it" else "" }

        if (total == 0) return AssistantResponse(
            AssistantIntent.RESTOCK_NEEDS,
            "Por ahora no veo productos$tag que necesiten reabastecerse, con base en las ventas de los últimos $dias días."
        )
        val partial = if (total > shown.size) " Te muestro los ${shown.size} más urgentes." else ""
        return AssistantResponse(
            AssistantIntent.RESTOCK_NEEDS,
            "Conviene reabastecer $total ${Fmt.plural(total, "producto", "productos")}$tag: tienen pocas " +
                    "existencias o les alcanza para menos de $TARGET_COVER_DAYS días al ritmo de venta de los últimos $dias días.$partial",
            ResultTable(
                listOf("Producto", "Stock", "Vendidos", "Alcanza para"),
                shown.map {
                    listOf(
                        it.nombre, it.stock.toString(), it.vendidas.toString(),
                        it.cobertura?.let { c -> "≈ ${Math.round(c)} d" } ?: "—"
                    )
                }
            ),
            listOf("Es una estimación con ventas recientes; aún no hay registro de pedidos o compras en la app.")
        )
    }

    private data class BrandSummary(val brand: String, val count: Int, val units: Int, val value: Double)

    private companion object {
        const val TARGET_COVER_DAYS = 14
    }
}