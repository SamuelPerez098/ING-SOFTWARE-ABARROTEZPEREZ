package com.example.ing_software_abarrotezperez.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.example.ing_software_abarrotezperez.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Datos de prueba para el módulo de IA: 1,000 productos con nombres reales, stock,
 * precios de compra/venta y caducidades variadas (algunas ya vencidas, otras próximas),
 * más ~90 días de historial de ventas sobre esos productos.
 *
 * - Productos: res/raw/datos_prueba.csv (pruebas/gen_datos_prueba.py).
 * - Ventas:    res/raw/ventas_prueba.csv (pruebas/gen_ventas_prueba.py). No descuentan stock:
 *   el stock de los productos ya representa el estado ACTUAL; las ventas son pasado.
 * - Las ventas no tienen columna de marca (no se toca el esquema): se reconocen porque TODOS
 *   sus renglones son de productos _Prueba.
 * - Identificador: todo registro de prueba lleva el sufijo [MARCA] en codigo_barras
 *   y en descripcion; el NOMBRE queda limpio para que el asistente lo reconozca.
 * - No cambia el esquema. Solo escribe en producto y lote.
 * - Las caducidades se calculan respecto a HOY, así que siempre hay datos "por caducar".
 * - Ojo: el asistente solo excluye códigos que empiezan con "PRUEBA-" (AssistantSql.TEST_FILTER);
 *   estos empiezan con 7501…, por lo que SÍ cuentan para sus respuestas.
 */
object DatosPrueba {

    const val MARCA = "_Prueba"
    const val TOTAL_ESPERADO = 1000

    private val FORMATO_CADUCIDAD: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yy", Locale.ROOT)

    // LIKE '%\_Prueba' ESCAPE '\'  → el guion bajo se toma literal, no como comodín.
    private const val FILTRO_MARCA = "codigo_barras LIKE '%\\_Prueba' ESCAPE '\\'"

    data class Carga(val productos: Int, val ventas: Int)
    data class Borrado(val productos: Int, val ventas: Int)

    // Venta de prueba = tiene al menos un renglón _Prueba y ninguno que no lo sea.
    private const val ES_VENTA_PRUEBA = """
        EXISTS (SELECT 1 FROM detalle_venta dv JOIN producto p ON p.id_producto = dv.id_producto
                WHERE dv.id_venta = v.id_venta AND p.codigo_barras LIKE '%\_Prueba' ESCAPE '\')
        AND NOT EXISTS (SELECT 1 FROM detalle_venta dv JOIN producto p ON p.id_producto = dv.id_producto
                WHERE dv.id_venta = v.id_venta AND p.codigo_barras NOT LIKE '%\_Prueba' ESCAPE '\')
    """

    /** Cuántas ventas de prueba hay ahora mismo en la base. */
    fun contarVentas(db: SQLiteDatabase): Int =
        db.rawQuery("SELECT COUNT(*) FROM venta v WHERE $ES_VENTA_PRUEBA", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }

    /** Cuántos productos de prueba hay ahora mismo en la base. */
    fun contar(db: SQLiteDatabase): Int =
        db.rawQuery("SELECT COUNT(*) FROM producto WHERE $FILTRO_MARCA", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }

    /**
     * Inserta los productos que falten (idempotente: si el código ya existe, se omite) y,
     * si todavía no hay historial de prueba, las ventas de los últimos 90 días.
     * Cada parte va en su propia transacción.
     */
    fun cargar(context: Context, db: SQLiteDatabase): Carga {
        val productos = cargarProductos(context, db)
        val ventas = cargarVentas(context, db)
        return Carga(productos, ventas)
    }

    private fun cargarProductos(context: Context, db: SQLiteDatabase): Int {
        val hoy = LocalDate.now()
        var insertados = 0

        db.beginTransaction()
        try {
            context.resources.openRawResource(R.raw.datos_prueba)
                .bufferedReader(Charsets.UTF_8)
                .useLines { lineas ->
                    lineas.drop(1).filter { it.isNotBlank() }.forEach { linea ->
                        if (insertarFila(db, linea.split(','), hoy)) insertados++
                    }
                }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return insertados
    }


    /**
     * Inserta el historial de ventas de prueba (una sola vez: si ya hay, no hace nada).
     * Las ventas apuntan a productos _Prueba por código de barras; si un producto no existe
     * (se borró), su renglón se omite y el ticket se descarta si queda vacío.
     */
    private fun cargarVentas(context: Context, db: SQLiteDatabase): Int {
        if (contarVentas(db) > 0) return 0

        val ids = HashMap<String, Long>()
        db.rawQuery("SELECT codigo_barras, id_producto FROM producto WHERE $FILTRO_MARCA", null).use {
            while (it.moveToNext()) ids[it.getString(0)] = it.getLong(1)
        }
        if (ids.isEmpty()) return 0

        val hoy = LocalDate.now()
        var ventas = 0

        class Renglon(val idProducto: Long, val cantidad: Int, val precio: Double)

        fun guardarTicket(fecha: String?, renglones: List<Renglon>) {
            if (fecha == null || renglones.isEmpty()) return
            val total = renglones.sumOf { it.cantidad * it.precio }
            val cvVenta = ContentValues().apply {
                put("fecha", fecha)
                put("total", Math.round(total * 100) / 100.0)
            }
            val idVenta = db.insert("venta", null, cvVenta)
            if (idVenta == -1L) return
            for (r in renglones) {
                val cv = ContentValues().apply {
                    put("id_venta", idVenta)
                    put("id_producto", r.idProducto)
                    put("cantidad", r.cantidad)
                    put("precio_unitario", r.precio)
                }
                db.insert("detalle_venta", null, cv)
            }
            ventas++
        }

        db.beginTransaction()
        try {
            context.resources.openRawResource(R.raw.ventas_prueba)
                .bufferedReader(Charsets.UTF_8)
                .useLines { lineas ->
                    var ticketActual = ""
                    var fechaActual: String? = null
                    var renglones = ArrayList<Renglon>()

                    lineas.drop(1).filter { it.isNotBlank() }.forEach { linea ->
                        val c = linea.split(',')
                        if (c.size < 6) return@forEach
                        if (c[0] != ticketActual) {
                            guardarTicket(fechaActual, renglones)
                            ticketActual = c[0]
                            renglones = ArrayList()
                            fechaActual = hoy.minusDays(c[1].toLong()).toString() + " " + c[2]   // yyyy-MM-dd HH:mm:ss
                        }
                        val id = ids[c[3]] ?: return@forEach
                        renglones.add(Renglon(id, c[4].toInt(), c[5].toDouble()))
                    }
                    guardarTicket(fechaActual, renglones)
                }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return ventas
    }

    private fun insertarFila(db: SQLiteDatabase, c: List<String>, hoy: LocalDate): Boolean {
        if (c.size < 9) return false

        val stock = c[5].toInt()
        val dias1 = c[6].toIntOrNull()
        val dias2 = c[7].toIntOrNull()
        val cant2 = c[8].toIntOrNull() ?: 0

        // Con stock 0 no hay lotes ni caducidad que mostrar.
        val fecha1 = if (stock > 0 && dias1 != null) hoy.plusDays(dias1.toLong()) else null
        val fecha2 = if (fecha1 != null && dias2 != null && cant2 in 1 until stock)
            hoy.plusDays(dias2.toLong()) else null

        val cv = ContentValues().apply {
            put("codigo_barras", c[0])
            put("nombre", c[1])
            put("descripcion", c[2])
            put("precio_compra", c[3].toDouble())
            put("precio_venta", c[4].toDouble())
            put("stock", stock)
            // El producto guarda la caducidad más próxima (igual que upsertProducto con lotes).
            if (fecha1 != null) put("fecha_caducidad", fecha1.format(FORMATO_CADUCIDAD))
            else putNull("fecha_caducidad")
        }

        val id = db.insertWithOnConflict("producto", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        if (id == -1L) return false   // ya existía ese código

        if (fecha1 != null) {
            insertarLote(db, id, fecha1, if (fecha2 != null) stock - cant2 else stock)
            if (fecha2 != null) insertarLote(db, id, fecha2, cant2)
        }
        return true
    }

    private fun insertarLote(db: SQLiteDatabase, idProducto: Long, fecha: LocalDate, cantidad: Int) {
        val cv = ContentValues().apply {
            put("id_producto", idProducto)
            put("fecha_caducidad", fecha.format(FORMATO_CADUCIDAD))
            put("cantidad", cantidad)
        }
        db.insert("lote", null, cv)
    }

    /**
     * Borra SOLO lo marcado como prueba:
     *  1) las ventas de prueba (todos sus renglones son _Prueba y no están en fiado);
     *  2) los productos _Prueba (y sus lotes) que ya no tengan ventas, compras ni mermas.
     * Un ticket real que incluya algún producto _Prueba se respeta, y ese producto no se borra.
     */
    fun eliminar(db: SQLiteDatabase): Borrado {
        val libres = FILTRO_MARCA +
            " AND id_producto NOT IN (SELECT id_producto FROM detalle_venta  WHERE id_producto IS NOT NULL)" +
            " AND id_producto NOT IN (SELECT id_producto FROM detalle_compra WHERE id_producto IS NOT NULL)" +
            " AND id_producto NOT IN (SELECT id_producto FROM merma          WHERE id_producto IS NOT NULL)"

        var ventas = 0
        var productos = 0
        db.beginTransaction()
        try {
            // Se guardan los ids antes: al borrar los renglones la condición dejaría de cumplirse.
            db.execSQL("DROP TABLE IF EXISTS temp.ventas_prueba_ids")
            db.execSQL(
                "CREATE TEMP TABLE ventas_prueba_ids AS SELECT v.id_venta AS id FROM venta v " +
                    "WHERE $ES_VENTA_PRUEBA " +
                    "AND v.id_venta NOT IN (SELECT id_venta FROM fiado WHERE id_venta IS NOT NULL)"
            )
            db.execSQL("DELETE FROM detalle_venta WHERE id_venta IN (SELECT id FROM ventas_prueba_ids)")
            ventas = db.delete("venta", "id_venta IN (SELECT id FROM ventas_prueba_ids)", null)
            db.execSQL("DROP TABLE temp.ventas_prueba_ids")

            db.execSQL("DELETE FROM lote WHERE id_producto IN (SELECT id_producto FROM producto WHERE $libres)")
            productos = db.delete("producto", libres, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return Borrado(productos, ventas)
    }
}
