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
import re.willy.meteo.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(Prefs.themeMode(this))
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { vue, insets ->
            val barres = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            vue.setPadding(barres.left, barres.top, barres.right, barres.bottom)
            insets
        }

        when (Prefs.themeMode(this)) {
            AppCompatDelegate.MODE_NIGHT_NO -> binding.themeLight.isChecked = true
            AppCompatDelegate.MODE_NIGHT_YES -> binding.themeDark.isChecked = true
            else -> binding.themeAuto.isChecked = true
        }
        binding.animationsCheckbox.isChecked = Prefs.animationsEnabled(this)

        binding.themeGroup.setOnCheckedChangeListener { _, id ->
            val mode = when (id) {
                R.id.theme_light -> AppCompatDelegate.MODE_NIGHT_NO
                R.id.theme_dark -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            Prefs.setThemeMode(this, mode)
            AppCompatDelegate.setDefaultNightMode(mode)
            setResult(RESULT_OK)
        }
        binding.animationsCheckbox.setOnCheckedChangeListener { _, checked ->
            Prefs.setAnimationsEnabled(this, checked)
            setResult(RESULT_OK)
        }
        binding.btnTest.setOnClickListener { testerConnexion() }
        binding.btnLogout.setOnClickListener { deconnexion() }

        val version = packageManager.getPackageInfo(packageName, 0).versionName
        binding.version.text = getString(R.string.version) + " " + version
    }

    private fun testerConnexion() {
        val credentials = Prefs.credentials(this)
        if (credentials == null) {
            binding.settingsStatus.text = "Identifiants absents"
            return
        }
        binding.btnTest.isEnabled = false
        binding.settingsStatus.text = "Test en cours…"
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    Api.fetch("tout", credentials.first, credentials.second)
                }
                binding.settingsStatus.text = "Connexion réussie"
            } catch (e: Exception) {
                binding.settingsStatus.text = when (e) {
                    is ApiException -> "Échec de connexion (" + e.code + ")"
                    else -> "Réseau indisponible"
                }
            } finally {
                binding.btnTest.isEnabled = true
            }
        }
    }

    private fun deconnexion() {
        Prefs.clearCredentials(this)
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
