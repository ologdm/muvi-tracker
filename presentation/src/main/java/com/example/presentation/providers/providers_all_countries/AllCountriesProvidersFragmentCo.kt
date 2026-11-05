package com.example.presentation.providers.providers_all_countries

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.example.domain.model.Ids
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AllCountriesProvidersFragmentCo : Fragment() {

    private val viewModel by viewModels<AllCountriesProvidersViewmodel>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {

        val movieId = arguments?.getInt(MOVIE_ID_KEY) ?: 0
        if (movieId != 0) {
            viewModel.loadMovieProviders(movieId)
        }

        val composeView = ComposeView(requireContext())

        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )

        composeView.setContent {
            // per compoose
            val providers by viewModel.providersState.collectAsState()

            Scaffold { innerPadding ->
                AllCountriesProvidersScreen(
                    modifier = Modifier.padding(innerPadding),
                    allCountryProviders = providers
                )
            }
        }

        return composeView
    }


    companion object {
        private const val MOVIE_ID_KEY = "movie_id_key"

        fun create(movieIds: Ids): AllCountriesProvidersFragmentCo {
            val fragment = AllCountriesProvidersFragmentCo()
            val bundle = Bundle()
            bundle.putInt(MOVIE_ID_KEY,movieIds.tmdb)
            fragment.arguments = bundle
            return fragment
        }
    }
}