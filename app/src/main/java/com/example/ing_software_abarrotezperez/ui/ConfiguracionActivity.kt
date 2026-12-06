package com.example.ing_software_abarrotezperez.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.Switch
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.cardview.widget.CardView
import android.widget.TextView
import com.example.ing_software_abarrotezperez.R
import com.example.ing_software_abarrotezperez.data.DatabaseHelper
import com.example.ing_software_abarrotezperez.data.DatosPrueba

class ConfiguracionActivity : AppCompatActivity() {

    // SharedPreferences donde se persiste la preferencia del usuario.
    // Se usa un nombre distinto al de sesión para no mezclar datos.
    private val PREFS_TEMA = "prefs_tema"
    private val KEY_MODO_OSCURO = "modo_oscuro"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_configuracion)

        // ── 1. Botón "Mi Perfil" — SIN CAMBIOS ───────────────────
        val cardMiPerfil = findViewById<CardView>(R.id.cardMiPerfil)
        cardMiPerfil.setOnClickListener {
            startActivity(Intent(this, PerfilActivity::class.java))
        }

        // ── 2. Botón "Almacenamiento" — SIN CAMBIOS ───────────────
        val cardAlmacenamiento = findViewById<CardView>(R.id.cardAlmacenamiento)
        cardAlmacenamiento.setOnClickListener {
            startActivity(Intent(this, AlmacenamientoActivity::class.java))
        }

        Motion.pressFeedback(cardMiPerfil)
        Motion.pressFeedback(cardAlmacenamiento)

        // ── 2b. Datos de prueba (1,000 productos _Prueba para el asistente) ──
        configurarDatosPrueba()

        // ── 3. Botón "Cerrar Sesión" — SIN CAMBIOS ────────────────
        val btnCerrarSesion = findViewById<Button>(R.id.btnCerrarSesion)
        btnCerrarSesion.setOnClickListener {
            val sharedPref = getSharedPreferences("SesionApp", Context.MODE_PRIVATE)
            sharedPref.edit().putBoolean("isLogged", false).apply()

            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finishAffinity()
        }

        // ── 4. Switch Modo Oscuro — NUEVO ─────────────────────────
        val switchModoOscuro = findViewById<Switch>(R.id.switchModoOscuro)

        // Leer la preferencia guardada y reflejarla en el switch
        // sin disparar el listener (por eso lo asignamos ANTES del listener)
        val modoOscuroActivo = getSharedPreferences(PREFS_TEMA, MODE_PRIVATE)
            .getBoolean(KEY_MODO_OSCURO, false)
        switchModoOscuro.isChecked = modoOscuroActivo

        // Escuchar cambios del usuario en tiempo real
        switchModoOscuro.setOnCheckedChangeListener { _, isChecked ->

            // 1. Guardar la preferencia para que persista entre sesiones
            getSharedPreferences(PREFS_TEMA, MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_MODO_OSCURO, isChecked)
                .apply()

            // 2. Aplicar el modo de forma global e inmediata a toda la app
            if (isChecked) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
            // La Activity se recrea automáticamente al cambiar el modo:
            // no hace falta llamar a recreate() manualmente.
        }
    }

    // ─────────────────────────────────────────────
    //  DATOS DE PRUEBA
    // ─────────────────────────────────────────────

    private val TEXTO_INICIAL_DATOS_PRUEBA =
        "1,000 productos y ~90 días de ventas para probar el asistente. Se identifican con _Prueba."

    private fun configurarDatosPrueba() {
        val btnCargar = findViewById<Button>(R.id.btnCargarDatosPrueba)
        val btnBorrar = findViewById<Button>(R.id.btnBorrarDatosPrueba)
        val tvEstado  = findViewById<TextView>(R.id.tvEstadoDatosPrueba)

        fun refrescarEstado() {
            Thread {
                val bd = DatabaseHelper(this).readableDatabase
                val n = DatosPrueba.contar(bd)
                val v = DatosPrueba.contarVentas(bd)
                runOnUiThread {
                    tvEstado.text = if (n > 0 || v > 0)
                        "Hay $n productos y $v ventas de prueba (_Prueba)."
                    else
                        TEXTO_INICIAL_DATOS_PRUEBA
                    btnBorrar.isEnabled = n > 0 || v > 0
                }
            }.start()
        }

        btnCargar.setOnClickListener {
            Dialogos.confirmar(
                this, "Cargar datos de prueba",
                "Se agregarán hasta 1,000 productos con la marca _Prueba y unos 90 días de historial de ventas. Lo que ya exista se omite.",
                "Cargar"
            ) {
                btnCargar.isEnabled = false
                Thread {
                    val resultado = runCatching {
                        DatosPrueba.cargar(this, DatabaseHelper(this).writableDatabase)
                    }
                    runOnUiThread {
                        btnCargar.isEnabled = true
                        resultado.onSuccess { r ->
                            if (r.productos > 0 || r.ventas > 0)
                                Aviso.exito(this, "Datos cargados", "${r.productos} productos y ${r.ventas} ventas de prueba.")
                            else Aviso.info(this, "Sin cambios", "Los datos de prueba ya estaban cargados.")
                        }.onFailure {
                            Aviso.error(this, "No se pudo cargar", it.message)
                        }
                        refrescarEstado()
                    }
                }.start()
            }
        }

        btnBorrar.setOnClickListener {
            Dialogos.confirmar(
                this, "Eliminar datos de prueba",
                "Se borrarán las ventas de prueba y los productos con la marca _Prueba que no tengan ventas, compras ni mermas reales. Tus datos reales no se tocan.",
                "Eliminar"
            ) {
                Thread {
                    val resultado = runCatching {
                        DatosPrueba.eliminar(DatabaseHelper(this).writableDatabase)
                    }
                    runOnUiThread {
                        resultado.onSuccess { r ->
                            Aviso.exito(this, "Datos eliminados", "${r.productos} productos y ${r.ventas} ventas de prueba.")
                        }.onFailure {
                            Aviso.error(this, "No se pudo eliminar", it.message)
                        }
                        refrescarEstado()
                    }
                }.start()
            }
        }

        refrescarEstado()
    }
}
