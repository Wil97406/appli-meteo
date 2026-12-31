package re.willy.meteo

import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import re.willy.meteo.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()
    private var sectionCourante: Section? = null

    private val settingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(Prefs.themeMode(this))
        super.onCreate(savedInstanceState)
        if (!Prefs.hasCredentials(this)) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { vue, insets ->
            val barres = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            vue.setPadding(barres.left, barres.top, barres.right, barres.bottom)
            insets
        }

        binding.toolbar.inflateMenu(R.menu.top_bar)
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_settings -> {
                    settingsLauncher.launch(Intent(this, SettingsActivity::class.java))
                    true
                }
                R.id.action_history -> {
                    afficherSection(Section.HISTORIQUE)
                    true
                }
                else -> false
            }
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            val section = when (item.itemId) {
                R.id.section_rain -> Section.PLUIE
                R.id.section_wind -> Section.VENT
                R.id.section_pressure -> Section.PRESSION
                R.id.section_sun -> Section.SOLEIL
                else -> Section.TEMPERATURE
            }
            afficherSection(section)
            true
        }
        afficherSection(Section.TEMPERATURE)
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) viewModel.startRefresh()
    }

    override fun onPause() {
        viewModel.stopRefresh()
        super.onPause()
    }

    private fun afficherSection(section: Section) {
        if (sectionCourante == section) return
        sectionCourante = section

        val (titre, itemId) = when (section) {
            Section.TEMPERATURE -> Pair(getString(R.string.section_temp), R.id.section_temp)
            Section.PLUIE -> Pair(getString(R.string.section_rain), R.id.section_rain)
            Section.VENT -> Pair(getString(R.string.section_wind), R.id.section_wind)
            Section.PRESSION -> Pair(getString(R.string.section_pressure), R.id.section_pressure)
            Section.SOLEIL -> Pair(getString(R.string.section_sun), R.id.section_sun)
            Section.HISTORIQUE -> Pair(getString(R.string.section_history), 0)
        }
        binding.toolbar.title = "Météo Castellar · $titre"
        if (itemId != 0 && binding.bottomNav.selectedItemId != itemId) {
            binding.bottomNav.selectedItemId = itemId
        }

        val fragment = if (section == Section.HISTORIQUE) {
            HistoireFragment()
        } else {
            MeteoSectionFragment.newInstance(section)
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }
}
