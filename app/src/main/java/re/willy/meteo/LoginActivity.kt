package re.willy.meteo

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import re.willy.meteo.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(Prefs.themeMode(this))
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { vue, insets ->
            val barres = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            vue.setPadding(barres.left, barres.top, barres.right, barres.bottom)
            insets
        }

        if (Prefs.hasCredentials(this)) {
            ouvrirApplication()
            return
        }
        binding.btnConnexion.setOnClickListener { connexion() }
    }

    private fun connexion() {
        val id = binding.identifiant.text.toString().trim()
        val mdp = binding.motdepasse.text.toString()
        if (id.isBlank() || mdp.isBlank()) {
            binding.erreur.text = "Saisis l'identifiant et le mot de passe"
            return
        }

        binding.btnConnexion.isEnabled = false
        binding.progress.visibility = View.VISIBLE
        binding.erreur.text = "Connexion…"

        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { Api.fetch("tout", id, mdp) }
                Prefs.saveCredentials(this@LoginActivity, id, mdp)
                ouvrirApplication()
            } catch (e: Exception) {
                binding.erreur.text = Errors.messageErreur(e)
            } finally {
                if (!isFinishing) {
                    binding.btnConnexion.isEnabled = true
                    binding.progress.visibility = View.GONE
                }
            }
        }
    }

    private fun ouvrirApplication() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
