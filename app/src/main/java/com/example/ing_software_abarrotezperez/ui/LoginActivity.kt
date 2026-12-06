package com.example.ing_software_abarrotezperez.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.ing_software_abarrotezperez.MainActivity
import com.example.ing_software_abarrotezperez.R
import com.google.android.material.textfield.TextInputEditText
import java.util.Locale

class LoginActivity : AppCompatActivity() {

    private val usuarios = mapOf(
        "admin" to "1234",
        "saul"  to "perez123"
    )

    private lateinit var etUsuario: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var btnEntrar: Button
    private lateinit var tvError: TextView

    private var timerBloqueo: CountDownTimer? = null

    private val prefsSeguridad by lazy {
        getSharedPreferences("LoginSecurity", Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedPref   = getSharedPreferences("SesionApp", Context.MODE_PRIVATE)
        val estaLogueado = sharedPref.getBoolean("isLogged", false)

        if (estaLogueado) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_login)

        etUsuario  = findViewById(R.id.etUsuario)
        etPassword = findViewById(R.id.etPassword)
        btnEntrar  = findViewById(R.id.btnEntrar)
        tvError    = findViewById(R.id.tvError)

        btnEntrar.setOnClickListener {
            validarLogin(etUsuario.text.toString().trim(), etPassword.text.toString(), tvError)
        }

        etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                if (btnEntrar.isEnabled) {
                    validarLogin(etUsuario.text.toString().trim(), etPassword.text.toString(), tvError)
                }
                true
            } else false
        }
    }

    override fun onResume() {
        super.onResume()
        verificarEstadoBloqueo()
    }

    override fun onStop() {
        super.onStop()
        timerBloqueo?.cancel()
    }

    private fun verificarEstadoBloqueo() {
        timerBloqueo?.cancel()
        val lockoutUntil = prefsSeguridad.getLong("lockout_until_millis", 0L)
        val now = System.currentTimeMillis()

        if (now < lockoutUntil) {
            val remainingMillis = lockoutUntil - now
            iniciarContadorRegresivo(remainingMillis)
        } else {
            if (lockoutUntil > 0L) {
                prefsSeguridad.edit().putLong("lockout_until_millis", 0L).apply()
            }
            btnEntrar.isEnabled = true
            btnEntrar.alpha = 1.0f
        }
    }

    private fun iniciarContadorRegresivo(durationMillis: Long) {
        btnEntrar.isEnabled = false
        btnEntrar.alpha = 0.5f

        timerBloqueo = object : CountDownTimer(durationMillis, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val totalSegundos = millisUntilFinished / 1000
                val minutos = totalSegundos / 60
                val segundos = totalSegundos % 60
                val tiempoTexto = String.format(Locale.US, "%02d:%02d", minutos, segundos)
                tvError.visibility = View.VISIBLE
                tvError.alpha = 1f
                tvError.text = "Acceso bloqueado por intentos fallidos.\nReintenta en $tiempoTexto"
            }

            override fun onFinish() {
                prefsSeguridad.edit().putLong("lockout_until_millis", 0L).apply()
                btnEntrar.isEnabled = true
                btnEntrar.alpha = 1.0f
                tvError.text = "Puedes intentar iniciar sesión de nuevo."
            }
        }.start()
    }

    private fun validarLogin(usuario: String, password: String, tvError: TextView) {
        val lockoutUntil = prefsSeguridad.getLong("lockout_until_millis", 0L)
        val now = System.currentTimeMillis()
        if (now < lockoutUntil) {
            verificarEstadoBloqueo()
            return
        }

        val passwordEsperada = usuarios[usuario]

        if (passwordEsperada != null && passwordEsperada == password) {
            // Login exitoso: reiniciar contadores
            prefsSeguridad.edit()
                .putInt("failed_attempts", 0)
                .putInt("penalty_level", 0)
                .putLong("lockout_until_millis", 0L)
                .apply()

            val sharedPref = getSharedPreferences("SesionApp", Context.MODE_PRIVATE)
            sharedPref.edit().putBoolean("isLogged", true).apply()

            startActivity(Intent(this, MainActivity::class.java))
            finish()
        } else {
            // Fallo de contraseña
            val intentosAnteriores = prefsSeguridad.getInt("failed_attempts", 0)
            val nuevosIntentos = intentosAnteriores + 1
            val nivelPenalizacion = prefsSeguridad.getInt("penalty_level", 0)

            if (nuevosIntentos % 3 == 0) {
                val nuevoNivel = nivelPenalizacion + 1
                val minutosBloqueo = nuevoNivel * 5
                val lockoutTimeMillis = System.currentTimeMillis() + (minutosBloqueo * 60 * 1000L)

                prefsSeguridad.edit()
                    .putInt("failed_attempts", nuevosIntentos)
                    .putInt("penalty_level", nuevoNivel)
                    .putLong("lockout_until_millis", lockoutTimeMillis)
                    .apply()

                iniciarContadorRegresivo(minutosBloqueo * 60 * 1000L)
            } else {
                prefsSeguridad.edit()
                    .putInt("failed_attempts", nuevosIntentos)
                    .apply()

                val restantes = 3 - (nuevosIntentos % 3)
                tvError.text = "Usuario o contraseña incorrectos. Intentos restantes: $restantes"
                Motion.fadeErrorIn(tvError)
            }
        }
    }

    override fun onBackPressed() {
        super.onBackPressed()
        finishAffinity()
    }
}