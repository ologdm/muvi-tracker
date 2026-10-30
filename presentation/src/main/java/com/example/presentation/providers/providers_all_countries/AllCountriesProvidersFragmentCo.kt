package com.example.presentation.providers.providers_all_countries

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment

class AllCountriesProvidersFragmentCompose : Fragment() {


    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {

        // TODO
        val composeView = ComposeView(requireContext())

        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )

        composeView.setContent {
            Scaffold { innerPadding ->
                AllCountriesProvidersScreen(
                    modifier = Modifier.padding(innerPadding)
                )

            }

        }

        return composeView
    }

}


@Composable
fun ComposableTest() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .background(Color.Blue)
    )
}