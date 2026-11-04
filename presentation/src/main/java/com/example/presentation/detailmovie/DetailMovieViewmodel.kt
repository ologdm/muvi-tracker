package com.example.presentation.detailmovie

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.CastMember
import com.example.domain.model.Ids
import com.example.domain.model.Movie
import com.example.domain.model.Provider
import com.example.domain.model.base.MovieBase
import com.example.domain.repo.DetailMovieRepository
import com.example.domain.repo.PrefsMovieRepository
import com.example.domain.IoResponse
import com.example.domain.repo.ProvidersRepository
import com.example.presentation.providers.countries_todo.AppCountryEnum
import com.example.presentation.utils.ListStateContainerTwo
import com.example.presentation.utils.StateContainerThree
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class DetailMovieViewmodel @Inject constructor(
    private val detailMovieRepository: DetailMovieRepository,
    private val prefsMovieRepository: PrefsMovieRepository,
    private val providersRepository: ProvidersRepository
) : ViewModel() {

    val detailState = MutableLiveData<StateContainerThree<Movie>>()

    val relatedMoviesState = MutableLiveData<ListStateContainerTwo<MovieBase>>()
    val castState = MutableLiveData<ListStateContainerTwo<CastMember>>()

    // 1.2.0 OK providers
    val providersState = MutableStateFlow<List<Provider>>(emptyList())

    private var movieNotes = ""

    // valore iniziale enum
    var countryEnum = AppCountryEnum.fromCode(Locale.getDefault().country.lowercase())


    fun loadMovieDetailFlow(movieIds: Ids) {
        var cachedMovie: Movie? = null

        viewModelScope.launch {
            detailMovieRepository.getSingleDetailMovieFlow(movieIds)
                .map { response ->
                    when (response) {
                        is IoResponse.Success -> {
                            cachedMovie = response.dataValue
                            movieNotes = response.dataValue.notes
                            StateContainerThree(data = response.dataValue)
                        }

                        is IoResponse.Error -> {
                            if (response.t is IOException) {
                                // non printare come stringa
                                StateContainerThree(
                                    data = cachedMovie,
                                    isNetworkError = true
                                )
                            } else {
                                StateContainerThree(
                                    data = cachedMovie,
                                    isOtherError = true
                                )
                            }
                        }
                    }
                }
                .catch {
                    it.printStackTrace()
                }
                .collectLatest { container ->
                    detailState.value = container
                }
        }
    }


    // RELATED MOVIES --------------------------------------------------------------------------
    fun loadRelatedMovies(movieId: Int) {
        // note: senza store, no problema se first emission emptyList
        viewModelScope.launch {
            val response = detailMovieRepository.getRelatedMovies(movieId)
            // for test
//            delay(2000)
            when (response) {
                is IoResponse.Success -> {
                    relatedMoviesState.value = ListStateContainerTwo(response.dataValue, false)
                }

                is IoResponse.Error -> {
                    relatedMoviesState.value = ListStateContainerTwo(emptyList(), true)
                }
            }
        }
    }


    // CAST ATTORI ----------------------------------------------------------------------------
    fun loadCast(movieId: Int) {
        // senza store, no problema se first emission emptyList
        viewModelScope.launch {
            val response = detailMovieRepository.getMovieCast(movieId)
            // for test
//            delay(2000)
            when (response) {
                is IoResponse.Success -> {
                    // !! List<CastMember> -> (dto->domain salvata come emptyList)
                    if (response.dataValue.castMembers.isNotEmpty()) {
                        castState.value =
                            ListStateContainerTwo(response.dataValue.castMembers, false)
                    } else {
                        castState.value = ListStateContainerTwo(emptyList(), false)
                    }
                }

                is IoResponse.Error -> {
                    castState.value = ListStateContainerTwo(emptyList(), true)
                }
            }
        }
    }


    // SET (reactive get) ---------------------------------------------------------------------------
    fun toggleLikedMovie(movieId: Int) {
        viewModelScope.launch {
            prefsMovieRepository.toggleLikedOnDB(movieId)
        }
    }

    fun updateWatched(movieId: Int, watched: Boolean) {
        viewModelScope.launch {
            prefsMovieRepository.updateWatchedOnDB(movieId, watched)
        }

    }

    fun setNotes(movieId: Int, notes: String) {
        viewModelScope.launch {
            prefsMovieRepository.setNotesOnDB(movieId, notes)
            movieNotes = notes
        }
    }


    fun getNotes(): String = movieNotes


    // 1.2.0 OK
    // senza loading
    fun loadProviders(movieId: Int) {
        // TODO:  aggiornare
        viewModelScope.launch {
            // devo chiamare la suspended fun
            val response =
                providersRepository.getMovieProvidersOfCurrentRegion(movieId)

            when (response) {
                is IoResponse.Success -> {
                    providersState.value = response.dataValue
                }

                is IoResponse.Error -> {
                    response.t.printStackTrace()
                }
            }
        }
    }


    fun changeRegion(appCountry: AppCountryEnum){
        countryEnum = appCountry
    }


}