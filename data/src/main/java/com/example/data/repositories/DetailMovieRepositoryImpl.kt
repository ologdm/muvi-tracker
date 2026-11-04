package com.example.data.repositories

import com.example.data.api.OmdbApi
import com.example.data.api.TmdbApi
import com.example.data.api.TraktApi
import com.example.data.database.MyDatabase
import com.example.data.database.entities.MovieEntity
import com.example.data.database.entities.toDomain
import com.example.data.dto.movie.detail.mergeMoviesDtoToEntity
import com.example.data.dto.movie.toDomain
import com.example.data.dto.person.toDomain
import com.example.data.dto.provider.MovieShowProvidersResponseDto
import com.example.data.utils.mapToIoResponse
import com.example.data.utils.storeFactory
import com.example.domain.model.CastAndCrew
import com.example.domain.model.Ids
import com.example.domain.model.Movie
import com.example.domain.model.Provider
import com.example.domain.model.base.MovieBase
import com.example.domain.repo.DetailMovieRepository
import com.example.domain.IoResponse
import com.example.domain.map
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.mobilenativefoundation.store.store5.StoreReadRequest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.collections.joinToString
import kotlin.collections.map
import kotlin.collections.sortedBy
import kotlin.coroutines.cancellation.CancellationException


@Singleton
class DetailMovieRepositoryImpl @Inject constructor(
    private val traktApi: TraktApi,
    private val tmdbApi: TmdbApi,
    private val omdbApi: OmdbApi,
    database: MyDatabase
) : DetailMovieRepository {

    private val detailTraktDao = database.movieDao()
    private val prefsMoviesDao = database.prefsMovieDao()

    /**
     * Nel Fetcher, il tipo di ritorno di `DetailMovieTmdbDto` è nullable.
     * Il Fetcher deve lanciare un'eccezione solo se l'intero processo di fetch fallisce.
     * Per evitare che un errore nel recupero da TMDB causi un `FetcherResult.Error.Exception(ex)` sullo Store,
     * utilizziamo un blocco try-catch e restituiamo `null` in caso di eccezione gestita.
     *
     * Nota: bisogna gestire correttamente anche le eccezioni di tipo `CancellationException`,
     */
    private val store = storeFactory<Ids, MovieEntity, Movie>(
        fetcher = { movieIds ->
            // NOTE: supervisorScope not needed — Trakt is mandatory, TMDB is just a best-effort enrichment.
            coroutineScope {
                // 1° chiamata async
                val traktDtoDeferred = async { traktApi.getMovieDetail(movieIds.trakt) }
                // 2° chiamata async
                val tmdbDtoDeferred = async {
                    try { // try/catch necessario per evitare che l'eccezione mi blocchi la coroutine padre!!
                        tmdbApi.getMovieDto(movieIds.tmdb)
                    } catch (ex: CancellationException) {
                        throw ex // deve propagare le cancellation
                    } catch (e: Exception) {
                        e.printStackTrace()
                        null // fallback: ritorna null se qualsiasi altra eccezione
                    }
                }
                // RELEASE 1.2.0  - other ratings - Imdb, Metacritic, Rotten Tomatoes
                val omdbDeferred = async {
                    try {
                        omdbApi.getData(movieIds.imdb)
                    } catch (ex: CancellationException) {
                        throw ex // deve propagare le cancellation
                    } catch (e: Exception) {
                        e.printStackTrace()
                        null
                    }
                }

                val traktDto = traktDtoDeferred.await()
                val tmdbDto = tmdbDtoDeferred.await()
                val omdbDto = omdbDeferred.await() // 1.2.0 solo ratings

                mergeMoviesDtoToEntity(traktDto, tmdbDto, omdbDto) // ritorna entity
            }
        },
        reader = { movieIds ->
            combineWithPrefsAndMapToDomainAsFlow(movieIds.trakt)
        },
        writer = { _, movieEntity ->
            detailTraktDao.insertSingle(movieEntity)
        }
    )


    private fun combineWithPrefsAndMapToDomainAsFlow(movieId: Int): Flow<Movie?> {
        val prefsListFlow = prefsMoviesDao.readAll()
        return detailTraktDao.readSingleFlow(movieId)
            .combine(prefsListFlow) { movieEntity, prefsList ->
                val prefsEntity = prefsList.find { entity ->
                    entity.traktId == movieId
                }
                movieEntity?.toDomain(prefsEntity)
            }
    }


    // CONTRACT METHODS ###########################################################

    override fun getSingleDetailMovieFlow(movieIds: Ids): Flow<IoResponse<Movie>> {
        // FIXME: fixed con idsData,
//        val idsData = Ids(
//            trakt = movieIds.trakt,
//            tmdb = movieIds.tmdb,
//            imdb = movieIds.imdb,
//            slug = movieIds.slug
//        )
        return store.stream(StoreReadRequest.cached(key = movieIds, refresh = true))
            .mapToIoResponse()
    }


    // RELATED MOVIES ------------------------------------------------------------------------------
    override suspend fun getRelatedMovies(movieId: Int): IoResponse<List<MovieBase>> {
        return try {
            // map: movie base -> movie base dto
            IoResponse.Success(traktApi.getMovieRelatedMovies(movieId))
                .map { dtos ->
                    dtos.map { dto ->
                        dto.toDomain()
                    }
                }
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Throwable) {
            ex.printStackTrace()
            IoResponse.Error(ex)
        }
    }

    // CAST ---------------------------------------------------------------
    override suspend fun getMovieCast(movieId: Int): IoResponse<CastAndCrew> {
        return try {
            IoResponse.Success(traktApi.getAllMovieCast(movieId).toDomain())
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Throwable) {
            ex.printStackTrace()
            IoResponse.Error(ex)
        }
    }

}


