package com.example.presentation.providers.providers_all_countries

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.model.Provider


// TODO: tutta la schermata principale
@Composable
fun AllCountriesProvidersScreen(
    modifier: Modifier = Modifier,
    // TODO: tutti providers, devono essere divisi per paese
    countryList: List<String> = countriesTestList,
//    allCountryProviders: Map<String, List<Provider>> // TODO: valori reali
) {
    // box generale
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Gray)
            .padding(12.dp)
    ) {
        LazyColumn(
        ) {
            items(countryList) {country ->
                SingleCountryProvidersScreen(country = country)
            }
        }

    }

}


// TODO: country + roviders
@Composable
fun SingleCountryProvidersScreen(
    modifier: Modifier = Modifier,
//    providersByCountry: ProvidersByCountry // contiene paese, lista providers
    country: String,
    providersList: List<String> = providersTestList // TODO test lista provvisoria
) {
    // titolo paese
    Text(country)//TODO test non serve
//    Text(providersByCountry.country) TODO produzione
    HorizontalDivider(modifier= modifier.padding(vertical = 12.dp))

    FlowRow(
        modifier = modifier.fillMaxWidth().padding(bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        providersList.forEach { providerName ->
            // TODO: test Single Provider
            Box(
                modifier = Modifier
                    .background(
                        color = Color.LightGray,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)

            ) {
                Text(
                    text = providerName,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}


private val providersTestList = listOf(
    "Netflix",
    "Disney+",
    "Amazon Prime Video",
    "HBO Max",
    "Hulu",
    "Apple TV+",
    "Paramount+",
    "Peacock",
    "Crunchyroll",
    "Discovery+"
)

private val countriesTestList = listOf(
    "Italy",
    "United States",
    "United Kingdom",
    "France",
    "Germany",
    "Spain",
    "Japan",
    "South Korea",
    "Canada",
    "Australia"
)


data class ProvidersByCountry(
    val providers: List<Provider>,
    val country: String
)
