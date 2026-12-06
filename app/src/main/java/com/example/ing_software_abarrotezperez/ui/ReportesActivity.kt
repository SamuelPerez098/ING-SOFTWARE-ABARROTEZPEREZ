package com.example.ing_software_abarrotezperez.ui

import com.google.android.material.dialog.MaterialAlertDialogBuilder

import android.animation.ObjectAnimator
import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ing_software_abarrotezperez.R
import com.example.ing_software_abarrotezperez.data.DatabaseHelper

import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.AxisBase
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter

import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import com.example.ing_software_abarrotezperez.ai.config.AssistantConfig
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.MaterialDatePicker
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import androidx.lifecycle.lifecycleScope
import com.example.ing_software_abarrotezperez.ai.insights.Insight
import com.example.ing_software_abarrotezperez.ai.insights.InsightsEngine
import com.example.ing_software_abarrotezperez.ai.insights.Severidad
import com.example.ing_software_abarrotezperez.ai.insights.TipoInsight
import com.example.ing_software_abarrotezperez.ai.insights.Visto
import com.example.ing_software_abarrotezperez.ai.repository.SqliteAssistantRepository
import com.google.android.material.bottomsheet.BottomSheetDialog
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch
import java.util.Locale

class ReportesActivity : AppCompatActivity() {

    private lateinit var dbHelper: DatabaseHelper

    private lateinit var tvTituloReportes: TextView
    private lateinit var tvGananciaDia: TextView
    private lateinit var tvVentaDia: TextView
    private lateinit var tvDevolucionesDia: TextView
    private lateinit var rvCaducidad: RecyclerView
    private lateinit var lineChart: LineChart

    private lateinit var btnCampanita: ImageButton
    private var animadorCampana: ObjectAnimator? = null

    // Fecha actual (YYYY-MM-DD) para los reportes del día
    private var fechaFiltro: String = ""

    private lateinit var tvFechaReporte: TextView
    private lateinit var btnSeleccionarDia: MaterialButton
    private lateinit var tvTituloTabla: TextView
    private lateinit var tvColumnaDerecha: TextView
    private lateinit var btnModoCaducidad: MaterialButton
    private lateinit var btnModoStock: MaterialButton
    private lateinit var llGraficaVacia: View
    private lateinit var llTablaVacia: View
    private lateinit var tvTextoVacio: TextView

    private enum class ModoTabla { CADUCIDAD, STOCK }
    private var modoTabla = ModoTabla.CADUCIDAD
    private var listaCaducidad: List<DatabaseHelper.Producto> = emptyList()
    private var listaBajoStock: List<DatabaseHelper.Producto> = emptyList()

    private lateinit var badgeCampanita: View
    private val prefsInsights by lazy { getSharedPreferences("insights_visto", MODE_PRIVATE) }
    private var calculando = false
    private var sheetResumen: BottomSheetDialog? = null
    private var rvResumen: RecyclerView? = null
    private var vacioResumen: View? = null
    private var tvVacioResumen: TextView? = null
    private val engine by lazy {
        InsightsEngine(
            SqliteAssistantRepository { dbHelper.readableDatabase },
            AssistantConfig(this),
            { LocalDateTime.now() },
            { getSharedPreferences("prefs_respaldo", MODE_PRIVATE).getLong("ultimo_respaldo_millis", -1L).takeIf { it > 0 } }
        )
    }
    private var ultimosInsights: List<Insight> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reportes)

        dbHelper = DatabaseHelper(this)

        tvTituloReportes = findViewById(R.id.tvTituloReportes)
        tvGananciaDia = findViewById(R.id.tvGananciaDia)
        tvVentaDia = findViewById(R.id.tvVentaDia)
        tvDevolucionesDia = findViewById(R.id.tvDevolucionesDia)
        rvCaducidad = findViewById(R.id.rvCaducidad)
        lineChart = findViewById(R.id.lineChartGanancias)

        btnCampanita = findViewById(R.id.btnCampanita)
        badgeCampanita = findViewById(R.id.badgeCampanita)
        val btnRegresar = findViewById<ImageView>(R.id.btnRegresarReportes)

        tvFechaReporte = findViewById(R.id.tvFechaReporte)
        btnSeleccionarDia = findViewById(R.id.btnSeleccionarDia)
        tvTituloTabla = findViewById(R.id.tvTituloTabla)
        tvColumnaDerecha = findViewById(R.id.tvColumnaDerecha)
        btnModoCaducidad = findViewById(R.id.btnModoCaducidad)
        btnModoStock = findViewById(R.id.btnModoStock)
        llGraficaVacia = findViewById(R.id.llGraficaVacia)
        llTablaVacia = findViewById(R.id.llTablaVacia)
        tvTextoVacio = findViewById(R.id.tvTextoVacio)

        rvCaducidad.layoutManager = LinearLayoutManager(this)

        fechaFiltro = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        btnRegresar.setOnClickListener { finish() }

        val btnExportarPdf = findViewById<ImageButton>(R.id.btnExportarPdf)
        btnExportarPdf?.setOnClickListener { exportarReportePdf() }

        // La campanita abre el panel de resumen
        btnCampanita.setOnClickListener { abrirPanel() }

        btnSeleccionarDia.setOnClickListener { mostrarSelectorFecha() }
        btnModoCaducidad.setOnClickListener { cambiarModoTabla(ModoTabla.CADUCIDAD) }
        btnModoStock.setOnClickListener { cambiarModoTabla(ModoTabla.STOCK) }
        actualizarTextoFecha()

        configurarGrafico()
        cargarDatosDeReportes()
    }

    override fun onResume() {
        super.onResume()
        cargarDatosDeReportes()
        calcularInsights()
    }

    override fun onPause() {
        super.onPause()
        detenerCampanita()
    }

    override fun onDestroy() {
        super.onDestroy()
        detenerCampanita()
    }

    // ======================================================================
    // RESUMEN + CAMPANITA (motor de insights)
    // ======================================================================
    private fun calcularInsights() {
        calculando = true
        lifecycleScope.launch {
            val insights = engine.calcular()
            ultimosInsights = insights
            calculando = false
            val visto = cargarVisto()
            if (Visto.haySinVer(visto, insights)) {
                if (animadorCampana?.isRunning != true) {
                    animadorCampana = CampanaAnimator.iniciar(btnCampanita)
                }
                badgeCampanita.visibility = View.VISIBLE
            } else {
                detenerCampanita()
                badgeCampanita.visibility = View.GONE
            }
            refrescarPanelSiAbierto()
        }
    }

    private fun refrescarPanelSiAbierto() {
        val rv = rvResumen ?: return
        val vacio = vacioResumen ?: return
        val tv = tvVacioResumen ?: return
        if (sheetResumen?.isShowing != true) return
        val insights = ultimosInsights
        if (insights.isEmpty()) {
            rv.visibility = View.GONE
            vacio.visibility = View.VISIBLE
            tv.text = if (calculando) "Calculando…" else "Todo en orden"
        } else {
            rv.visibility = View.VISIBLE
            vacio.visibility = View.GONE
            rv.adapter = ResumenAdapter(insights)
        }
    }

    private fun cargarVisto(): Map<String, Severidad> {
        val set = prefsInsights.getStringSet("visto", emptySet()) ?: emptySet()
        val m = mutableMapOf<String, Severidad>()
        for (s in set) {
            val i = s.indexOf('=')
            if (i > 0) m[s.substring(0, i)] = Severidad.valueOf(s.substring(i + 1))
        }
        return m
    }

    private fun guardarVisto(m: Map<String, Severidad>) {
        prefsInsights.edit().putStringSet("visto", m.map { "${it.key}=${it.value}" }.toSet()).apply()
    }

    private fun abrirPanel() {
        val insights = ultimosInsights
        guardarVisto(Visto.marcarVisto(cargarVisto(), insights))
        detenerCampanita()
        badgeCampanita.visibility = View.GONE
        mostrarPanel(insights)
    }

    private fun mostrarPanel(insights: List<Insight>) {
        val vista = LayoutInflater.from(this).inflate(R.layout.dialog_resumen, null)
        val rv = vista.findViewById<RecyclerView>(R.id.rvInsights)
        val vacio = vista.findViewById<View>(R.id.llResumenVacio)
        val tvHora = vista.findViewById<TextView>(R.id.tvHoraActualizacion)
        val tvVacio = vista.findViewById<TextView>(R.id.tvResumenVacio)
        rv.layoutManager = LinearLayoutManager(this)
        rvResumen = rv
        vacioResumen = vacio
        tvVacioResumen = tvVacio
        if (insights.isEmpty()) {
            rv.visibility = View.GONE
            vacio.visibility = View.VISIBLE
            tvVacio.text = if (calculando) "Calculando…" else "Todo en orden"
        } else {
            rv.visibility = View.VISIBLE
            vacio.visibility = View.GONE
            rv.adapter = ResumenAdapter(insights)
        }
        tvHora.text = "Actualizado: ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())}"

        val sheet = BottomSheetDialog(this)
        sheetResumen = sheet
        sheet.setContentView(vista)
        sheet.setOnDismissListener {
            sheetResumen = null
            rvResumen = null; vacioResumen = null; tvVacioResumen = null
            btnCampanita.requestFocus()
        }
        sheet.show()
    }

    private fun detenerCampanita() {
        if (::btnCampanita.isInitialized) {
            CampanaAnimator.detener(btnCampanita, animadorCampana)
        }
        animadorCampana = null
    }

    private fun textoAccion(i: Insight): String = when (i.tipo) {
        TipoInsight.RESPALDO -> "Ir a respaldo"
        TipoInsight.MERMAS -> "Ver mermas"
        else -> "Preguntar a Pérez AI"
    }

    private fun accion(i: Insight): () -> Unit = when (i.tipo) {
        TipoInsight.RESPALDO -> { { startActivity(Intent(this@ReportesActivity, AlmacenamientoActivity::class.java)) } }
        TipoInsight.MERMAS -> { { startActivity(Intent(this@ReportesActivity, MermasActivity::class.java)) } }
        else -> { { startActivity(Intent(this@ReportesActivity, ChatActivity::class.java).putExtra("pregunta", i.preguntaSugerida)) } }
    }

    inner class ResumenAdapter(private val items: List<Insight>) :
        RecyclerView.Adapter<ResumenAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val icono: ImageView = view.findViewById(R.id.ivSeveridad)
            val severidad: TextView = view.findViewById(R.id.tvSeveridad)
            val titulo: TextView = view.findViewById(R.id.tvTituloInsight)
            val detalle: TextView = view.findViewById(R.id.tvDetalleInsight)
            val preguntar: Button = view.findViewById(R.id.btnPreguntar)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_insight, parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val i = items[position]
            holder.titulo.text = i.titulo
            holder.detalle.text = i.detalle
            val (icono, color, etiqueta) = when (i.severidad) {
                Severidad.CRITICA -> Triple(R.drawable.ic_aviso_error, Color.parseColor("#B71C1C"), "CRÍTICO")
                Severidad.ATENCION -> Triple(R.drawable.ic_aviso_advertencia, Color.parseColor("#92400E"), "ATENCIÓN")
                Severidad.INFO -> Triple(R.drawable.ic_aviso_info, Color.parseColor("#2563EB"), "INFO")
                Severidad.POSITIVA -> Triple(R.drawable.ic_aviso_exito, Color.parseColor("#00793A"), "BIEN")
            }
            holder.icono.setImageResource(icono)
            holder.icono.setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN)
            holder.severidad.text = etiqueta
            holder.severidad.setTextColor(color)
            holder.itemView.contentDescription = "$etiqueta: ${i.titulo}. ${i.detalle}"

            // Sin pregunta sugerida (y sin navegación propia) no hay botón: no prometemos una respuesta que no existe.
            val tieneAccion = i.tipo == TipoInsight.RESPALDO || i.tipo == TipoInsight.MERMAS || i.preguntaSugerida.isNotBlank()
            holder.preguntar.visibility = if (tieneAccion) View.VISIBLE else View.GONE
            holder.preguntar.text = textoAccion(i)
            holder.preguntar.setOnClickListener { accion(i)() }
        }

        override fun getItemCount() = items.size
    }

    // ======================================================================
    // Gráfica
    // ======================================================================
    private fun configurarGrafico() {
        lineChart.description.isEnabled = false
        lineChart.setDrawGridBackground(false)
        lineChart.legend.isEnabled = false
        lineChart.setTouchEnabled(true)
        lineChart.isDragEnabled = true
        lineChart.setScaleEnabled(false)
        lineChart.setPinchZoom(false)

        val colorTextoSecundario = MaterialColors.getColor(lineChart, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY)
        val colorBorde = MaterialColors.getColor(lineChart, com.google.android.material.R.attr.colorOutlineVariant, Color.LTGRAY)

        val xAxis = lineChart.xAxis
        xAxis.position = XAxis.XAxisPosition.BOTTOM
        xAxis.axisMinimum = 6f
        xAxis.axisMaximum = 22f
        xAxis.granularity = 1f
        xAxis.isGranularityEnabled = true
        xAxis.setLabelCount(9, false)
        xAxis.setDrawGridLines(false)
        xAxis.textColor = colorTextoSecundario
        xAxis.valueFormatter = object : ValueFormatter() {
            override fun getAxisLabel(value: Float, axis: AxisBase?): String {
                val hora = value.toInt()
                if (hora < 6 || hora > 22) return ""
                return "$hora:00"
            }
        }

        val yAxisLeft = lineChart.axisLeft
        yAxisLeft.axisMinimum = 0f
        yAxisLeft.textColor = colorTextoSecundario
        yAxisLeft.gridColor = colorBorde
        yAxisLeft.setDrawGridLines(true)

        lineChart.axisRight.isEnabled = false
    }

    // ======================================================================
    // Carga de datos (resumen + lista + gráfico)
    // ======================================================================
    private fun cargarDatosDeReportes() {
        val gananciaDia = dbHelper.getGananciaDelDia(fechaFiltro)
        tvGananciaDia.text = "$${String.format(Locale.US, "%.2f", gananciaDia)}"

        val ventaDia = dbHelper.getVentaDelDia(fechaFiltro)
        tvVentaDia.text = "$${String.format(Locale.US, "%.2f", ventaDia)}"

        val devolucionesDia = dbHelper.getTotalDevolucionesDelDia(fechaFiltro)
        val devolucionesUnidades = dbHelper.getTotalDevolucionesUnidades(fechaFiltro)
        tvDevolucionesDia.text = if (devolucionesUnidades > 0) {
            "$${String.format(Locale.US, "%.2f", devolucionesDia)} ($devolucionesUnidades ${if (devolucionesUnidades == 1) "ud" else "uds"})"
        } else {
            "$0.00 (0 uds)"
        }

        cargarDatosGrafico()

        // Lista de caducidades: Vencidos (< hoy) y Próximos a caducar (entre hoy y los próximos 15 días)
        val todosLosProductos = dbHelper.getAllProductos()
        val hoy = LocalDate.now()
        val limite15Dias = hoy.plusDays(15)

        val listaProcesada = todosLosProductos
            .mapNotNull { prod ->
                val fechaCad = ProductoValidator.parsearFechaCaducidad(prod.fechaCaducidad) ?: return@mapNotNull null
                var productoProcesado = prod

                if (fechaCad.isBefore(hoy)) {
                    if (prod.stock > 0) {
                        dbHelper.registrarMerma(prod.idProducto, prod.stock, "Caducado")
                        productoProcesado = prod.copy(stock = 0)
                    }
                }

                if (!fechaCad.isAfter(limite15Dias)) {
                    Pair(productoProcesado, fechaCad)
                } else {
                    null
                }
            }
            .sortedBy { it.second }
            .map { it.first }

        listaCaducidad = listaProcesada

        val umbral = AssistantConfig(this).lowStockThreshold
        listaBajoStock = todosLosProductos.filter { it.stock <= umbral }.sortedBy { it.stock }

        cambiarModoTabla(modoTabla)
    }

    private fun exportarReportePdf() {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val paintTitulo = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val paintSubtitulo = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 11f
            typeface = Typeface.DEFAULT
        }

        val paintSeccion = Paint().apply {
            color = Color.parseColor("#2563EB")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val paintTexto = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.DEFAULT
        }

        val paintRojo = Paint().apply {
            color = Color.parseColor("#DC2626")
            textSize = 11f
            typeface = Typeface.DEFAULT
        }

        val paintAmbar = Paint().apply {
            color = Color.parseColor("#D97706")
            textSize = 11f
            typeface = Typeface.DEFAULT
        }

        val paintLinea = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        var y = 45f

        // Header
        canvas.drawText("ABARROTES PÉREZ - REPORTE DE VENTAS", 40f, y, paintTitulo)
        y += 20f

        val fechaHoyStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("Fecha de generación: $fechaHoyStr", 40f, y, paintSubtitulo)
        y += 15f
        canvas.drawText("Filtro de fecha del reporte: $fechaFiltro", 40f, y, paintSubtitulo)
        y += 20f

        canvas.drawLine(40f, y, 555f, y, paintLinea)
        y += 20f

        // Resumen total
        canvas.drawText("1. RESUMEN DE VENTAS Y GANANCIAS", 40f, y, paintSeccion)
        y += 20f

        val gananciaDia = dbHelper.getGananciaDelDia(fechaFiltro)
        val ventaDia = dbHelper.getVentaDelDia(fechaFiltro)
        val devolucionesDia = dbHelper.getTotalDevolucionesDelDia(fechaFiltro)
        val devolucionesUnidades = dbHelper.getTotalDevolucionesUnidades(fechaFiltro)

        canvas.drawText("• Total Ganancias del Día: $${String.format(Locale.US, "%.2f", gananciaDia)}", 50f, y, paintTexto)
        y += 18f
        canvas.drawText("• Total Ventas del Día: $${String.format(Locale.US, "%.2f", ventaDia)}", 50f, y, paintTexto)
        y += 18f
        canvas.drawText("• Total Devoluciones del Día: $${String.format(Locale.US, "%.2f", devolucionesDia)} ($devolucionesUnidades ${if (devolucionesUnidades == 1) "unidad" else "unidades"})", 50f, y, paintTexto)
        y += 22f

        canvas.drawLine(40f, y, 555f, y, paintLinea)
        y += 20f

        // Desglose de Ventas por hora
        canvas.drawText("2. DESGLOSE DE GANANCIAS POR HORA", 40f, y, paintSeccion)
        y += 20f

        val gananciasPorHora = dbHelper.getGananciasPorHoraDelDia(fechaFiltro)
        var hayVentas = false
        for (hora in 6..22) {
            val g = gananciasPorHora[hora] ?: 0f
            if (g > 0f) {
                hayVentas = true
                canvas.drawText("  $hora:00 hrs -> $${String.format(Locale.US, "%.2f", g)}", 50f, y, paintTexto)
                y += 16f
            }
        }
        if (!hayVentas) {
            canvas.drawText("  Sin ganancias registradas para las horas de este día.", 50f, y, paintSubtitulo)
            y += 16f
        }
        y += 15f

        canvas.drawLine(40f, y, 555f, y, paintLinea)
        y += 20f

        // Productos Vencidos y Próximos a Caducar
        canvas.drawText("3. PRODUCTOS VENCIDOS Y PRÓXIMOS A CADUCAR", 40f, y, paintSeccion)
        y += 20f

        val hoy = LocalDate.now()
        val todos = dbHelper.getAllProductos()
        val caducidades = todos.mapNotNull { prod ->
            val fecha = ProductoValidator.parsearFechaCaducidad(prod.fechaCaducidad)
            if (fecha != null) Pair(prod, fecha) else null
        }.sortedBy { it.second }

        if (caducidades.isEmpty()) {
            canvas.drawText("  No hay productos con fecha de caducidad registrada.", 50f, y, paintSubtitulo)
            y += 16f
        } else {
            for ((prod, fecha) in caducidades) {
                if (y > 800f) break
                val dias = ChronoUnit.DAYS.between(hoy, fecha).toInt()
                val estadoText = when {
                    dias < 0 -> "VENCIDO"
                    dias == 0 -> "VENCE HOY"
                    else -> "$dias días restantes"
                }
                val paintEst = if (dias <= 0) paintRojo else paintAmbar
                canvas.drawText("  • ${prod.nombre} (Stock: ${prod.stock}) - Cad: ${prod.fechaCaducidad} [$estadoText]", 50f, y, paintEst)
                y += 16f
            }
        }

        pdfDocument.finishPage(page)

        val nombreArchivo = "Reporte_Ventas_${fechaFiltro.replace("-", "")}.pdf"
        val cacheFile = File(cacheDir, nombreArchivo)

        try {
            FileOutputStream(cacheFile).use { out ->
                pdfDocument.writeTo(out)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, nombreArchivo)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uriDownloads = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uriDownloads != null) {
                    contentResolver.openOutputStream(uriDownloads)?.use { out ->
                        pdfDocument.writeTo(out)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val pubFile = File(downloadsDir, nombreArchivo)
                FileOutputStream(pubFile).use { out ->
                    pdfDocument.writeTo(out)
                }
            }

            Toast.makeText(this, "Reporte PDF guardado en Descargas", Toast.LENGTH_LONG).show()

            val fileUri = FileProvider.getUriForFile(this, "$packageName.fileprovider_pdf", cacheFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(fileUri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(Intent.createChooser(intent, "Abrir Reporte PDF"))

        } catch (e: Exception) {
            Toast.makeText(this, "Error al generar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        } finally {
            pdfDocument.close()
        }
    }

    private fun cargarDatosGrafico() {
        val gananciasPorHora = dbHelper.getGananciasPorHoraDelDia(fechaFiltro)
        val entries = ArrayList<Entry>()

        for (hora in 6..22) {
            val ganancia = gananciasPorHora[hora] ?: 0f
            entries.add(Entry(hora.toFloat(), ganancia))
        }

        val sinDatos = entries.all { it.y <= 0f }
        if (sinDatos) {
            lineChart.visibility = View.GONE
            llGraficaVacia.visibility = View.VISIBLE
        } else {
            llGraficaVacia.visibility = View.GONE
            lineChart.visibility = View.VISIBLE

            val colorPrimario = ContextCompat.getColor(this, R.color.reportes_azul)
            val colorSurface = MaterialColors.getColor(lineChart, com.google.android.material.R.attr.colorSurface, Color.WHITE)
            val colorOnSurface = MaterialColors.getColor(lineChart, com.google.android.material.R.attr.colorOnSurface, Color.BLACK)

            val dataSet = LineDataSet(entries, "Ganancias")
            dataSet.color = colorPrimario
            dataSet.setCircleColor(colorPrimario)
            dataSet.circleHoleColor = colorSurface
            dataSet.lineWidth = 2.5f
            dataSet.circleRadius = 4f
            dataSet.setDrawCircleHole(true)
            dataSet.valueTextSize = 10f
            dataSet.valueTextColor = colorOnSurface
            dataSet.setDrawFilled(true)
            dataSet.fillColor = colorPrimario
            dataSet.fillAlpha = 50
            dataSet.valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float): String {
                    return if (value > 0f) String.format(Locale.US, "$%.0f", value) else ""
                }
            }

            val lineData = LineData(dataSet)
            lineChart.data = lineData
            lineChart.notifyDataSetChanged()
            lineChart.invalidate()
        }
    }

    // ======================================================================
    // Diálogo de detalle + promoción
    // ======================================================================
    private fun mostrarDetalleProducto(producto: DatabaseHelper.Producto) {
        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.dialog_detalle_producto, null)

        val tvNombre = dialogView.findViewById<TextView>(R.id.tvNombreDetalle)
        val tvStock = dialogView.findViewById<TextView>(R.id.tvStockDetalle)
        val tvFecha = dialogView.findViewById<TextView>(R.id.tvFechaDetalle)
        val tvPrecioOriginal = dialogView.findViewById<TextView>(R.id.tvPrecioOriginal)
        val tvPrecioDescuento = dialogView.findViewById<TextView>(R.id.tvPrecioConDescuento)
        val btnPromocionar = dialogView.findViewById<Button>(R.id.btnPromocionar)
        val llPromocion = dialogView.findViewById<LinearLayout>(R.id.llPromocion)
        val etPorcentaje = dialogView.findViewById<EditText>(R.id.etPorcentaje)
        val btnAceptar = dialogView.findViewById<Button>(R.id.btnAceptarPromocion)
        val btnCancelar = dialogView.findViewById<Button>(R.id.btnCancelarPromocion)

        // ⚠ Ajusta 'producto.precio' al nombre real del campo en tu entidad Producto
        val precioOriginal = producto.precioVenta

        tvNombre.text = producto.nombre
        tvStock.text = "Stock: ${producto.stock}"
        tvFecha.text = "Caducidad: ${producto.fechaCaducidad}"
        tvPrecioOriginal.text = "Precio actual: $${String.format("%.2f", precioOriginal)}"
        llPromocion.visibility = View.GONE

        btnPromocionar.setOnClickListener {
            btnPromocionar.visibility = View.GONE
            Motion.fadeInUp(llPromocion, 6f * llPromocion.resources.displayMetrics.density)
            etPorcentaje.requestFocus()
        }

        // Mostrar el precio con descuento en tiempo real
        etPorcentaje.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val pct = s?.toString()?.toDoubleOrNull() ?: 0.0
                val nuevo = precioOriginal * (1 - pct / 100.0)
                tvPrecioDescuento.text =
                    "Precio con descuento: $${String.format("%.2f", nuevo)}"
            }
        })

        val dialog = MaterialAlertDialogBuilder(this)
            .setView(dialogView)
            .create()

        btnAceptar.setOnClickListener {
            val pct = etPorcentaje.text.toString().toDoubleOrNull()
            if (pct == null || pct < 0 || pct > 100) {
                Aviso.advertencia(this, "Porcentaje inválido", "Debe estar entre 0 y 100.")
                return@setOnClickListener
            }
            val nuevoPrecio = precioOriginal * (1 - pct / 100.0)

            // ⚠ Necesitas este método en DatabaseHelper (mira la nota al final)
            dbHelper.actualizarPrecioProducto(producto.idProducto, nuevoPrecio)

            Aviso.exito(
                this,
                "Precio actualizado",
                "${producto.nombre} · ${"$%.2f".format(nuevoPrecio)}"
            )

            dialog.dismiss()
            cargarDatosDeReportes()
        }

        btnCancelar.setOnClickListener { dialog.dismiss() }

        dialog.show()
    }

    // ======================================================================
    // Adapter reutilizado en la lista y en el diálogo de la campanita
    // ======================================================================
    private object ProductoDiff : DiffUtil.ItemCallback<DatabaseHelper.Producto>() {
        override fun areItemsTheSame(a: DatabaseHelper.Producto, b: DatabaseHelper.Producto) =
            a.idProducto == b.idProducto
        override fun areContentsTheSame(a: DatabaseHelper.Producto, b: DatabaseHelper.Producto) = a == b
    }

    private fun parseFechaCaducidad(s: String?): LocalDate? {
        return ProductoValidator.parsearFechaCaducidad(s)
    }

    private fun pintarInsignia(tv: TextView, ambar: Boolean) {
        if (ambar) {
            tv.setBackgroundResource(R.drawable.bg_insignia_ambar)
            tv.setTextColor(ContextCompat.getColor(tv.context, R.color.insignia_ambar_texto))
        } else {
            tv.setBackgroundResource(R.drawable.bg_insignia_roja)
            tv.setTextColor(ContextCompat.getColor(tv.context, R.color.insignia_roja_texto))
        }
    }

    private fun mostrarSelectorFecha() {
        val hoy = MaterialDatePicker.todayInUtcMilliseconds()
        val constraints = CalendarConstraints.Builder().setEnd(hoy).build()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setCalendarConstraints(constraints)
            .build()
        picker.addOnPositiveButtonClickListener { millis ->
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            fechaFiltro = String.format(
                Locale.US, "%04d-%02d-%02d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)
            )
            actualizarTextoFecha()
            cargarDatosDeReportes()
        }
        picker.show(supportFragmentManager, "fechaReporte")
    }

    private fun actualizarTextoFecha() {
        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        if (fechaFiltro == hoy) {
            tvFechaReporte.text = "Hoy"
        } else {
            try {
                val d = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(fechaFiltro)
                tvFechaReporte.text = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(d ?: Date())
            } catch (e: Exception) {
                tvFechaReporte.text = fechaFiltro
            }
        }
    }

    private fun cambiarModoTabla(modo: ModoTabla) {
        modoTabla = modo
        if (modo == ModoTabla.CADUCIDAD) {
            tvTituloTabla.text = "Caducidad próxima"
            tvColumnaDerecha.text = "Caducidad"
            rvCaducidad.adapter = CaducidadAdapter(listaCaducidad)
            llTablaVacia.visibility = if (listaCaducidad.isEmpty()) View.VISIBLE else View.GONE
            tvTextoVacio.text = "Nada por caducar"
        } else {
            tvTituloTabla.text = "Bajo stock"
            tvColumnaDerecha.text = "Stock"
            rvCaducidad.adapter = StockAdapter(listaBajoStock)
            llTablaVacia.visibility = if (listaBajoStock.isEmpty()) View.VISIBLE else View.GONE
            tvTextoVacio.text = "Todo el stock en orden"
        }
        marcarModoActivo()
    }

    private fun marcarModoActivo() {
        val activo = if (modoTabla == ModoTabla.CADUCIDAD) btnModoCaducidad else btnModoStock
        val inactivo = if (modoTabla == ModoTabla.CADUCIDAD) btnModoStock else btnModoCaducidad
        val gris = MaterialColors.getColor(btnModoCaducidad, com.google.android.material.R.attr.colorOnSurfaceVariant)
        activo.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1A2563EB"))
        activo.iconTint = ColorStateList.valueOf(Color.parseColor("#2563EB"))
        inactivo.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
        inactivo.iconTint = ColorStateList.valueOf(gris)
    }

    inner class CaducidadAdapter(list: List<DatabaseHelper.Producto>) :
        ListAdapter<DatabaseHelper.Producto, CaducidadAdapter.VH>(ProductoDiff) {

        init { submitList(list) }

        inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val tvNombre: TextView = itemView.findViewById(R.id.tvNombreCaducidad)
            val tvStock: TextView = itemView.findViewById(R.id.tvStockCaducidad)
            val tvInsignia: TextView = itemView.findViewById(R.id.tvInsigniaCaducidad)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_caducidad, parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val producto = getItem(position)
            holder.tvNombre.text = producto.nombre
            holder.tvStock.text = "Stock: ${producto.stock}"

            val fecha = parseFechaCaducidad(producto.fechaCaducidad)
            if (fecha == null) {
                holder.tvInsignia.text = producto.fechaCaducidad ?: "—"
                pintarInsignia(holder.tvInsignia, ambar = true)
            } else {
                val hoy = LocalDate.now()
                val dias = ChronoUnit.DAYS.between(hoy, fecha).toInt()
                when {
                    dias < 0 -> { holder.tvInsignia.text = "Vencido"; pintarInsignia(holder.tvInsignia, ambar = false) }
                    dias == 0 -> { holder.tvInsignia.text = "Vence hoy"; pintarInsignia(holder.tvInsignia, ambar = false) }
                    else -> { holder.tvInsignia.text = "$dias ${if (dias == 1) "día" else "días"}"; pintarInsignia(holder.tvInsignia, ambar = true) }
                }
            }
            holder.itemView.setOnClickListener { mostrarDetalleProducto(producto) }
        }
    }

    inner class StockAdapter(list: List<DatabaseHelper.Producto>) :
        ListAdapter<DatabaseHelper.Producto, StockAdapter.VH>(ProductoDiff) {

        init { submitList(list) }

        inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val tvNombre: TextView = itemView.findViewById(R.id.tvNombreStock)
            val tvCodigo: TextView = itemView.findViewById(R.id.tvCodigoStock)
            val tvInsignia: TextView = itemView.findViewById(R.id.tvInsigniaStock)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_stock, parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val producto = getItem(position)
            holder.tvNombre.text = producto.nombre
            holder.tvCodigo.text = "Código: ${producto.codigoBarras}"
            val u = producto.stock
            holder.tvInsignia.text = if (u == 1) "1 ud" else "$u uds"
            pintarInsignia(holder.tvInsignia, ambar = u > 0)
            holder.itemView.setOnClickListener { mostrarDetalleProducto(producto) }
        }
    }
}