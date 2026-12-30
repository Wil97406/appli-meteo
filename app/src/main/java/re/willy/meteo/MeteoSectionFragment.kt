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
                    val statusText = texteStatut(state)
                    binding.status.text = statusText
                    binding.status.visibility = if (statusText.isEmpty()) View.GONE else View.VISIBLE
                }
            }
        }
    }

    private fun texteStatut(state: UiState): String {
        val messages = mutableListOf<String>()
        state.error?.let { messages.add(it) }
        if (state.stale) messages.add("Relevé périmé (plus de 30 min)")
        return messages.joinToString(" · ")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
