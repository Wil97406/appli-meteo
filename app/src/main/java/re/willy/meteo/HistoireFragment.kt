package re.willy.meteo

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

class HistoireFragment : Fragment() {

    private val viewModel: HistoireViewModel by activityViewModels()
    private val fuseau = TimeZone.getTimeZone("Europe/Paris")

    private lateinit var tabs: TabLayout
    private lateinit var container: FrameLayout
    private lateinit var status: TextView
    private lateinit var vueHist: View
    private lateinit var vueArch: View
    private lateinit var vueSynth: View

    private var capteur = "temp"
    private var periode = "jour"
    private val calendrier = Calendar.getInstance(fuseau, Locale.FRANCE)
    private var histCharge = false
    private lateinit var canvas: HistoriqueCanvasView
    private lateinit var dateLabel: TextView
    private lateinit var histInfo: TextView
    private lateinit var swipeHist: SwipeRefreshLayout

    private val archiveMois = Calendar.getInstance(fuseau, Locale.FRANCE)
    private var archiveNuit = false
    private var archCharge = false
    private lateinit var moisLabel: TextView
    private lateinit var archivesListe: LinearLayout
    private lateinit var swipeArch: SwipeRefreshLayout

    private var syntheseVue = "semaine"
    private var synthCharge = false
    private var synthesePeriodes: List<SynthesePeriode> = emptyList()
    private var syntheseIndex = 0
    private lateinit var synthesePeriodeLabel: TextView
    private lateinit var syntheseListe: LinearLayout
    private lateinit var swipeSynth: SwipeRefreshLayout
    private lateinit var btnSynthPrec: ImageButton
    private lateinit var btnSynthSuiv: ImageButton

    private val fmtDate = SimpleDateFormat("yyyy-MM-dd", Locale.FRANCE).apply { timeZone = fuseau }
    private val fmtMois = SimpleDateFormat("yyyy-MM", Locale.FRANCE).apply { timeZone = fuseau }
    private val fmtMoisLong = SimpleDateFormat("MMMM yyyy", Locale.FRANCE).apply { timeZone = fuseau }
    private val fmtJourLong = SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).apply { timeZone = fuseau }
    private val fmtCourt = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).apply { timeZone = fuseau }
    private val fmtJour = SimpleDateFormat("EEEE d", Locale.FRANCE).apply { timeZone = fuseau }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val racine = inflater.inflate(R.layout.fragment_histoire, container, false)
        tabs = racine.findViewById(R.id.histoire_tabs)
        this.container = racine.findViewById(R.id.histoire_container)
        status = racine.findViewById(R.id.histoire_status)

        vueHist = inflater.inflate(R.layout.vue_historique, this.container, false)
        vueArch = inflater.inflate(R.layout.vue_archives, this.container, false)
        vueSynth = inflater.inflate(R.layout.vue_synthese, this.container, false)
        this.container.addView(vueHist)
        this.container.addView(vueArch)
        this.container.addView(vueSynth)

        initialiserHistorique()
        initialiserArchives()
        initialiserSynthese()

        tabs.addTab(tabs.newTab().setText("Historique"))
        tabs.addTab(tabs.newTab().setText("Archives"))
        tabs.addTab(tabs.newTab().setText("Synthèse"))
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) { afficherVue(tab.position) }
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) { recharger(tab.position) }
        })
        status.setOnClickListener { recharger(tabs.selectedTabPosition) }
        afficherVue(0)
        return racine
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    status.visibility = if (state.error == null) View.GONE else View.VISIBLE
                    status.text = state.error?.plus(" · toucher pour réessayer")
                    swipeHist.isRefreshing = state.loading && vueHist.visibility == View.VISIBLE
                    swipeArch.isRefreshing = state.loading && vueArch.visibility == View.VISIBLE
                    swipeSynth.isRefreshing = state.loading && vueSynth.visibility == View.VISIBLE
                    state.historique?.let {
                        canvas.rendre(it, capteur, periode)
                        histInfo.text = resumeHist(it)
                    }
                    state.archives?.let { remplirArchives(it) }
                    state.synthese?.let { remplirSynthese(it) }
                }
            }
        }
    }

    private fun afficherVue(position: Int) {
        vueHist.visibility = if (position == 0) View.VISIBLE else View.GONE
        vueArch.visibility = if (position == 1) View.VISIBLE else View.GONE
        vueSynth.visibility = if (position == 2) View.VISIBLE else View.GONE
        when (position) {
            0 -> if (!histCharge) chargerHist()
            1 -> if (!archCharge) chargerArchives()
            2 -> if (!synthCharge) chargerSynthese()
        }
    }

    private fun recharger(position: Int) {
        when (position) {
            0 -> chargerHist()
            1 -> chargerArchives()
            2 -> chargerSynthese()
        }
    }

    private fun initialiserHistorique() {
        canvas = vueHist.findViewById(R.id.historique_canvas)
        dateLabel = vueHist.findViewById(R.id.date_label)
        histInfo = vueHist.findViewById(R.id.historique_info)
        swipeHist = vueHist.findViewById(R.id.swipe_historique)
        swipeHist.setOnRefreshListener { chargerHist() }

        val chips = listOf(
            vueHist.findViewById<Chip>(R.id.chip_temp) to "temp",
            vueHist.findViewById<Chip>(R.id.chip_vent) to "vent",
            vueHist.findViewById<Chip>(R.id.chip_pluie) to "pluie",
            vueHist.findViewById<Chip>(R.id.chip_pression) to "pression",
            vueHist.findViewById<Chip>(R.id.chip_humidite) to "humidite",
            vueHist.findViewById<Chip>(R.id.chip_uv) to "uv"
        )
        chips.forEach { (chip, cle) ->
            chip.setOnCheckedChangeListener { _, coche ->
                if (!coche) return@setOnCheckedChangeListener
                chips.forEach { (autre, _) -> if (autre != chip) autre.isChecked = false }
                capteur = cle
                if (histCharge) chargerHist()
            }
        }
        val chipJour = vueHist.findViewById<Chip>(R.id.chip_jour)
        val chipMois = vueHist.findViewById<Chip>(R.id.chip_mois)
        chipJour.setOnCheckedChangeListener { _, coche ->
            if (!coche) return@setOnCheckedChangeListener
            chipMois.isChecked = false
            periode = "jour"
            if (histCharge) chargerHist()
        }
        chipMois.setOnCheckedChangeListener { _, coche ->
            if (!coche) return@setOnCheckedChangeListener
            chipJour.isChecked = false
            periode = "mois"
            if (histCharge) chargerHist()
        }
        vueHist.findViewById<View>(R.id.btn_date_prec).setOnClickListener { decalerDate(-1) }
        vueHist.findViewById<View>(R.id.btn_date_suiv).setOnClickListener { decalerDate(1) }
    }

    private fun decalerDate(sens: Int) {
        val champ = if (periode == "jour") Calendar.DAY_OF_YEAR else Calendar.MONTH
        calendrier.add(champ, sens)
        val maintenant = Calendar.getInstance(fuseau, Locale.FRANCE)
        val limite = (maintenant.clone() as Calendar).apply { add(Calendar.MONTH, -12) }
        if (calendrier.after(maintenant) || calendrier.before(limite)) {
            calendrier.add(champ, -sens)
            return
        }
        chargerHist()
    }

    private fun chargerHist() {
        histCharge = true
        dateLabel.text = if (periode == "jour") fmtJourLong.format(calendrier.time) else fmtMoisLong.format(calendrier.time)
        viewModel.chargerHistorique(capteur, periode, fmtDate.format(calendrier.time))
    }

    private fun resumeHist(data: HistoriqueData): String {
        data.erreur?.let { return it }
        val valeurs = data.items.filter { !it.nul }.mapNotNull { if (capteur == "pluie") it.sum else it.av }
        if (valeurs.isEmpty()) return "Aucune mesure sur cette période"
        val unite = uniteCapteur(capteur)
        return if (capteur == "pluie") {
            "Cumul " + Formatters.format(valeurs.sum().toFloat(), 1, unite)
        } else {
            "Min " + Formatters.format(valeurs.min().toFloat(), 1, unite) +
                " · Moy " + Formatters.format(valeurs.average().toFloat(), 1, unite) +
                " · Max " + Formatters.format(valeurs.max().toFloat(), 1, unite)
        }
    }

    private fun uniteCapteur(cle: String): String = when (cle) {
        "temp" -> "°C"
        "vent" -> "km/h"
        "pluie" -> "mm"
        "pression" -> "hPa"
        "humidite" -> "%"
        else -> ""
    }

    private fun initialiserArchives() {
        moisLabel = vueArch.findViewById(R.id.mois_label)
        archivesListe = vueArch.findViewById(R.id.archives_liste)
        swipeArch = vueArch.findViewById(R.id.swipe_archives)
        swipeArch.setOnRefreshListener { chargerArchives() }
        vueArch.findViewById<View>(R.id.btn_mois_prec).setOnClickListener { decalerMois(-1) }
        vueArch.findViewById<View>(R.id.btn_mois_suiv).setOnClickListener { decalerMois(1) }
        val chipJour = vueArch.findViewById<Chip>(R.id.chip_archive_jour)
        val chipNuit = vueArch.findViewById<Chip>(R.id.chip_archive_nuit)
        chipJour.setOnCheckedChangeListener { _, coche ->
            if (!coche) return@setOnCheckedChangeListener
            chipNuit.isChecked = false
            archiveNuit = false
            if (archCharge) chargerArchives()
        }
        chipNuit.setOnCheckedChangeListener { _, coche ->
            if (!coche) return@setOnCheckedChangeListener
            chipJour.isChecked = false
            archiveNuit = true
            if (archCharge) chargerArchives()
        }
    }

    private fun decalerMois(sens: Int) {
        archiveMois.add(Calendar.MONTH, sens)
        val maintenant = Calendar.getInstance(fuseau, Locale.FRANCE)
        if (archiveMois.after(maintenant)) {
            archiveMois.add(Calendar.MONTH, -sens)
            return
        }
        chargerArchives()
    }

    private fun chargerArchives() {
        archCharge = true
        moisLabel.text = fmtMoisLong.format(archiveMois.time).replaceFirstChar { it.uppercase() }
        viewModel.chargerArchives(fmtMois.format(archiveMois.time), if (archiveNuit) "nuit" else "jour")
    }

    private fun remplirArchives(data: ArchivesData) {
        archivesListe.removeAllViews()
        if (data.jours.isEmpty()) {
            ajouterTexte(archivesListe, "Aucune archive pour ce mois.")
            return
        }
        for (jour in data.jours) {
            val cal = archiveMois.clone() as Calendar
            cal.set(Calendar.DAY_OF_MONTH, jour.j)
            val contenu = StringBuilder()
            contenu.append("Temp. ").append(formatNullable(jour.tempMin)).append(" / ").append(formatNullable(jour.tempMax)).append(" °C")
            if (jour.tempMinHeure != null || jour.tempMaxHeure != null) {
                contenu.append("  (").append(jour.tempMinHeure ?: "–").append(" / ").append(jour.tempMaxHeure ?: "–").append(")")
            }
            contenu.append('\n').append("Pluie ").append(formatNullable(jour.pluieCumul)).append(" mm · Rafale ").append(formatNullable(jour.rafaleMax)).append(" km/h")
            if (!archiveNuit) {
                contenu.append('\n').append("Soleil ").append(jour.lever ?: "–").append(" → ").append(jour.coucher ?: "–")
            }
            ajouterCarte(archivesListe, fmtJour.format(cal.time).replaceFirstChar { it.uppercase() }, contenu.toString())
        }
    }

    private fun initialiserSynthese() {
        synthesePeriodeLabel = vueSynth.findViewById(R.id.synthese_periode_label)
        syntheseListe = vueSynth.findViewById(R.id.synthese_liste)
        swipeSynth = vueSynth.findViewById(R.id.swipe_synthese)
        btnSynthPrec = vueSynth.findViewById(R.id.btn_synth_prec)
        btnSynthSuiv = vueSynth.findViewById(R.id.btn_synth_suiv)
        swipeSynth.setOnRefreshListener { chargerSynthese() }
        btnSynthPrec.setOnClickListener {
            if (syntheseIndex < synthesePeriodes.size - 1) {
                viewModel.chargerSynthese(syntheseVue, synthesePeriodes[syntheseIndex + 1].debut)
            }
        }
        btnSynthSuiv.setOnClickListener {
            if (syntheseIndex > 0) {
                viewModel.chargerSynthese(syntheseVue, synthesePeriodes[syntheseIndex - 1].debut)
            }
        }
        val chipSemaine = vueSynth.findViewById<Chip>(R.id.chip_vue_semaine)
        val chipMois = vueSynth.findViewById<Chip>(R.id.chip_vue_mois)
        chipSemaine.setOnCheckedChangeListener { _, coche ->
            if (!coche) return@setOnCheckedChangeListener
            chipMois.isChecked = false
            syntheseVue = "semaine"
            if (synthCharge) chargerSynthese()
        }
        chipMois.setOnCheckedChangeListener { _, coche ->
            if (!coche) return@setOnCheckedChangeListener
            chipSemaine.isChecked = false
            syntheseVue = "mois"
            if (synthCharge) chargerSynthese()
        }
    }

    private fun chargerSynthese() {
        synthCharge = true
        viewModel.chargerSynthese(syntheseVue, null)
    }

    private fun remplirSynthese(data: SyntheseData) {
        syntheseListe.removeAllViews()
        synthesePeriodes = data.liste
        syntheseIndex = data.liste.indexOfFirst { it.debut == data.cle }.coerceAtLeast(0)
        btnSynthPrec.isEnabled = syntheseIndex < data.liste.size - 1
        btnSynthSuiv.isEnabled = syntheseIndex > 0
        synthesePeriodeLabel.text = labelPeriode(data)

        val ligne = data.ligne
        if (ligne == null) {
            ajouterTexte(syntheseListe, "Aucune synthèse disponible.")
            return
        }
        val prec = data.lignePrecedente
        ajouterCarte(syntheseListe, "Températures jour",
            triple(ligne, "temp_jour_min", "temp_jour_moy", "temp_jour_max", "°C") + variation(ligne, prec, "temp_jour_moy"))
        ajouterCarte(syntheseListe, "Températures nuit",
            triple(ligne, "temp_nuit_min", "temp_nuit_moy", "temp_nuit_max", "°C") + variation(ligne, prec, "temp_nuit_moy"))
        ajouterCarte(syntheseListe, "Humidité moyenne",
            formatNullable(HistoireParser.doubleOrNull(ligne, "hum_moy")) + " %" + variation(ligne, prec, "hum_moy"))
        ajouterCarte(syntheseListe, "Vent moyen",
            formatNullable(HistoireParser.doubleOrNull(ligne, "vent_moy")) + " km/h" + variation(ligne, prec, "vent_moy"))
        val rafaleJour = HistoireParser.texteOrNull(ligne, "rafale_max_jour")?.let { formatDateCourt(it) } ?: "–"
        ajouterCarte(syntheseListe, "Rafale maximale",
            formatNullable(HistoireParser.doubleOrNull(ligne, "rafale_max")) + " km/h · " + rafaleJour)
        ajouterCarte(syntheseListe, "Pluie",
            formatNullable(HistoireParser.doubleOrNull(ligne, "pluie_cumul")) + " mm · " +
                (HistoireParser.doubleOrNull(ligne, "pluie_jours")?.toInt() ?: 0) + " jour(s)" + variation(ligne, prec, "pluie_cumul"))
        ajouterCarte(syntheseListe, "UV maximal", formatNullable(HistoireParser.doubleOrNull(ligne, "uv_max")))
        ajouterCarte(syntheseListe, "Pression moyenne",
            formatNullable(HistoireParser.doubleOrNull(ligne, "pression_moy")) + " hPa")
        val texte = HistoireParser.texteOrNull(ligne, "texte_synthese")
        if (texte != null) ajouterCarte(syntheseListe, "Synthèse rédigée", texte)
    }

    private fun triple(ligne: JSONObject, cleMin: String, cleMoy: String, cleMax: String, unite: String): String =
        "min " + formatNullable(HistoireParser.doubleOrNull(ligne, cleMin)) +
            " · moy " + formatNullable(HistoireParser.doubleOrNull(ligne, cleMoy)) +
            " · max " + formatNullable(HistoireParser.doubleOrNull(ligne, cleMax)) + " " + unite

    private fun variation(ligne: JSONObject, precedente: JSONObject?, cle: String): String {
        val acte = HistoireParser.doubleOrNull(ligne, cle) ?: return ""
        val avant = precedente?.let { HistoireParser.doubleOrNull(it, cle) } ?: return ""
        if (avant == 0.0) return ""
        val pct = (acte - avant) / abs(avant) * 100.0
        val fleche = when {
            pct > 0.05 -> "▲"
            pct < -0.05 -> "▼"
            else -> "＝"
        }
        return "  " + fleche + " " + Formatters.format(abs(pct).toFloat(), 1, "%")
    }

    private fun labelPeriode(data: SyntheseData): String {
        val p = data.liste.firstOrNull { it.debut == data.cle } ?: return data.cle ?: ""
        return try {
            if (data.vue == "mois") {
                fmtMoisLong.format(fmtDate.parse(p.debut)!!).replaceFirstChar { it.uppercase() }
            } else {
                "Du " + fmtCourt.format(fmtDate.parse(p.debut)!!) + " au " + fmtCourt.format(fmtDate.parse(p.fin ?: p.debut)!!)
            }
        } catch (_: Exception) {
            p.debut
        }
    }

    private fun formatDateCourt(date: String): String = try {
        fmtCourt.format(fmtDate.parse(date)!!)
    } catch (_: Exception) {
        date
    }

    private fun formatNullable(v: Double?): String = v?.let { Formatters.format(it.toFloat(), 1, "") } ?: "–"

    private fun ajouterTexte(parent: LinearLayout, texte: String) {
        parent.addView(TextView(requireContext()).apply {
            text = texte
            textSize = 14f
            setTextColor(ContextCompat.getColor(context, R.color.meteo_muted))
            setPadding(dp(8), dp(16), dp(8), dp(16))
        })
    }

    private fun ajouterCarte(parent: LinearLayout, titre: String, contenu: String) {
        val carte = MaterialCardView(requireContext()).apply {
            radius = dp(16).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            setCardBackgroundColor(ContextCompat.getColor(context, R.color.meteo_surface))
            setStrokeColor(ContextCompat.getColor(context, R.color.meteo_border))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        val colonne = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        colonne.addView(TextView(requireContext()).apply {
            text = titre
            textSize = 13f
            setTextColor(ContextCompat.getColor(context, R.color.meteo_muted))
        })
        colonne.addView(TextView(requireContext()).apply {
            text = contenu
            textSize = 15f
            setTextColor(ContextCompat.getColor(context, R.color.meteo_text))
            setPadding(0, dp(4), 0, 0)
        })
        carte.addView(colonne)
        parent.addView(carte)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
