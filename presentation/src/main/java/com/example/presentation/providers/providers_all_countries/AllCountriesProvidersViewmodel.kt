package com.example.presentation.providers.providers_all_countries

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.IoResponse
import com.example.domain.model.Provider
import com.example.domain.repo.DetailMovieRepository
import com.example.domain.repo.ProvidersRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AllCountriesProvidersViewmodel @Inject constructor(
    private val providersRepository: ProvidersRepository
) : ViewModel() {

    val providersState = MutableStateFlow<Map<String, List<Provider>>>(emptyMap())


    fun loadMovieProviders(movieId: Int) {
        viewModelScope.launch {
            val response =
                providersRepository.getMovieProvidersOfAllRegions(movieId)

            when(response){
                is IoResponse.Success -> {
                    providersState.value = response.dataValue
                }

                is IoResponse.Error -> {
                    response.t.printStackTrace()
                }
            }
        }
    }


}