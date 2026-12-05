package com.example.ing_software_abarrotezperez.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ing_software_abarrotezperez.R
import com.example.ing_software_abarrotezperez.data.DatabaseHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import java.util.Locale

class DevolucionesActivity : AppCompatActivity() {

    private lateinit var dbHelper: DatabaseHelper
    private lateinit var rvVentas: RecyclerView
    private lateinit var etBuscar: EditText
    private lateinit var llVacio: View
    private lateinit var adapter: VentasHistorialAdapter

    private var listaVentasCompleta = listOf<DatabaseHelper.VentaConDetalles>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_devoluciones)

        dbHelper = DatabaseHelper(this)

        val btnRegresar = findViewById<ImageView>(R.id.btnRegresarDevoluciones)
        etBuscar = findViewById(R.id.etBuscarVenta)
        rvVentas = findViewById(R.id.rvVentasHistorial)
        llVacio = findViewById(R.id.llVentasVacio)

        btnRegresar.setOnClickListener { finish() }

        rvVentas.layoutManager = LinearLayoutManager(this)
        adapter = VentasHistorialAdapter(emptyList()) { venta ->
            mostrarDialogoDevolucion(venta)
        }
        rvVentas.adapter = adapter

        etBuscar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filtrarVentas(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        cargarVentas()
    }

    override fun onResume() {
        super.onResume()
        cargarVentas()
    }

    private fun cargarVentas() {
        listaVentasCompleta = dbHelper.getVentasConDetalles()
        filtrarVentas(etBuscar.text?.toString().orEmpty())
    }

    private fun filtrarVentas(query: String) {
        val q = query.trim().lowercase(Locale.getDefault())
        val filtradas = if (q.isEmpty()) {
            listaVentasCompleta
        } else {
            listaVentasCompleta.filter { venta ->
                "venta #${venta.idVenta}".contains(q) ||
                        "#${venta.idVenta}".contains(q) ||
                        venta.idVenta.toString() == q ||
                        venta.detalles.any { it.nombreProducto.lowercase(Locale.getDefault()).contains(q) }
            }
        }

        if (filtradas.isEmpty()) {
            rvVentas.visibility = View.GONE
            llVacio.visibility = View.VISIBLE
        } else {
            llVacio.visibility = View.GONE
            rvVentas.visibility = View.VISIBLE
            adapter.actualizar(filtradas)
        }
    }

    private fun mostrarDialogoDevolucion(venta: DatabaseHelper.VentaConDetalles) {
        val productosDevolvibles = venta.detalles.filter { it.cantidadDisponible > 0 }

        if (productosDevolvibles.isEmpty()) {
            Aviso.info(this, "Venta completada", "Todos los productos de la Venta #${venta.idVenta} ya fueron devueltos.")
            return
        }

        val vista = LayoutInflater.from(this).inflate(R.layout.dialog_procesar_devolucion, null)
        val tvTitulo = vista.findViewById<TextView>(R.id.tvTituloDevolucionDialog)
        val autoProd = vista.findViewById<MaterialAutoCompleteTextView>(R.id.autoProductosDevolucion)
        val etCantidad = vista.findViewById<TextInputEditText>(R.id.etCantidadDevolver)
        val rgMotivo = vista.findViewById<RadioGroup>(R.id.rgMotivoDevolucion)
        val rbBuenEstado = vista.findViewById<RadioButton>(R.id.rbBuenEstado)
        val btnCancelar = vista.findViewById<Button>(R.id.btnCancelarDevolucion)
        val btnConfirmar = vista.findViewById<Button>(R.id.btnConfirmarDevolucion)

        tvTitulo.text = "Devolución - Venta #${venta.idVenta}"

        val opciones = productosDevolvibles.map {
            "${it.nombreProducto} (Disp: ${it.cantidadDisponible} de ${it.cantidad}) · $${String.format(Locale.US, "%.2f", it.precioUnitario)}"
        }

        val adapterSpinner = ArrayAdapter(this, android.R.layout.simple_list_item_1, opciones)
        autoProd.setAdapter(adapterSpinner)

        var itemSeleccionado: DatabaseHelper.DetalleVentaItem = productosDevolvibles[0]
        autoProd.setText(opciones[0], false)

        autoProd.setOnItemClickListener { _, _, position, _ ->
            itemSeleccionado = productosDevolvibles[position]
            etCantidad.setText("1")
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setView(vista)
            .create()

        btnCancelar.setOnClickListener { dialog.dismiss() }

        btnConfirmar.setOnClickListener {
            val cantTexto = etCantidad.text?.toString()?.trim().orEmpty()
            val cantDevolver = cantTexto.toIntOrNull()

            if (cantDevolver == null || cantDevolver <= 0) {
                Toast.makeText(this, "Ingresa una cantidad mayor a 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (cantDevolver > itemSeleccionado.cantidadDisponible) {
                Toast.makeText(this, "La cantidad máxima a devolver es ${itemSeleccionado.cantidadDisponible}", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val enBuenEstado = rbBuenEstado.isChecked
            val montoADevolver = cantDevolver * itemSeleccionado.precioUnitario

            val exito = dbHelper.procesarDevolucion(
                idVenta = venta.idVenta,
                idDetalleVenta = itemSeleccionado.idDetalleVenta,
                idProducto = itemSeleccionado.idProducto,
                cantidadDevolver = cantDevolver,
                montoADevolver = montoADevolver,
                enBuenEstado = enBuenEstado
            )

            if (exito) {
                val mensajeTipo = if (enBuenEstado) "reintegrado al stock" else "registrado como merma"
                Aviso.exito(
                    this,
                    "Devolución procesada",
                    "$cantDevolver x ${itemSeleccionado.nombreProducto} ($mensajeTipo)"
                )
                dialog.dismiss()
                cargarVentas()
            } else {
                Aviso.error(this, "Error de devolución", "No se pudo procesar la devolución. Intenta de nuevo.")
            }
        }

        dialog.show()
    }

    private inner class VentasHistorialAdapter(
        private var items: List<DatabaseHelper.VentaConDetalles>,
        private val onClickDevolver: (DatabaseHelper.VentaConDetalles) -> Unit
    ) : RecyclerView.Adapter<VentasHistorialAdapter.VH>() {

        fun actualizar(nuevos: List<DatabaseHelper.VentaConDetalles>) {
            items = nuevos
            notifyDataSetChanged()
        }

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val tvFolio: TextView = v.findViewById(R.id.tvFolioVenta)
            val tvTotal: TextView = v.findViewById(R.id.tvTotalVentaHistorial)
            val tvFecha: TextView = v.findViewById(R.id.tvFechaVentaHistorial)
            val tvDetalles: TextView = v.findViewById(R.id.tvDetallesProductosHistorial)
            val btnDevolver: Button = v.findViewById(R.id.btnProcesarDevolucion)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_venta_historial, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val venta = items[position]
            holder.tvFolio.text = "Venta #${venta.idVenta}"
            holder.tvTotal.text = String.format(Locale.US, "$%.2f", venta.total)
            holder.tvFecha.text = venta.fecha

            val sb = StringBuilder()
            for (d in venta.detalles) {
                sb.append("• ${d.cantidad}x ${d.nombreProducto}")
                if (d.cantidadDevuelta > 0) {
                    sb.append(" (${d.cantidadDevuelta} devuelto)")
                }
                sb.append("\n")
            }
            holder.tvDetalles.text = sb.toString().trimEnd()

            val disponible = venta.detalles.any { it.cantidadDisponible > 0 }
            holder.btnDevolver.isEnabled = disponible
            holder.btnDevolver.alpha = if (disponible) 1.0f else 0.5f
            holder.btnDevolver.text = if (disponible) "Devolver / Cambiar" else "Devolución Completa"

            holder.btnDevolver.setOnClickListener { onClickDevolver(venta) }
        }

        override fun getItemCount(): Int = items.size
    }
}