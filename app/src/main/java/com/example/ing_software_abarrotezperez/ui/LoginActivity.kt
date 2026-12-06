package com.example.ing_software_abarrotezperez.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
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
    private lateinit var layoutHuella: LinearLayout
    private lateinit var layoutCredenciales: LinearLayout
    private lateinit var btnUsarHuella: Button
    private lateinit var btnUsarPassword: Button

    private var timerBloqueo: CountDownTimer? = null

    private companion object {
        const val MAX_INTENTOS = 3
        const val DURACION_BLOQUEO_MS = 60_000L   // 1 minuto
    }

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
        layoutHuella       = findViewById(R.id.layoutHuella)
        layoutCredenciales = findViewById(R.id.layoutCredenciales)
        btnUsarHuella      = findViewById(R.id.btnUsarHuella)
        btnUsarPassword    = findViewById(R.id.btnUsarPassword)

        findViewById<View>(R.id.ivHuella).setOnClickListener { mostrarPromptHuella() }
        btnUsarHuella.setOnClickListener { mostrarPromptHuella() }
        btnUsarPassword.setOnClickListener { mostrarCredenciales() }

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

        // La huella es el método principal. Si no está disponible (sin sensor o sin
        // huellas registradas) se muestra directo usuario y contraseña.
        if (huellaDisponible()) {
            mostrarHuella()
            if (savedInstanceState == null) {
                layoutHuella.post { mostrarPromptHuella() }
            }
        } else {
            mostrarCredenciales()
        }
    }

    // ─────────────────────────────────────────────
    //  HUELLA DIGITAL (método principal)
    // ─────────────────────────────────────────────

    private fun huellaDisponible(): Boolean =
        BiometricManager.from(this)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS

    private fun mostrarHuella() {
        layoutHuella.visibility = View.VISIBLE
        layoutCredenciales.visibility = View.GONE
    }

    private fun mostrarCredenciales() {
        layoutHuella.visibility = View.GONE
        layoutCredenciales.visibility = View.VISIBLE
        // Solo ofrecer volver a la huella si el teléfono la tiene disponible.
        btnUsarHuella.visibility = if (huellaDisponible()) View.VISIBLE else View.GONE
        verificarEstadoBloqueo()
    }

    private fun mostrarPromptHuella() {
        if (!huellaDisponible()) {
            mostrarCredenciales()
            return
        }

        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    entrarAlSistema()
                }

                // Cancelar, bloqueo del sensor, error de hardware o botón
                // "Usar usuario y contraseña": se pasa al método de respaldo.
                // (Un dedo no reconocido NO llega aquí: el sistema deja reintentar.)
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    mostrarCredenciales()
                    if (errorCode == BiometricPrompt.ERROR_LOCKOUT ||
                        errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT
                    ) {
                        tvError.text = "Huella bloqueada temporalmente. Usa tu usuario y contraseña."
                        Motion.fadeErrorIn(tvError)
                    }
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Abarrotes Pérez")
            .setSubtitle("Coloca tu dedo en el sensor para entrar")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText("Usar usuario y contraseña")
            .setConfirmationRequired(false)
            .build()

        prompt.authenticate(info)
    }

    /** Marca la sesión como iniciada y abre la pantalla principal (huella o contraseña). */
    private fun entrarAlSistema() {
        prefsSeguridad.edit()
            .putInt("failed_attempts", 0)
            .putLong("lockout_until_millis", 0L)
            .apply()

        getSharedPreferences("SesionApp", Context.MODE_PRIVATE)
            .edit().putBoolean("isLogged", true).apply()

        startActivity(Intent(this, MainActivity::class.java))
        finish()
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
            entrarAlSistema()
        } else {
            // Fallo de contraseña: a los 3 intentos fallidos se bloquea 1 minuto.
            val nuevosIntentos = prefsSeguridad.getInt("failed_attempts", 0) + 1

            if (nuevosIntentos >= MAX_INTENTOS) {
                val lockoutTimeMillis = System.currentTimeMillis() + DURACION_BLOQUEO_MS

                prefsSeguridad.edit()
                    .putInt("failed_attempts", 0)   // al terminar el minuto vuelve a tener 3 intentos
                    .putLong("lockout_until_millis", lockoutTimeMillis)
                    .apply()

                iniciarContadorRegresivo(DURACION_BLOQUEO_MS)
            } else {
                prefsSeguridad.edit()
                    .putInt("failed_attempts", nuevosIntentos)
                    .apply()

                val restantes = MAX_INTENTOS - nuevosIntentos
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