package com.example.ing_software_abarrotezperez.ui

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ing_software_abarrotezperez.R
import com.example.ing_software_abarrotezperez.data.DatabaseHelper
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import java.text.Collator
import java.util.Locale
import kotlin.math.ceil

class ListaInventarioActivity : AppCompatActivity() {

    private lateinit var rvInventario: RecyclerView
    private lateinit var etBuscar: EditText
    private lateinit var tvSinExistencias: TextView
    private lateinit var layoutPaginacion: View
    private lateinit var spElementosPorPagina: Spinner
    private lateinit var btnPaginaAnterior: MaterialButton
    private lateinit var btnPaginaSiguiente: MaterialButton
    private lateinit var tvPaginaInfo: TextView

    private lateinit var adapter: ProductoAdapter
    private lateinit var dbHelper: DatabaseHelper

    // Lista maestra intacta en memoria
    private var listaCompleta: MutableList<DatabaseHelper.Producto> = mutableListOf()
    // Lista de productos filtrada según búsqueda u ordenamiento
    private var listaFiltrada: MutableList<DatabaseHelper.Producto> = mutableListOf()

    private var elementosPorPagina = 10
    private var paginaActual = 1
    private var totalPaginas = 1

    private enum class CriterioOrden { RECIENTES, NOMBRE, PRECIO, STOCK }

    private var criterioOrden = CriterioOrden.RECIENTES
    private var descendente = true

    private val collator = Collator.getInstance(Locale("es", "MX")).apply {
        strength = Collator.PRIMARY
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lista_inventario)

        dbHelper = DatabaseHelper(this)
        rvInventario = findViewById(R.id.rvInventario)
        etBuscar = findViewById(R.id.etBuscar)
        tvSinExistencias = findViewById(R.id.tvSinExistencias)
        layoutPaginacion = findViewById(R.id.layoutPaginacion)
        spElementosPorPagina = findViewById(R.id.spElementosPorPagina)
        btnPaginaAnterior = findViewById(R.id.btnPaginaAnterior)
        btnPaginaSiguiente = findViewById(R.id.btnPaginaSiguiente)
        tvPaginaInfo = findViewById(R.id.tvPaginaInfo)

        rvInventario.layoutManager = LinearLayoutManager(this)

        verificarYFecundarProductos()
        configurarPaginacion()

        etBuscar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filtrarLista(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        configurarOrdenamiento()
    }

    private fun verificarYFecundarProductos() {
        val prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        val yaCargados = prefs.getBoolean("productos_cargados", false)

        if (!yaCargados) {
            dbHelper.insertar300ProductosDePrueba()
            prefs.edit().putBoolean("productos_cargados", true).apply()
            Aviso.info(this, "Productos de prueba cargados", "Se agregaron 300 productos de ejemplo.")
        }
    }

    override fun onResume() {
        super.onResume()
        cargarInventario()
    }

    private fun cargarInventario() {
        listaCompleta = dbHelper.getAllProductos().toMutableList()
        aplicarOrden()

        if (!::adapter.isInitialized) {
            adapter = ProductoAdapter(this, mutableListOf(), dbHelper)
            rvInventario.adapter = adapter
        }

        filtrarLista(etBuscar.text?.toString() ?: "")
    }

    private fun filtrarLista(textoBuscado: String) {
        val query = textoBuscado.trim()
        listaFiltrada = if (query.isEmpty()) {
            listaCompleta.toMutableList()
        } else {
            listaCompleta.filter { producto ->
                producto.nombre.contains(query, ignoreCase = true) ||
                        producto.codigoBarras.contains(query, ignoreCase = true)
            }.toMutableList()
        }

        paginaActual = 1
        actualizarVistaPaginada()
    }

    private fun configurarPaginacion() {
        val opcionesCantidades = arrayOf("10", "30", "50", "100", "Todos")
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, opcionesCantidades).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spElementosPorPagina.adapter = spinnerAdapter
        spElementosPorPagina.setSelection(0, false)

        spElementosPorPagina.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val seleccion = opcionesCantidades.getOrNull(position) ?: "10"
                val nuevaCantidad = if (seleccion == "Todos") Int.MAX_VALUE else (seleccion.toIntOrNull() ?: 10)
                if (elementosPorPagina != nuevaCantidad) {
                    elementosPorPagina = nuevaCantidad
                    paginaActual = 1
                    actualizarVistaPaginada()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        btnPaginaAnterior.setOnClickListener {
            if (elementosPorPagina != Int.MAX_VALUE && paginaActual > 1) {
                paginaActual--
                actualizarVistaPaginada()
                rvInventario.scrollToPosition(0)
            }
        }

        btnPaginaSiguiente.setOnClickListener {
            if (elementosPorPagina != Int.MAX_VALUE && paginaActual < totalPaginas) {
                paginaActual++
                actualizarVistaPaginada()
                rvInventario.scrollToPosition(0)
            }
        }
    }

    private fun actualizarVistaPaginada() {
        if (listaFiltrada.isEmpty()) {
            rvInventario.visibility = View.GONE
            layoutPaginacion.visibility = View.GONE
            tvSinExistencias.visibility = View.VISIBLE
            if (::adapter.isInitialized) {
                adapter.actualizarDatos(mutableListOf())
            }
            return
        }

        tvSinExistencias.visibility = View.GONE
        rvInventario.visibility = View.VISIBLE
        layoutPaginacion.visibility = View.VISIBLE

        if (elementosPorPagina == Int.MAX_VALUE) {
            totalPaginas = 1
            paginaActual = 1

            if (::adapter.isInitialized) {
                adapter.actualizarDatos(listaFiltrada.toMutableList())
            }

            tvPaginaInfo.text = "1 / 1"
            btnPaginaAnterior.isEnabled = false
            btnPaginaSiguiente.isEnabled = false
            return
        }

        totalPaginas = maxOf(1, ceil(listaFiltrada.size.toDouble() / elementosPorPagina).toInt())
        paginaActual = paginaActual.coerceIn(1, totalPaginas)

        val desdeIndice = ((paginaActual - 1) * elementosPorPagina).coerceIn(0, listaFiltrada.size)
        val hastaIndice = (desdeIndice + elementosPorPagina).coerceIn(desdeIndice, listaFiltrada.size)

        val paginaProductos = if (desdeIndice < hastaIndice) {
            listaFiltrada.subList(desdeIndice, hastaIndice).toMutableList()
        } else {
            mutableListOf()
        }

        if (::adapter.isInitialized) {
            adapter.actualizarDatos(paginaProductos)
        }

        tvPaginaInfo.text = "$paginaActual / $totalPaginas"
        btnPaginaAnterior.isEnabled = (paginaActual > 1)
        btnPaginaSiguiente.isEnabled = (paginaActual < totalPaginas)
    }

    private fun configurarOrdenamiento() {
        val autoOrden = findViewById<MaterialAutoCompleteTextView>(R.id.autoOrden)
        val btnInvertir = findViewById<Button>(R.id.btnInvertirOrden)

        val criterios = listOf(
            CriterioOrden.RECIENTES to "Más recientes",
            CriterioOrden.NOMBRE to "Nombre (A-Z)",
            CriterioOrden.PRECIO to "Precio",
            CriterioOrden.STOCK to "Stock"
        )
        val etiquetas = criterios.map { it.second }.toTypedArray()
        val ordenAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, etiquetas)
        autoOrden.setAdapter(ordenAdapter)
        autoOrden.setText("Más recientes", false)

        autoOrden.setOnClickListener {
            autoOrden.showDropDown()
        }
        autoOrden.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                autoOrden.showDropDown()
            }
        }

        autoOrden.setOnItemClickListener { _, _, position, _ ->
            val criterio = criterios[position].first
            if (criterio != criterioOrden) {
                criterioOrden = criterio
                descendente = when (criterio) {
                    CriterioOrden.RECIENTES, CriterioOrden.PRECIO, CriterioOrden.STOCK -> true
                    CriterioOrden.NOMBRE -> false
                }
            }
            aplicarOrden()
            filtrarLista(etBuscar.text?.toString() ?: "")
        }

        btnInvertir.setOnClickListener {
            descendente = !descendente
            aplicarOrden()
            filtrarLista(etBuscar.text?.toString() ?: "")
        }
    }

    private fun aplicarOrden() {
        val comparador: Comparator<DatabaseHelper.Producto> = when (criterioOrden) {
            CriterioOrden.RECIENTES -> compareBy { it.idProducto }
            CriterioOrden.NOMBRE -> Comparator { a, b -> collator.compare(a.nombre, b.nombre) }
            CriterioOrden.PRECIO -> compareBy { it.precioVenta }
            CriterioOrden.STOCK -> compareBy { it.stock }
        }
        listaCompleta.sortWith(if (descendente) comparador.reversed() else comparador)
    }
}