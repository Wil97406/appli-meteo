package re.willy.meteo

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import re.willy.meteo.databinding.FragmentSectionBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MeteoSectionFragment : Fragment() {
    private var _binding: FragmentSectionBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()
    private var section = Section.TEMPERATURE

    companion object {
        private const val ARG_SECTION = "section"

        fun newInstance(section: Section): MeteoSectionFragment {
            return MeteoSectionFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_SECTION, section.name)
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSectionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        section = Section.valueOf(arguments?.getString(ARG_SECTION) ?: Section.TEMPERATURE.name)
        binding.meteoView.section = section
        binding.swipeRefresh.setOnRefreshListener { viewModel.refreshManual() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    binding.meteoView.render(state)
                    binding.swipeRefresh.isRefreshing = state.loading
                    binding.status.text = texteStatut(state)
                }
            }
        }
    }

    private fun texteStatut(state: UiState): String {
        state.error?.let { return it }
        val data = state.data ?: return "En attente de mesures…"
        if (state.fromCache) {
            val date = state.cacheTime?.let {
                SimpleDateFormat("dd/MM HH:mm", Locale.FRANCE).format(Date(it))
            } ?: "inconnue"
            return "Hors ligne · relevé du $date"
        }
        return "Dernière mise à jour · ${data.maj ?: "inconnue"}"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
