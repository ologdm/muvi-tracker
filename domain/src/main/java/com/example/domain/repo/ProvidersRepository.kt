package com.example.domain.repo

import com.example.domain.IoResponse
import com.example.domain.model.Provider

interface ProvidersRepository {

    /**
     * Keep functions separate for Movies and TV Shows by architectural design
     * to maintain explicit domain boundaries.
     * Note: tmdb id used for both.
     */
    // current country
    suspend fun getMovieProvidersOfCurrentRegion(movieId: Int): IoResponse<List<Provider>>
    suspend fun getShowProvidersOfCurrentRegion(showId: Int): IoResponse<List<Provider>>


    // all countries
    suspend fun getMovieProvidersOfAllRegions(movieId: Int): IoResponse<Map<String, List<Provider>>>
    suspend fun getShowProvidersOfAllRegions(showId: Int): IoResponse<Map<String, List<Provider>>>

}