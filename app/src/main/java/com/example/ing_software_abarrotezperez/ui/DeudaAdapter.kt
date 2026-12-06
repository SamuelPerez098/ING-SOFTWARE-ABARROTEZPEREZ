package com.example.ing_software_abarrotezperez.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.ing_software_abarrotezperez.R
import com.example.ing_software_abarrotezperez.data.DatabaseHelper
import java.text.SimpleDateFormat
import java.util.Locale

class DeudaAdapter(
    private var fiados: List<DatabaseHelper.Fiado>
) : RecyclerView.Adapter<DeudaAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTitulo: TextView = view.findViewById(R.id.tvDeudaTitulo)
        val tvConcepto: TextView = view.findViewById(R.id.tvDeudaConcepto)
        val tvFecha: TextView = view.findViewById(R.id.tvDeudaFecha)
        val tvMonto: TextView = view.findViewById(R.id.tvDeudaMonto)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_deuda, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val fiado = fiados[position]
        val concepto = fiado.descripcion.trim()

        holder.tvTitulo.text = "Deuda #${position + 1}"
        holder.tvConcepto.text = concepto.ifEmpty { "Sin concepto registrado" }
        holder.tvMonto.text = "$${"%.2f".format(fiado.saldoPendiente)}"

        val fechaTexto = formatearFecha(fiado.fecha)
        if (fechaTexto.isEmpty()) {
            holder.tvFecha.visibility = View.GONE
        } else {
            holder.tvFecha.visibility = View.VISIBLE
            holder.tvFecha.text = fechaTexto
        }
    }

    override fun getItemCount() = fiados.size

    fun actualizar(nuevosFiados: List<DatabaseHelper.Fiado>) {
        fiados = nuevosFiados
        notifyDataSetChanged()
    }

    private fun formatearFecha(raw: String): String {
        val limpia = raw.trim()
        if (limpia.isEmpty()) return ""
        val formatos = listOf(
            "yyyy-MM-dd HH:mm:ss" to "dd/MM/yyyy · HH:mm",
            "yyyy-MM-dd HH:mm" to "dd/MM/yyyy · HH:mm",
            "yyyy-MM-dd" to "dd/MM/yyyy"
        )
        for ((entrada, salida) in formatos) {
            try {
                val parser = SimpleDateFormat(entrada, Locale.getDefault()).apply { isLenient = false }
                val date = parser.parse(limpia)
                if (date != null) {
                    return SimpleDateFormat(salida, Locale.getDefault()).format(date)
                }
            } catch (_: Exception) {
                // Intentar siguiente formato conocido
            }
        }
        return limpia
    }
}
