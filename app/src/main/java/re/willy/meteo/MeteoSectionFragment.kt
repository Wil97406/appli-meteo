package re.willy.meteo

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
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
        binding.bannerRetry.setOnClickListener { viewModel.refreshManual() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    binding.meteoView.render(state)
                    binding.swipeRefresh.isRefreshing = state.loading
                    afficherBanner(state)
                }
            }
        }
    }

    private fun afficherBanner(state: UiState) {
        val context = requireContext()
        val erreur = state.error
        when {
            erreur != null -> {
                binding.banner.visibility = View.VISIBLE
                binding.banner.setCardBackgroundColor(ContextCompat.getColor(context, R.color.banner_error_bg))
                binding.bannerText.setTextColor(ContextCompat.getColor(context, R.color.banner_error_text))
                binding.bannerText.text = erreur
            }
            state.stale -> {
                binding.banner.visibility = View.VISIBLE
                binding.banner.setCardBackgroundColor(ContextCompat.getColor(context, R.color.banner_warn_bg))
                binding.bannerText.setTextColor(ContextCompat.getColor(context, R.color.banner_warn_text))
                binding.bannerText.text = getString(R.string.stale_message, state.data?.maj ?: "")
            }
            state.fromCache -> {
                binding.banner.visibility = View.VISIBLE
                binding.banner.setCardBackgroundColor(ContextCompat.getColor(context, R.color.banner_warn_bg))
                binding.bannerText.setTextColor(ContextCompat.getColor(context, R.color.banner_warn_text))
                binding.bannerText.text = getString(R.string.cache_message, state.data?.maj ?: "")
            }
            else -> binding.banner.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
